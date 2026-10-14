package kr.co.hconnect.polihealth.capacitor.band

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.os.HandlerCompat
import com.getcapacitor.JSArray
import com.getcapacitor.JSObject
import com.getcapacitor.PermissionState
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import com.getcapacitor.annotation.Permission
import com.getcapacitor.annotation.PermissionCallback
import kr.co.hconnect.polihealth_sdk_android_v2.PoliBLE
import kr.co.hconnect.polihealth_sdk_android_v2.PoliClient
import java.util.UUID

@CapacitorPlugin(
    name = "PoliBand",
    permissions = [
        Permission(
            alias = PoliBandPlugin.ALIAS_BLUETOOTH,
            strings = [Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT],
        ),
        Permission(
            alias = PoliBandPlugin.ALIAS_LOCATION,
            strings = [Manifest.permission.ACCESS_FINE_LOCATION],
        ),
        Permission(
            alias = PoliBandPlugin.ALIAS_NOTIFICATIONS,
            strings = [Manifest.permission.POST_NOTIFICATIONS],
        ),
    ],
)
class PoliBandPlugin : Plugin() {

    companion object {
        const val ALIAS_BLUETOOTH = "bluetooth"
        const val ALIAS_LOCATION = "location"
        const val ALIAS_NOTIFICATIONS = "notifications"
        private const val TAG = "PoliBandPlugin"
        private const val CMD_ECG_RESTART = "ECG_RESTART"
        private const val CMD_POLICE_STOP = "POLICE_STOP"
        private const val SLEEP_STOP_TIMEOUT_MS = 3_000L
        private const val RECONNECT_FIRST_DELAY_MS = 3_000L
        private const val RECONNECT_MAX_DELAY_MS = 60_000L
        /** 연결이 이 시간 이상 유지되어야 재연결 대기 시간을 처음(3초)으로 되돌린다. 짧게 붙었다 끊기기를 반복할 때 재연결이 몰리지 않게 한다. */
        private const val RECONNECT_STABLE_MS = 60_000L

        // 경찰 밴드 GATT (Nordic UART Service)
        private val SERVICE_UUID: UUID = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e")
        private val WRITE_UUID: UUID = UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e")
        private val READ_UUID: UUID = UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e")
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scannedIds = mutableSetOf<String>()
    private var bleInitialized = false

    /** connect() 로 연결을 요청한 기기. 모두 해제되면 연결 유지 서비스를 끈다. */
    private val activeDevices = mutableSetOf<String>()

    /** 지금 연결되어 있는 기기 */
    private val connectedDevices = mutableSetOf<String>()

    /**
     * autoConnect 로 연결한 기기의 다음 재연결 대기 시간.
     * SDK(bluetooth-sdk 1.0.11)는 한 번 연결된 뒤 끊기면(status 8 시간초과, 19 밴드가 끊음) 재시도 없이 GATT 를 닫으므로
     * 플러그인이 직접 다시 연결한다.
     */
    private val reconnectDelays = mutableMapOf<String, Long>()

    /** 기기별 마지막 연결 시각 (재연결 대기 시간 초기화 판단용) */
    private val connectedAt = mutableMapOf<String, Long>()

    /** 수면 측정 중인지 (P4·P6~P9 수신 시 true, P5 수신 시 false). stopSleep 의 분기에 쓴다. */
    @Volatile private var sleepMeasuring = false

    /** stopSleep 이 밴드의 P5 응답을 기다리는 중일 때의 완료 처리 */
    private var pendingSleepStop: ((String) -> Unit)? = null

    /** 이 기기의 OS 버전에서 BLE에 필요한 권한 그룹 */
    private val requiredAlias: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) ALIAS_BLUETOOTH else ALIAS_LOCATION

    private val appContext: Context get() = context.applicationContext

    // ── 초기화 ────────────────────────────────────────────────────────────

