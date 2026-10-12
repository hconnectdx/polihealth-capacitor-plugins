package kr.co.hconnect.polihealth.capacitor.samsunghealth

import android.content.Context
import com.getcapacitor.JSArray
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kr.co.hconnect.polihealth_samsung_health_data_android_sdk.HealthDataSdkException
import kr.co.hconnect.polihealth_samsung_health_data_android_sdk.PolihealthSamsungHealthDataAndroidSdk as Sdk

@CapacitorPlugin(name = "SamsungHealth")
class SamsungHealthPlugin : Plugin() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** SDK 권한 키 → JS 이름 */
    private val permissionKeys = mapOf(
        "read_step" to "steps",
        "read_heartRate" to "heartRate",
        "read_oxygenSaturation" to "oxygenSaturation",
        "read_skinTemperature" to "skinTemperature",
    )

    override fun handleOnDestroy() {
        scope.cancel()
    }

    // ── 권한 ──────────────────────────────────────────────────────────────

    @PluginMethod
    override fun checkPermissions(call: PluginCall) = runSdk(call) {
        permissionsToJs(Sdk.checkHealthDataPermission(appContext))
    }

    /** 삼성헬스 권한 화면을 띄우므로 Activity 가 필요하다. */
    @PluginMethod
    override fun requestPermissions(call: PluginCall) {
        val activity = activity ?: return call.reject("화면이 없어 권한을 요청할 수 없습니다.", "NO_ACTIVITY")
        runSdk(call) { permissionsToJs(Sdk.requestHealthDataPermission(activity)) }
    }

    private fun permissionsToJs(result: Map<String, Boolean>) = JSObject().apply {
        permissionKeys.forEach { (sdkKey, jsKey) -> put(jsKey, result[sdkKey] == true) }
    }

    // ── 조회 ──────────────────────────────────────────────────────────────

    @PluginMethod
    fun readSteps(call: PluginCall) = runSdk(call) { records(Sdk.readHealthDataSteps(appContext, days(call))) }

    @PluginMethod
    fun readHeartRate(call: PluginCall) = runSdk(call) { records(Sdk.readHealthDataHeartRate(appContext, days(call))) }

    @PluginMethod
    fun readBloodOxygen(call: PluginCall) = runSdk(call) { records(Sdk.readHealthDataBloodOxygen(appContext, days(call))) }

    @PluginMethod
    fun readSkinTemperature(call: PluginCall) = runSdk(call) {
        records(Sdk.readHealthDataSkinTemperature(appContext, days(call)))
    }

    // ── 공통 ──────────────────────────────────────────────────────────────

    private val appContext: Context get() = context.applicationContext

    private fun days(call: PluginCall): Int = (call.getInt("days") ?: 7).coerceAtLeast(1)

    private fun records(rows: List<Map<String, Any>>) = JSObject().apply {
        put("records", JSArray().apply {
            rows.forEach { row -> put(JSObject().apply { row.forEach { (k, v) -> put(k, v) } }) }
        })
    }

    /** SDK 호출을 코루틴으로 실행하고, 오류는 SDK 오류 코드를 그대로 code 로 돌려준다. */
    private fun runSdk(call: PluginCall, block: suspend () -> JSObject) {
        scope.launch {
            try {
                call.resolve(block())
            } catch (e: HealthDataSdkException) {
                call.reject(e.message ?: e.code.name, e.code.name, e)
            } catch (e: Exception) {
                call.reject(e.message ?: "알 수 없는 오류", "UNKNOWN", e)
            }
        }
    }
}
