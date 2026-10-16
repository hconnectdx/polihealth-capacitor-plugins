package kr.co.hconnect.polihealth.capacitor.galaxywatch

import android.content.Context
import android.util.Log
import com.getcapacitor.JSArray
import com.getcapacitor.JSObject
import kr.co.hconnect.polihealth_galaxy_watch_android_sdk.PolihealthGalaxyWatchAndroidSdk
import kr.co.hconnect.polihealth_galaxy_watch_android_sdk.ble.MeasurementType
import kr.co.hconnect.polihealth_galaxy_watch_android_sdk.callback.ServerSdkCallback
import kr.co.hconnect.polihealth_galaxy_watch_android_sdk.proto.SensorSamples
import kr.co.hconnect.polihealth_galaxy_watch_android_sdk.proto.SensorType
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** initialize() 로 받은 설정. 앱 프로세스가 다시 뜰 때 자동 초기화에 쓴다. */
internal data class WatchConfig(
    val baseUrl: String,
    val clientId: String,
    val clientSecret: String,
    val autoUpload: Boolean,
    val forwardSensorData: Boolean,
)

internal object WatchConfigStore {
    private const val PREFS = "polihealth_capacitor_galaxy_watch"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun save(context: Context, c: WatchConfig) {
        prefs(context).edit()
            .putString("baseUrl", c.baseUrl)
            .putString("clientId", c.clientId)
            .putString("clientSecret", c.clientSecret)
            .putBoolean("autoUpload", c.autoUpload)
            .putBoolean("forwardSensorData", c.forwardSensorData)
            .apply()
    }

    fun load(context: Context): WatchConfig? {
        val p = prefs(context)
        val baseUrl = p.getString("baseUrl", null) ?: return null
        return WatchConfig(
            baseUrl = baseUrl,
            clientId = p.getString("clientId", "") ?: "",
            clientSecret = p.getString("clientSecret", "") ?: "",
            autoUpload = p.getBoolean("autoUpload", true),
            forwardSensorData = p.getBoolean("forwardSensorData", false),
        )
    }

    fun saveUser(context: Context, userSno: Int, userAge: Int) {
        prefs(context).edit().putInt("userSno", userSno).putInt("userAge", userAge).apply()
    }

    /** (userSno, userAge) 또는 null */
    fun loadUser(context: Context): Pair<Int, Int>? {
        val p = prefs(context)
        if (!p.contains("userSno")) return null
        return p.getInt("userSno", 0) to p.getInt("userAge", 0)
    }
}

/**
 * SDK 이벤트를 플러그인으로 넘기는 통로.
 * 웹뷰(플러그인)가 아직 없을 때 온 이벤트는 모아 두었다가 플러그인이 붙으면 전달한다.
 */
internal object WatchEventBus {
    private const val MAX_PENDING = 200
    private val lock = Any()
    private var sink: ((String, JSObject) -> Unit)? = null
    private val pending = ArrayDeque<Pair<String, JSObject>>()

    fun attach(target: (String, JSObject) -> Unit) {
        val drained: List<Pair<String, JSObject>>
        synchronized(lock) {
            sink = target
            drained = pending.toList()
            pending.clear()
        }
        drained.forEach { (name, data) -> target(name, data) }
    }

    fun detach() = synchronized(lock) { sink = null }

    /** 마지막으로 연결된 워치 이름. 모든 이벤트에 deviceName 으로 붙인다. */
    @Volatile var deviceName: String? = null

    /** @param bufferIfDetached 원시 센서 데이터처럼 큰 이벤트는 false 로 보관하지 않는다 */
    fun emit(name: String, data: JSObject, bufferIfDetached: Boolean = true) {
        // 모든 이벤트에 받은 시각과 워치 이름을 붙인다 (화면이 없던 동안 보관된 이벤트도 실제 받은 시각이 남는다)
        data.put("receivedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).format(Date()))
        deviceName?.let { if (!data.has("deviceName")) data.put("deviceName", it) }
        val target = synchronized(lock) {
            sink ?: run {
                if (bufferIfDetached) {
                    if (pending.size >= MAX_PENDING) pending.removeFirst()
                    pending.addLast(name to data)
                }
                null
            }
        }
        target?.invoke(name, data)
    }
}

/** SDK 초기화를 한 곳에서 관리한다. 플러그인과 자동 초기화(WatchInitProvider)가 함께 쓴다. */
internal object WatchSdk {
    private const val TAG = "GalaxyWatchPlugin"

    @Volatile var isInitialized = false
        private set

    @Synchronized
    fun init(context: Context, config: WatchConfig) {
        PolihealthGalaxyWatchAndroidSdk.init(
            baseUrl = config.baseUrl,
            clientId = config.clientId,
            clientSecret = config.clientSecret,
            callback = Callback(config.forwardSensorData),
            autoUpload = config.autoUpload,
        )
        WatchConfigStore.loadUser(context)?.let { (sno, age) ->
            PolihealthGalaxyWatchAndroidSdk.setHealthOnUser(userSno = sno, userAge = age)
        }
        isInitialized = true
        Log.d(TAG, "워치 SDK 초기화 (autoUpload=${config.autoUpload}, forwardSensorData=${config.forwardSensorData})")
    }