    @PluginMethod
    fun initialize(call: PluginCall) {
        val baseUrl = call.getString("baseUrl") ?: return call.reject("baseUrl 이 필요합니다.", "INVALID_ARGUMENT")
        val clientId = call.getString("clientId") ?: return call.reject("clientId 가 필요합니다.", "INVALID_ARGUMENT")
        val clientSecret = call.getString("clientSecret") ?: return call.reject("clientSecret 이 필요합니다.", "INVALID_ARGUMENT")
        try {
            ensureBleInitialized()
            PoliClient.init(baseUrl = baseUrl, clientId = clientId, clientSecret = clientSecret)
            call.resolve()
        } catch (e: Exception) {
            call.reject("초기화 실패: ${e.message}", "INIT_FAILED", e)
        }
    }

    @PluginMethod
    fun setUser(call: PluginCall) {
        val userSno = call.getInt("userSno") ?: return call.reject("userSno 가 필요합니다.", "INVALID_ARGUMENT")
        val userAge = call.getInt("userAge") ?: return call.reject("userAge 가 필요합니다.", "INVALID_ARGUMENT")
        PoliClient.userSno = userSno
        PoliClient.userAge = userAge
        call.resolve()
    }

    /** BT 가 꺼져 있거나 BLE 미지원이면 HCBle 초기화에서 NPE 가 날 수 있어 1회만, 실패를 오류로 돌려준다. */
    private fun ensureBleInitialized() {
        if (bleInitialized) return
        PoliBLE.init(appContext)
        bleInitialized = true
    }

    // ── 권한 ──────────────────────────────────────────────────────────────

    @PluginMethod
    override fun checkPermissions(call: PluginCall) {
        call.resolve(permissionResult())
    }

    private val needsNotificationPermission: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /** 블루투스 + (Android 13+) 연결 유지 알림 표시용 알림 권한을 함께 요청한다. */
    @PluginMethod
    override fun requestPermissions(call: PluginCall) {
        val aliases = buildList {
            if (getPermissionState(requiredAlias) != PermissionState.GRANTED) add(requiredAlias)
            if (needsNotificationPermission && getPermissionState(ALIAS_NOTIFICATIONS) != PermissionState.GRANTED) {
                add(ALIAS_NOTIFICATIONS)
            }
        }
        if (aliases.isEmpty()) call.resolve(permissionResult())
        else requestPermissionForAliases(aliases.toTypedArray(), call, "onPermissionResult")
    }

    @PermissionCallback
    private fun onPermissionResult(call: PluginCall) {
        call.resolve(permissionResult())
    }

    private fun permissionResult() = JSObject().apply {
        put("bluetooth", getPermissionState(requiredAlias).toString())
        put(
            "notifications",
            if (needsNotificationPermission) getPermissionState(ALIAS_NOTIFICATIONS).toString()
            else PermissionState.GRANTED.toString(),
        )
    }

    private fun hasBlePermission() = getPermissionState(requiredAlias) == PermissionState.GRANTED

