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
    ],
)
class PoliBandPlugin : Plugin() {

    companion object {
        const val ALIAS_BLUETOOTH = "bluetooth"
        const val ALIAS_LOCATION = "location"
        private const val TAG = "PoliBandPlugin"

        // 경찰 밴드 GATT (Nordic UART Service)
        private val SERVICE_UUID: UUID = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e")
        private val WRITE_UUID: UUID = UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e")
        private val READ_UUID: UUID = UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e")
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scannedIds = mutableSetOf<String>()
    private var bleInitialized = false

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

    @PluginMethod
    override fun requestPermissions(call: PluginCall) {
        if (getPermissionState(requiredAlias) == PermissionState.GRANTED) {
            call.resolve(permissionResult())
        } else {
            requestPermissionForAlias(requiredAlias, call, "onPermissionResult")
        }
    }

    @PermissionCallback
    private fun onPermissionResult(call: PluginCall) {
        call.resolve(permissionResult())
    }

    private fun permissionResult() = JSObject().apply {
        put("bluetooth", getPermissionState(requiredAlias).toString())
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
        scannedIds.clear()
        PoliBLE.startScan { result ->
            val device = result.device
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
        val adapter = (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        val device = try {
            adapter.getRemoteDevice(deviceId)
        } catch (e: IllegalArgumentException) {
            return call.reject("잘못된 deviceId 입니다: $deviceId", "INVALID_ARGUMENT")
        }

        // context 를 넘겨야 수면 시작·종료(P4·P5)가 처리된다. null 이면 SDK가 조용히 건너뛴다.
        PoliBLE.connectDevice(
            context = appContext,
            device = device,
            onConnState = { state ->
                notifyListeners("connectionStateChange", JSObject().apply {
                    put("deviceId", deviceId)
                    put("state", BandEventMapper.connectionState(state))
                })
            },
            onGattServiceState = { gatt, services ->
                if (gatt == BluetoothGatt.GATT_SUCCESS) configureGatt(deviceId, services)
                else Log.w(TAG, "GATT 서비스 탐색 실패: $gatt")
            },
            onBondState = { },
            onSubscriptionState = { },
            onReceive = { type, response ->
                // 앱이 백그라운드일 때 온 측정 결과도 놓치지 않도록 보관 후 전달한다.
                notifyListeners("protocol", BandEventMapper.toProtocolEvent(type, response), true)
            },
            onWriteCharacteristic = { _, _ -> },
            autoConnect = autoConnect,
        )
        call.resolve()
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
        PoliBLE.disconnectDevice(deviceId)
        call.resolve()
    }

    @PluginMethod
    fun disconnectAll(call: PluginCall) {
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

    // ── 수면 ──────────────────────────────────────────────────────────────

    @PluginMethod
    fun stopSleep(call: PluginCall) {
        val deviceId = call.getString("deviceId") ?: return call.reject("deviceId 가 필요합니다.", "INVALID_ARGUMENT")
        PoliBLE.stopSleepForce(appContext, deviceId)
        call.resolve()
    }
}