    /** SDK 콜백 → JS 이벤트. 콜백은 메인이 아닌 스레드에서 온다. */
    private class Callback(private val forwardSensorData: Boolean) : ServerSdkCallback {

        override fun onConnected(deviceName: String) {
            WatchEventBus.deviceName = deviceName
            WatchEventBus.emit("connected", JSObject().apply { put("deviceName", deviceName) })
        }

        override fun onDisconnected() = WatchEventBus.emit("disconnected", JSObject())

        override fun onTrackingStarted(sessionId: String) =
            WatchEventBus.emit("trackingStarted", JSObject().apply { put("sessionId", sessionId) })

        override fun onTrackingFinished(sessionId: String) =
            WatchEventBus.emit("trackingFinished", JSObject().apply { put("sessionId", sessionId) })

        override fun onMeasurementStarted(sessionId: String, type: MeasurementType) =
            WatchEventBus.emit("measurementStarted", JSObject().apply {
                put("sessionId", sessionId)
                put("type", type.name)
            })

        override fun onSensorData(sessionId: String, sensorType: SensorType, samples: List<SensorSamples>) {
            if (!forwardSensorData) return
            WatchEventBus.emit("sensorData", JSObject().apply {
                put("sessionId", sessionId)
                put("sensorType", sensorType.name)
                put("samples", JSArray().apply { samples.forEach { put(sampleToJson(it)) } })
            }, bufferIfDetached = false)
        }

        override fun onStoragePath(path: String?) = Unit

        // SDK(1.0.4+)는 3인자 버전을 호출한다. 2인자는 하위 호환용이라 처리하지 않는다.
        override fun onSleepFinished(sessionId: String, sleepQuality: Int?) = Unit

        override fun onSleepFinished(sessionId: String, sleepQuality: Int?, serverResponded: Boolean) =
            WatchEventBus.emit("sleepFinished", JSObject().apply {
                put("sessionId", sessionId)
                put("sleepQuality", sleepQuality ?: JSONObject.NULL)
                put("serverResponded", serverResponded)
                put("units", JSObject().apply { put("sleepQuality", "점") })
            })

        override fun onProtocol2_1Result(sessionId: String, success: Boolean, httpCode: Int, body: String) =
            WatchEventBus.emit("dailyResult", JSObject().apply {
                put("sessionId", sessionId)
                put("success", success)
                put("httpCode", httpCode)
                put("body", body)
                parseDailyData(body)?.let {
                    put("data", it)
                    put("units", JSObject().apply {
                        put("systolic", "mmHg"); put("diastolic", "mmHg"); put("stress", "%"); put("bloodSugarVariability", "%")
                    })
                }
            })

        override fun onProtocol8_1Result(sessionId: String, success: Boolean, httpCode: Int, body: String) =
            WatchEventBus.emit("sleepChunkResult", JSObject().apply {
                put("sessionId", sessionId)
                put("success", success)
                put("httpCode", httpCode)
                put("body", body)
            })

        override fun onError(message: String) =
            WatchEventBus.emit("error", JSObject().apply { put("message", message) })
    }

    /** 일상 측정 서버 응답 `{ data: { userSystolic, userDiastolic, userStress, userHighGlucose } }` 해석 */
    private fun parseDailyData(body: String): JSObject? = try {
        JSONObject(body).optJSONObject("data")?.let { d ->
            fun v(key: String): Any = if (d.isNull(key) || !d.has(key)) JSONObject.NULL else d.optInt(key)
            JSObject().apply {
                put("systolic", v("userSystolic"))
                put("diastolic", v("userDiastolic"))
                put("stress", v("userStress"))
                put("bloodSugarVariability", v("userHighGlucose"))
            }
        }
    } catch (e: Exception) {
        null
    }

    private fun sampleToJson(s: SensorSamples) = JSObject().apply {
        when {
            s.hasAcc25Data() -> s.acc25Data.let {
                put("timestamp", it.timestamp); put("x", it.x); put("y", it.y); put("z", it.z)
            }
            s.hasPpgGreen25Data() -> s.ppgGreen25Data.let {
                put("timestamp", it.timestamp); put("green", it.green25); put("ir", it.ir25); put("red", it.red25)
            }
            s.hasPpgGreen100Data() -> s.ppgGreen100Data.let {
                put("timestamp", it.timestamp); put("green", it.green100); put("ir", it.ir100); put("red", it.red100)
            }
            s.hasEcgData() -> s.ecgData.let {
                put("timestamp", it.timestamp); put("value", it.value.toDouble()); put("leadOff", it.leadOff)
            }
        }
    }
}
