package kr.co.hconnect.polihealth.capacitor.galaxywatch

import android.Manifest
import android.os.Build
import com.getcapacitor.JSObject
import com.getcapacitor.PermissionState
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import com.getcapacitor.annotation.Permission
import com.getcapacitor.annotation.PermissionCallback
import kr.co.hconnect.polihealth_galaxy_watch_android_sdk.PolihealthGalaxyWatchAndroidSdk

@CapacitorPlugin(
    name = "GalaxyWatch",
    permissions = [
        Permission(
            alias = GalaxyWatchPlugin.ALIAS_BLUETOOTH,
            strings = [Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT],
        ),
        Permission(alias = GalaxyWatchPlugin.ALIAS_LOCATION, strings = [Manifest.permission.ACCESS_FINE_LOCATION]),
        Permission(alias = GalaxyWatchPlugin.ALIAS_NOTIFICATIONS, strings = [Manifest.permission.POST_NOTIFICATIONS]),
    ],
)
class GalaxyWatchPlugin : Plugin() {

    companion object {
        const val ALIAS_BLUETOOTH = "bluetooth"
        const val ALIAS_LOCATION = "location"
        const val ALIAS_NOTIFICATIONS = "notifications"

        /**
         * initialize({ server }) 로 고르는 Polihealth 서버 (밴드 플러그인과 같은 주소).
         * 본앱 debugDev 의 BASE_URL_JWT(healthon-service-dev.azurewebsites.net)는 DNS 에 없는 주소라 쓰지 않는다.
         * 워치 API(poli/day/protocol2-1, poli/sleep 하위)는 mapi-dev 에 있다.
         */
        private val SERVER_URLS = mapOf(
            "production" to "https://mapi.health-on.co.kr/",
            "staging" to "https://mapi-stg.health-on.co.kr/",
            "development" to "https://mapi-dev.health-on.co.kr/",
        )
    }

    private val bleAlias: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) ALIAS_BLUETOOTH else ALIAS_LOCATION

    private val needsNotificationPermission: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    override fun load() {
        // 웹뷰가 없던 동안 쌓인 이벤트도 여기서 한꺼번에 전달된다.
        WatchEventBus.attach { name, data -> notifyListeners(name, data, true) }
    }

    override fun handleOnDestroy() {
        WatchEventBus.detach()
    }

    // ── 초기화 ────────────────────────────────────────────────────────────

    @PluginMethod
    fun initialize(call: PluginCall) {
        // server(운영·스테이지·개발) 중 하나를 고른다. baseUrl 을 주면 그 주소를 우선 쓴다(특수한 경우용).
        val server = call.getString("server")
        val baseUrl = call.getString("baseUrl")
            ?: server?.let { SERVER_URLS[it] ?: return call.reject("server 는 production·staging·development 중 하나여야 합니다: $it", "INVALID_ARGUMENT") }
            ?: return call.reject("server(production·staging·development)가 필요합니다.", "INVALID_ARGUMENT")
        val config = WatchConfig(
            baseUrl = baseUrl,
            clientId = call.getString("clientId") ?: return call.reject("clientId 가 필요합니다.", "INVALID_ARGUMENT"),
            clientSecret = call.getString("clientSecret") ?: return call.reject("clientSecret 이 필요합니다.", "INVALID_ARGUMENT"),
            autoUpload = call.getBoolean("autoUpload", true) ?: true,
            forwardSensorData = call.getBoolean("forwardSensorData", false) ?: false,
        )
        try {
            WatchConfigStore.save(context, config)
            WatchSdk.init(context.applicationContext, config)
            call.resolve()
        } catch (e: Exception) {
            call.reject("초기화 실패: ${e.message}", "INIT_FAILED", e)
        }
    }

    @PluginMethod
    fun setUser(call: PluginCall) {
        val userSno = call.getInt("userSno") ?: return call.reject("userSno 가 필요합니다.", "INVALID_ARGUMENT")
        val userAge = call.getInt("userAge") ?: return call.reject("userAge 가 필요합니다.", "INVALID_ARGUMENT")
        WatchConfigStore.saveUser(context, userSno, userAge)
        PolihealthGalaxyWatchAndroidSdk.setHealthOnUser(userSno = userSno, userAge = userAge)
        call.resolve()
    }

    // ── 권한 ──────────────────────────────────────────────────────────────

    @PluginMethod
    override fun checkPermissions(call: PluginCall) = call.resolve(permissionResult())

    @PluginMethod
    override fun requestPermissions(call: PluginCall) {
        val aliases = buildList {
            if (getPermissionState(bleAlias) != PermissionState.GRANTED) add(bleAlias)
            if (needsNotificationPermission && getPermissionState(ALIAS_NOTIFICATIONS) != PermissionState.GRANTED) {
                add(ALIAS_NOTIFICATIONS)
            }
        }
        if (aliases.isEmpty()) call.resolve(permissionResult())
        else requestPermissionForAliases(aliases.toTypedArray(), call, "onPermissionResult")
    }

    @PermissionCallback
    private fun onPermissionResult(call: PluginCall) = call.resolve(permissionResult())

    private fun permissionResult() = JSObject().apply {
        put("bluetooth", getPermissionState(bleAlias).toString())
        put(
            "notifications",
            if (needsNotificationPermission) getPermissionState(ALIAS_NOTIFICATIONS).toString()
            else PermissionState.GRANTED.toString(),
        )
    }

    // ── 수신 서비스 ────────────────────────────────────────────────────────

    @PluginMethod
    fun start(call: PluginCall) {
        // 워치 SDK 수신 서비스는 Android 8(API 26) 이상 기능(포그라운드 서비스 시작·알림 채널)을 버전 확인 없이 쓴다.
        // 갤럭시워치(Wear OS)도 Android 8 미만 폰과는 페어링되지 않으므로, 그 아래에서는 시작하지 않는다.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return call.reject("갤럭시워치 연동은 Android 8.0 이상에서만 지원합니다.", "UNSUPPORTED_OS")
        }
        if (!WatchSdk.isInitialized) {
            return call.reject("initialize() 를 먼저 호출하세요.", "NOT_INITIALIZED")
        }
        if (getPermissionState(bleAlias) != PermissionState.GRANTED) {
            return call.reject("블루투스 권한이 없습니다. requestPermissions() 를 먼저 호출하세요.", "PERMISSION_DENIED")
        }
        try {
            PolihealthGalaxyWatchAndroidSdk.start(context)
            call.resolve()
        } catch (e: Exception) {
            call.reject("서비스 시작 실패: ${e.message}", "START_FAILED", e)
        }
    }

    @PluginMethod
    fun stop(call: PluginCall) {
        PolihealthGalaxyWatchAndroidSdk.stop(context)
        call.resolve()
    }

    @PluginMethod
    fun isRunning(call: PluginCall) {
        call.resolve(JSObject().apply { put("running", PolihealthGalaxyWatchAndroidSdk.isRunning()) })
    }

    @PluginMethod
    fun stopSleepMeasurement(call: PluginCall) {
        PolihealthGalaxyWatchAndroidSdk.stopSleepMeasurement(context)
        call.resolve()
    }
}
