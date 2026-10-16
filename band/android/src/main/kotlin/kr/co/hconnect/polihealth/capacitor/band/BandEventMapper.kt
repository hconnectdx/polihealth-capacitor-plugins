package kr.co.hconnect.polihealth.capacitor.band

import com.getcapacitor.JSArray
import com.getcapacitor.JSObject
import kr.co.hconnect.polihealth_sdk_android.api.dto.response.SleepEndResponse
import kr.co.hconnect.polihealth_sdk_android_v2.ProtocolType
import kr.co.hconnect.polihealth_sdk_android_v2.api.dto.response.BaseResponse
import kr.co.hconnect.polihealth_sdk_android_v2.api.dto.response.Daily1Response
import kr.co.hconnect.polihealth_sdk_android_v2.api.dto.response.Daily2Response
import kr.co.hconnect.polihealth_sdk_android_v2.api.dto.response.Daily3Response
import kr.co.hconnect.polihealth_sdk_android_v2.api.dto.response.PoliResponse
import kr.co.hconnect.polihealth_sdk_android_v2.api.dto.response.SleepResponse
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 밴드 SDK의 (ProtocolType, PoliResponse) 를 JS 이벤트 객체로 바꾼다.
 * 이벤트 이름·필드는 iOS 플러그인과 같아야 한다 (docs/API_DESIGN.md).
 */
internal object BandEventMapper {

    fun toProtocolEvent(deviceId: String, type: ProtocolType, response: PoliResponse?): JSObject {
        val name = type.name
        return JSObject().apply {
            put("type", name)
            put("deviceId", deviceId)
            put("receivedAt", nowIso())
            put("header", headerOf(name))
            put("isError", name.contains("_ERROR") || isServerFailure(response))
            dataOf(response)?.let {
                put("data", it)
                unitsOf(response)?.let { u -> put("units", u) }
            }
            (response as? BaseResponse)?.let {
                put("retCd", it.retCd ?: JSONObject.NULL)
                put("retMsg", it.retMsg ?: JSONObject.NULL)
            }
        }
    }

    /**
     * SDK는 서버 오류(HTTP 5xx 등)를 잡아 정상 type 그대로 retCd 만 바꿔 보낸다 (예: PROTOCOL_1 + retCd "500").
     * 서버 성공 코드는 "0" 이므로, retCd 가 있는데 "0" 이 아니면 실패로 본다.
     */
    private fun isServerFailure(response: PoliResponse?): Boolean {
        val retCd = (response as? BaseResponse)?.retCd
        return !retCd.isNullOrEmpty() && retCd != "0"
    }

    /** 앱이 이벤트를 받은 시각 (ISO 8601, 휴대폰 현지 시간대) */
    fun nowIso(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).format(Date())

    /** data 의 항목별 단위 (Polihealth 서버 API 정의서 기준) */
    private fun unitsOf(response: PoliResponse?): JSObject? = when (response) {
        is Daily1Response -> JSObject().apply { put("skinTemp", "°C"); put("lux", "lx"); put("mets", "METs") }
        is Daily2Response -> JSObject().apply {
            put("systolic", "mmHg"); put("diastolic", "mmHg"); put("stress", "%"); put("bloodSugarVariability", "%")
        }
        is Daily3Response -> JSObject().apply { put("heartRate", "bpm"); put("spo2", "%") }
        is SleepEndResponse -> JSObject().apply { put("sleepQuality", "점") }
        else -> null
    }

    /** "PROTOCOL_4_SLEEP_START" → 4 */
    private fun headerOf(name: String): Int =
        name.removePrefix("PROTOCOL_").substringBefore('_').toIntOrNull() ?: 0

    private fun dataOf(response: PoliResponse?): JSObject? = when (response) {
        is Daily1Response -> response.ltmModel?.let { m ->
            JSObject().apply {
                put("skinTemp", JSArray().apply { m.skinTemp.forEach { put(timed(it.skinTemp.toDouble(), it.time)) } })
                put("lux", JSArray().apply { m.lux.forEach { put(timed(it.lux.toDouble(), it.time)) } })
                put("mets", JSArray().apply { m.mets.forEach { put(timed(it.mets.toDouble(), it.time)) } })
            }
        }
        is Daily2Response -> response.data?.let { d ->
            JSObject().apply {
                put("systolic", d.userSystolic ?: JSONObject.NULL)
                put("diastolic", d.userDiastolic ?: JSONObject.NULL)
                put("stress", d.userStress ?: JSONObject.NULL)
                put("bloodSugarVariability", d.userHighGlucose ?: JSONObject.NULL)
            }
        }
        is Daily3Response -> response.hrSpO2?.let { h ->
            JSObject().apply {
                put("heartRate", h.heartRate)
                put("spo2", h.spo2)
            }
        }
        is SleepEndResponse -> JSObject().apply {
            put("sleepQuality", response.data?.sleepQuality ?: JSONObject.NULL)
        }
        // 수면 시작(P4)의 sessionId. P6~P9 도 SleepResponse 로 오지만 sessionId 가 없으면 data 를 생략한다.
        is SleepResponse -> response.data?.sessionId?.takeIf { it.isNotEmpty() }?.let { id ->
            JSObject().apply { put("sessionId", id) }
        }
        else -> null
    }

    private fun timed(value: Double, time: String?) = JSObject().apply {
        put("value", value)
        put("time", time ?: JSONObject.NULL)
    }

    /** BluetoothProfile.STATE_* → JS 상태 문자열 */
    fun connectionState(state: Int): String = when (state) {
        1 -> "connecting"
        2 -> "connected"
        3 -> "disconnecting"
        else -> "disconnected"
    }
}
