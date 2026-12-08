package kr.co.hconnect.polihealth.capacitor.band

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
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
        private const val CMD_POLICE_STOP = "POLICE_STOP"
        private const val SLEEP_STOP_TIMEOUT_MS = 3_000L

        /** initialize({ server }) 로 고르는 Polihealth 서버 (네이버 클라우드 Polihealth API) */
        private val SERVER_URLS = mapOf(
            "production" to "https://polihealth-api.hconnect.co.kr/",
            "staging" to "https://polihealth-api-stg.hconnect.co.kr/",
        )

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

    /**
     * 지금 연결되어 있는 기기.
     * 연결 후 끊기면(밴드 무응답 status 8 등) 다시 연결은 SDK(bluetooth-sdk 1.0.12)가 autoConnect 로 바로 한다.
     * 플러그인은 상태만 따라간다.
     */
    private val connectedDevices = mutableSetOf<String>()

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
        // server(운영·스테이지·개발) 중 하나를 고른다. baseUrl 을 주면 그 주소를 우선 쓴다(특수한 경우용).
        val server = call.getString("server")
        val baseUrl = call.getString("baseUrl")
            ?: server?.let { SERVER_URLS[it] ?: return call.reject("server 는 production·staging 중 하나여야 합니다: $it", "INVALID_ARGUMENT") }
            ?: return call.reject("server(production·staging)가 필요합니다.", "INVALID_ARGUMENT")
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
        // 서버가 P1 활동량 칼로리를 몸무게로 계산하므로 필수. 없으면 P1 이 매시간 서버에서 500 이 난다.
        val userWeight = call.getInt("userWeight") ?: return call.reject("userWeight(kg, 정수)가 필요합니다.", "INVALID_ARGUMENT")
        try {
            PoliClient.setUser(userSno = userSno, userAge = userAge, userWeight = userWeight)
        } catch (e: IllegalArgumentException) {
            return call.reject(e.message ?: "userSno·userAge·userWeight 는 1 이상이어야 합니다.", "INVALID_ARGUMENT")
        }
        call.resolve()
    }

    /** 몸무게 없이 연결하면 측정이 끝난 뒤에야 P1 이 실패하므로, 연결 전에 막는다. */
    private fun isUserSet() = PoliClient.userSno > 0 && PoliClient.userAge > 0 && (PoliClient.userWeight ?: 0) > 0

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
        if (!isUserSet()) {
            return call.reject("사용자 정보가 없습니다. connect() 전에 setUser({ userSno, userAge, userWeight }) 를 호출하세요.", "USER_NOT_SET")
        }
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

        // 앱을 최근 앱에서 지운 뒤 다시 열면, 연결 유지 서비스 덕분에 SDK 연결은 남아 있는데 이벤트를 받던 이전 화면은 사라진 상태다.
        // 이때 그대로 connectDevice 를 부르면 SDK 가 "이미 연결됨"으로 보고 새 콜백을 붙이지 않으므로, 먼저 정리하고 새로 연결한다.
        if (deviceId !in activeDevices) PoliBLE.disconnectDevice(deviceId)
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
                    "connected" -> connectedDevices.add(deviceId)
                    "disconnected" -> connectedDevices.remove(deviceId)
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
                notifyListeners("protocol", BandEventMapper.toProtocolEvent(deviceId, type, response), true)
            },
            onWriteCharacteristic = { _, _ -> },
            autoConnect = autoConnect,
        )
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
            activeDevices.clear()
            connectedDevices.clear()
        } else {
            activeDevices.remove(deviceId)
            connectedDevices.remove(deviceId)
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
        releaseDevice(deviceId)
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
    // 측정 "시작" 명령은 없다(밴드 버튼으로 시작). 앱이 보낼 수 있는 것은 수면 종료뿐이다.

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