    /** 권한·BT 상태를 확인하고, 문제가 있으면 call 을 reject 하고 false 를 돌려준다. */
    private fun ensureReady(call: PluginCall): Boolean {
        if (!hasBlePermission()) {
            call.reject("블루투스 권한이 없습니다. requestPermissions() 를 먼저 호출하세요.", "PERMISSION_DENIED")
            return false
        }
        val adapter = (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        if (adapter == null) {
            call.reject("이 기기는 블루투스를 지원하지 않습니다.", "BLUETOOTH_UNAVAILABLE")
            return false
        }
        if (!adapter.isEnabled) {
            call.reject("블루투스가 꺼져 있습니다.", "BLUETOOTH_DISABLED")
            return false
        }
        return try {
            ensureBleInitialized()
            true
        } catch (e: Exception) {
            call.reject("블루투스 초기화 실패: ${e.message}", "INIT_FAILED", e)
            false
        }
    }

    // ── 검색 ──────────────────────────────────────────────────────────────

    @SuppressLint("MissingPermission")
    @PluginMethod
    fun startScan(call: PluginCall) {
        if (!ensureReady(call)) return
        val timeoutMs = call.getInt("timeoutMs")
        val namePrefix = call.getString("namePrefix")?.takeIf { it.isNotEmpty() }
        val includeUnnamed = call.getBoolean("includeUnnamed", false) ?: false
        scannedIds.clear()
        PoliBLE.startScan { result ->
            val device = result.device
            val name = device.name
            // 이름이 없는 기기·다른 기기를 거른다. 엉뚱한 기기에 연결하면 페어링 요청 창이 뜰 수 있다.
            if (name.isNullOrEmpty() && (!includeUnnamed || namePrefix != null)) return@startScan
            if (namePrefix != null && name?.startsWith(namePrefix) != true) return@startScan
            if (scannedIds.add(device.address)) {
                notifyListeners("deviceFound", JSObject().apply {
                    put("deviceId", device.address)
                    put("name", device.name ?: org.json.JSONObject.NULL)
                    put("rssi", result.rssi)
                })
            }
        }
        // SDK는 10초 후 스캔을 자동 종료한다. 더 짧게 지정하면 그때 멈춘다.
        if (timeoutMs != null && timeoutMs in 1 until 10_000) {
            mainHandler.postDelayed({ PoliBLE.stopScan() }, timeoutMs.toLong())
        }
        call.resolve()
    }

    @PluginMethod
    fun stopScan(call: PluginCall) {
        PoliBLE.stopScan()
        call.resolve()
    }

    // ── 연결 ──────────────────────────────────────────────────────────────

    @SuppressLint("MissingPermission")
    @PluginMethod
    fun connect(call: PluginCall) {
        if (!ensureReady(call)) return
        val deviceId = call.getString("deviceId") ?: return call.reject("deviceId 가 필요합니다.", "INVALID_ARGUMENT")
        val autoConnect = call.getBoolean("autoConnect", true) ?: true
        val keepAlive = call.getBoolean("keepAlive", true) ?: true
        val adapter = (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        val device = try {
            adapter.getRemoteDevice(deviceId)
        } catch (e: IllegalArgumentException) {
            return call.reject("잘못된 deviceId 입니다: $deviceId", "INVALID_ARGUMENT")
        }

        if (autoConnect) reconnectDelays[deviceId] = RECONNECT_FIRST_DELAY_MS else reconnectDelays.remove(deviceId)
        activeDevices.add(deviceId)
        connectGatt(deviceId, device, autoConnect)
        // 앱 화면이 켜져 있는 지금(사용자 조작 시점) 시작해야 Android 12+ 의 백그라운드 시작 제한에 걸리지 않는다.
        val keepAliveStarted = keepAlive && BandKeepAliveService.start(
            appContext,
            call.getString("notificationTitle"),
            call.getString("notificationText"),
        )
        call.resolve(JSObject().apply { put("keepAlive", keepAliveStarted) })
    }

    // PoliBLE.connectDevice 에는 @RequiresApi(Q) 가 붙어 있지만, 실제로 API 29 를 쓰는 곳은 디버그 빌드의 파일 저장(MediaStore)뿐이고
    // 그마저 SDK 안에서 버전 확인을 한다. 그래서 Android 7(API 24)부터 연결할 수 있다.
    @SuppressLint("MissingPermission", "NewApi")
    private fun connectGatt(deviceId: String, device: android.bluetooth.BluetoothDevice, autoConnect: Boolean) {
        // context 를 넘겨야 수면 시작·종료(P4·P5)가 처리된다. null 이면 SDK가 조용히 건너뛴다.
        PoliBLE.connectDevice(
            context = appContext,
            device = device,
            onConnState = { state ->
                val stateName = BandEventMapper.connectionState(state)
                when (stateName) {
                    "connected" -> {
                        connectedDevices.add(deviceId)
                        connectedAt[deviceId] = SystemClock.elapsedRealtime()
                    }
                    "disconnected" -> {
                        connectedDevices.remove(deviceId)
                        val since = connectedAt.remove(deviceId)
                        if (since != null && SystemClock.elapsedRealtime() - since >= RECONNECT_STABLE_MS &&
                            reconnectDelays.containsKey(deviceId)
                        ) {
                            reconnectDelays[deviceId] = RECONNECT_FIRST_DELAY_MS
                        }
                        scheduleReconnect(deviceId, device)
                    }
                }
                notifyListeners("connectionStateChange", JSObject().apply {
                    put("deviceId", deviceId)
                    put("state", stateName)
                })
            },
            onGattServiceState = { gatt, services ->
                if (gatt == BluetoothGatt.GATT_SUCCESS) configureGatt(deviceId, services)
                else Log.w(TAG, "GATT 서비스 탐색 실패: $gatt")
            },
            onBondState = { },
            onSubscriptionState = { },
            onReceive = { type, response ->
                trackSleepState(type.name)
                // 앱이 백그라운드일 때 온 측정 결과도 놓치지 않도록 보관 후 전달한다.
                notifyListeners("protocol", BandEventMapper.toProtocolEvent(type, response), true)
            },
            onWriteCharacteristic = { _, _ -> },
            autoConnect = autoConnect,
        )
    }

    /** 사용자가 disconnect() 하지 않았는데 끊긴 경우, 대기 시간을 늘려 가며(3초→최대 60초) 다시 연결한다. */
    private fun scheduleReconnect(deviceId: String, device: android.bluetooth.BluetoothDevice) {
        val delay = reconnectDelays[deviceId] ?: return
        if (deviceId !in activeDevices) return
        Log.i(TAG, "연결 끊김 → ${delay}ms 후 재연결: $deviceId")
        // token(deviceId) 으로 묶어 두어야 disconnect() 때 이 기기 예약만 취소할 수 있다. HandlerCompat 은 API 28 미만에서도 동작한다.
        HandlerCompat.postDelayed(mainHandler, {
            if (deviceId !in activeDevices || deviceId in connectedDevices) return@postDelayed
            reconnectDelays[deviceId] = (delay * 2).coerceAtMost(RECONNECT_MAX_DELAY_MS)
            connectGatt(deviceId, device, autoConnect = true)
        }, deviceId, delay)
    }

    private fun ensureConnected(call: PluginCall, deviceId: String): Boolean {
        if (deviceId in connectedDevices) return true
        call.reject("밴드가 연결되어 있지 않습니다: $deviceId", "NOT_CONNECTED")
        return false
    }

    private fun trackSleepState(type: String) {
        when {
            type == "PROTOCOL_4_SLEEP_START" || type in setOf("PROTOCOL_6", "PROTOCOL_7", "PROTOCOL_8", "PROTOCOL_9_HR_SpO2") ->
                sleepMeasuring = true
            type.startsWith("PROTOCOL_5_SLEEP_END") -> {
                sleepMeasuring = false
                mainHandler.post { pendingSleepStop?.invoke("band") }
            }
        }
    }

    private fun releaseDevice(deviceId: String?) {
        if (deviceId == null) {
            activeDevices.forEach { mainHandler.removeCallbacksAndMessages(it) }
            activeDevices.clear()
            reconnectDelays.clear()
            connectedDevices.clear()
            connectedAt.clear()
        } else {
            mainHandler.removeCallbacksAndMessages(deviceId)
            activeDevices.remove(deviceId)
            reconnectDelays.remove(deviceId)
            connectedDevices.remove(deviceId)
            connectedAt.remove(deviceId)
        }
        if (activeDevices.isEmpty()) BandKeepAliveService.stop(appContext)
    }

    /** 밴드의 NUS 서비스·특성을 지정하고 수신 알림을 켠다. 이 단계가 없으면 데이터가 들어오지 않는다. */
    private fun configureGatt(deviceId: String, services: List<android.bluetooth.BluetoothGattService>) {
        val service = services.find { it.uuid == SERVICE_UUID }
        if (service == null) {
            Log.e(TAG, "밴드 서비스를 찾을 수 없음: $SERVICE_UUID")
            return
        }
        PoliBLE.setTargetServiceUUID(deviceId, service.uuid.toString())
        service.characteristics.find { it.uuid == READ_UUID }?.let {
            PoliBLE.setTargetReadCharacteristicUUID(deviceId, it.uuid.toString())
            PoliBLE.setCharacteristicNotification(deviceId, true)
        } ?: Log.e(TAG, "읽기 특성을 찾을 수 없음: $READ_UUID")
        service.characteristics.find { it.uuid == WRITE_UUID }?.let {
            PoliBLE.setTargetWriteCharacteristicUUID(deviceId, it.uuid.toString())
        } ?: Log.e(TAG, "쓰기 특성을 찾을 수 없음: $WRITE_UUID")
    }

    @PluginMethod
    fun disconnect(call: PluginCall) {
        val deviceId = call.getString("deviceId") ?: return call.reject("deviceId 가 필요합니다.", "INVALID_ARGUMENT")
        releaseDevice(deviceId) // 먼저 해제해야 끊김 콜백에서 재연결하지 않는다
        PoliBLE.disconnectDevice(deviceId)
        call.resolve()
    }

    @PluginMethod
    fun disconnectAll(call: PluginCall) {
        releaseDevice(null)
        PoliBLE.disconnectAll()
        call.resolve()
    }

    @SuppressLint("MissingPermission")
    @PluginMethod
    fun getBondedDevices(call: PluginCall) {
        if (!ensureReady(call)) return
        val devices = JSArray()
        PoliBLE.getBondedDevices().forEach { d ->
            devices.put(JSObject().apply {
                put("deviceId", d.address)
                put("name", d.name ?: org.json.JSONObject.NULL)
            })
        }
        call.resolve(JSObject().apply { put("devices", devices) })
    }

    // ── 밴드 명령 ─────────────────────────────────────────────────────────
    // 측정 "시작" 명령은 없다(밴드에서 시작). 앱이 보낼 수 있는 것은 일상 재시작과 수면 종료뿐이다.

    @PluginMethod
    fun restartDailyMeasurement(call: PluginCall) {
        val deviceId = call.getString("deviceId") ?: return call.reject("deviceId 가 필요합니다.", "INVALID_ARGUMENT")
        if (!ensureConnected(call, deviceId)) return
        PoliBLE.writeCharacteristic(deviceId, CMD_ECG_RESTART.toByteArray())
        call.resolve()
    }

    /**
     * 수면 측정 종료. 본앱·테스터와 같은 순서로 처리한다.
     * 1) 측정 중이면 밴드에 POLICE_STOP → 밴드가 P5 로 답하고, 그 P5 가 서버 종료까지 처리한다.
     * 2) 3초 안에 P5 가 없거나 측정 중이 아니면 서버 세션만 강제 종료한다 (stopSleepForce 는 서버에만 알림).
     * resolve 값 stoppedBy: 'band' | 'server'. 수면점수는 'protocol' 이벤트(PROTOCOL_5_SLEEP_END)로 온다.
     */
    @PluginMethod
    fun stopSleep(call: PluginCall) {
        val deviceId = call.getString("deviceId") ?: return call.reject("deviceId 가 필요합니다.", "INVALID_ARGUMENT")
        // 밴드가 연결되어 있지 않으면 종료 명령을 보낼 수 없으므로 서버 세션만 닫는다.
        if (!sleepMeasuring || deviceId !in connectedDevices) {
            PoliBLE.stopSleepForce(appContext, deviceId)
            sleepMeasuring = false
            return call.resolve(JSObject().apply { put("stoppedBy", "server") })
        }
        val fallback = Runnable {
            pendingSleepStop = null
            PoliBLE.stopSleepForce(appContext, deviceId)
            sleepMeasuring = false
            call.resolve(JSObject().apply { put("stoppedBy", "server") })
        }
        pendingSleepStop = { by ->
            mainHandler.removeCallbacks(fallback)
            pendingSleepStop = null
            call.resolve(JSObject().apply { put("stoppedBy", by) })
        }
        PoliBLE.writeCharacteristic(deviceId, CMD_POLICE_STOP.toByteArray())
        mainHandler.postDelayed(fallback, SLEEP_STOP_TIMEOUT_MS)
    }
}
