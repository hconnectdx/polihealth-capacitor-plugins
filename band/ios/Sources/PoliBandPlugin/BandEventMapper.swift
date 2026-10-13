import Foundation

/// iOS PoliSDK 의 (ProtocolType, BaseResponse) 를 JS 이벤트로 바꾼다.
/// 이벤트 이름·필드를 Android 플러그인과 똑같이 맞춘다.
enum BandEventMapper {

    /// iOS SDK 이름 → Android(공통) 이름
    private static let nameMap: [String: String] = [
        "PROTOCOL_3": "PROTOCOL_3_HR_SpO2",
        "PROTOCOL_3_ERROR": "PROTOCOL_3_HR_SpO2_ERROR",
        "PROTOCOL_9": "PROTOCOL_9_HR_SpO2"
    ]

    static func protocolEvent(_ type: ProtocolType, _ response: BaseResponse?) -> [String: Any] {
        let name = nameMap[type.rawValue] ?? type.rawValue
        var event: [String: Any] = [
            "type": name,
            "header": header(of: name),
            "isError": name.contains("_ERROR") || isServerFailure(response)
        ]
        if let data = data(of: response) { event["data"] = data }
        if let response = response {
            event["retCd"] = response.retCd
            event["retMsg"] = response.retMsg
        }
        return event
    }

    /// SDK는 서버 오류를 정상 type 그대로 retCd 만 바꿔 보낼 수 있다. 서버 성공 코드는 "0".
    private static func isServerFailure(_ response: BaseResponse?) -> Bool {
        guard let retCd = response?.retCd, !retCd.isEmpty else { return false }
        return retCd != "0"
    }

    /// "PROTOCOL_4_SLEEP_START" → 4
    private static func header(of name: String) -> Int {
        let rest = name.replacingOccurrences(of: "PROTOCOL_", with: "")
        return Int(rest.split(separator: "_").first ?? "") ?? 0
    }

    private static func data(of response: BaseResponse?) -> [String: Any]? {
        switch response {
        case let r as DailyProtocol01Response:
            guard let m = r.data?.ltmModel else { return nil }
            return [
                "skinTemp": m.skinTemp.map { timed(Double($0.skinTemp), $0.time) },
                "lux": m.lux.map { timed(Double($0.lux), $0.time) },
                "mets": m.mets.map { timed(Double($0.mets), $0.time) }
            ]
        case let r as DailyProtocol02Response:
            guard let d = r.data else { return nil }
            return [
                "systolic": d.userSystolic ?? NSNull(),
                "diastolic": d.userDiastolic ?? NSNull(),
                "stress": d.userStress ?? NSNull(),
                "bloodSugarVariability": d.userHighGlucose ?? NSNull()
            ]
        case let r as DailyProtocol03Response:
            guard let h = r.data?.hrSpO2 else { return nil }
            return ["heartRate": h.heartRate ?? NSNull(), "spo2": h.spo2 ?? NSNull()]
        case let r as SleepStopResponse:
            return ["sleepQuality": r.data?.sleepQuality ?? NSNull()]
        case let r as SleepResponse:
            // 수면 시작(P4)의 sessionId. P6~P9 도 SleepResponse 로 오지만 sessionId 가 없으면 생략한다.
            guard let id = r.data?.sessionId, !id.isEmpty else { return nil }
            return ["sessionId": id]
        default:
            return nil
        }
    }

    private static func timed(_ value: Double, _ time: String?) -> [String: Any] {
        ["value": value, "time": time ?? NSNull()]
    }
}
