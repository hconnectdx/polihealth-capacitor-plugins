import Foundation
import CoreBluetooth
import Capacitor

/// 경찰 밴드(오송밴드) iOS 플러그인. 동봉한 PoliSDK(Vendor/)를 감싼다.
/// 이벤트 이름·필드는 Android 플러그인과 같다 (docs/API_DESIGN.md).
@objc(PoliBandPlugin)
public class PoliBandPlugin: CAPPlugin, CAPBridgedPlugin {
    public let identifier = "PoliBandPlugin"
    public let jsName = "PoliBand"
    public let pluginMethods: [CAPPluginMethod] = [
        CAPPluginMethod(name: "initialize", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setUser", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "checkPermissions", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "requestPermissions", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "startScan", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "stopScan", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "connect", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "disconnect", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "disconnectAll", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getBondedDevices", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "restartDailyMeasurement", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "stopSleep", returnType: CAPPluginReturnPromise)
    ]

    // 앱이 밴드에 보낼 수 있는 명령 (측정 '시작' 명령은 없다)
    private let cmdEcgRestart = "ECG_RESTART"
    private let cmdPoliceStop = "POLICE_STOP"

    /// 수면 측정 중인지 (P4·P6~P9 수신 시 true, P5 수신 시 false)
    private var sleepMeasuring = false
    /// stopSleep 이 밴드의 P5 응답을 기다리는 중일 때의 완료 처리
    private var pendingSleepStop: ((String) -> Void)?

    // 경찰 밴드 GATT (Nordic UART Service)
    private let serviceUUID = "6E400001-B5A3-F393-E0A9-E50E24DCCA9E"
    private let writeUUID = "6E400002-B5A3-F393-E0A9-E50E24DCCA9E"
    private let readUUID = "6E400003-B5A3-F393-E0A9-E50E24DCCA9E"

    /// 검색으로 찾은 기기. 연결할 때 deviceId(UUID)로 찾는다.
    private var peripherals: [UUID: CBPeripheral] = [:]
    private var scanStopWork: DispatchWorkItem?

    // MARK: - 초기화

    /// initialize({ server }) 로 고르는 Polihealth 서버 (폴리헬스 본앱의 빌드별 BASE_URL 과 같음)
    private static let serverUrls = [
        "production": "https://mapi.health-on.co.kr/",
        "staging": "https://mapi-stg.health-on.co.kr/",
        "development": "https://mapi-dev.health-on.co.kr/"
    ]

    @objc func initialize(_ call: CAPPluginCall) {
        // server(운영·스테이지·개발) 중 하나를 고른다. baseUrl 을 주면 그 주소를 우선 쓴다(특수한 경우용).
        let server = call.getString("server")
        guard let baseUrl = call.getString("baseUrl") ?? server.flatMap({ Self.serverUrls[$0] }) else {
            if let server = server {
                return call.reject("server 는 production·staging·development 중 하나여야 합니다: \(server)", "INVALID_ARGUMENT")
            }
            return call.reject("server(production·staging·development)가 필요합니다.", "INVALID_ARGUMENT")
        }
        guard let clientId = call.getString("clientId"),
              let clientSecret = call.getString("clientSecret") else {
            return call.reject("clientId, clientSecret 이 필요합니다.", "INVALID_ARGUMENT")
        }
        PoliAPI.shared.initialize(baseUrl: baseUrl, clientId: clientId, clientSecret: clientSecret)
        call.resolve()
    }

    @objc func setUser(_ call: CAPPluginCall) {
        guard let userSno = call.getInt("userSno"), let userAge = call.getInt("userAge") else {
            return call.reject("userSno, userAge 가 필요합니다.", "INVALID_ARGUMENT")
        }
        PoliAPI.shared.userSno = userSno
        PoliAPI.shared.userAge = userAge
        call.resolve()
    }

    // MARK: - 권한

    @objc override public func checkPermissions(_ call: CAPPluginCall) {
        call.resolve(["bluetooth": Self.permissionState(), "notifications": "granted"])
    }

    /// iOS 는 블루투스 관리자가 처음 만들어질 때 권한 창을 띄운다. 사용자가 고를 때까지 기다렸다가 결과를 돌려준다.
    @objc override public func requestPermissions(_ call: CAPPluginCall) {
        guard CBManager.authorization == .notDetermined else {
            return call.resolve(["bluetooth": Self.permissionState(), "notifications": "granted"])
        }
        DispatchQueue.main.async {
            _ = PoliBLE.shared // HCBle 의 CBCentralManager 생성 → 권한 창
            self.waitForAuthorization(call, remaining: 600) // 최대 60초
        }
    }

    private func waitForAuthorization(_ call: CAPPluginCall, remaining: Int) {
        if CBManager.authorization != .notDetermined || remaining <= 0 {
            return call.resolve(["bluetooth": Self.permissionState(), "notifications": "granted"])
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.1) {
            self.waitForAuthorization(call, remaining: remaining - 1)
        }
    }

    private static func permissionState() -> String {
        switch CBManager.authorization {
        case .allowedAlways: return "granted"
        case .notDetermined: return "prompt"
        default: return "denied"
        }
    }

    // MARK: - 검색

    @objc func startScan(_ call: CAPPluginCall) {
        guard CBManager.authorization == .allowedAlways else {
            return call.reject("블루투스 권한이 없습니다. requestPermissions() 를 먼저 호출하세요.", "PERMISSION_DENIED")
        }
        let timeoutMs = call.getInt("timeoutMs") ?? 10_000
        let namePrefix = call.getString("namePrefix").flatMap { $0.isEmpty ? nil : $0 }
        let includeUnnamed = call.getBool("includeUnnamed") ?? false
        DispatchQueue.main.async {
            var seen = Set<UUID>()
            PoliBLE.shared.scan { [weak self] peripheral, _, rssi in
                guard let self = self else { return }
                // 이름이 없는 기기·다른 기기를 거른다. 엉뚱한 기기에 연결하면 페어링 요청이 뜰 수 있다.
                let name = peripheral.name ?? ""
                if name.isEmpty && (!includeUnnamed || namePrefix != nil) { return }
                if let prefix = namePrefix, !name.hasPrefix(prefix) { return }
                self.peripherals[peripheral.identifier] = peripheral
                guard seen.insert(peripheral.identifier).inserted else { return }
                self.notifyListeners("deviceFound", data: [
                    "deviceId": peripheral.identifier.uuidString,
                    "name": peripheral.name ?? NSNull(),
                    "rssi": rssi.intValue
                ])
            }
            // Android SDK 와 같게, 지정 시간(기본 10초) 후 자동 종료한다.
            self.scanStopWork?.cancel()
            let work = DispatchWorkItem { PoliBLE.shared.stopScan() }
            self.scanStopWork = work
            DispatchQueue.main.asyncAfter(deadline: .now() + .milliseconds(max(timeoutMs, 1)), execute: work)
            call.resolve()
        }
    }

    @objc func stopScan(_ call: CAPPluginCall) {
        DispatchQueue.main.async {
            self.scanStopWork?.cancel()
            PoliBLE.shared.stopScan()
            call.resolve()
        }
    }

    // MARK: - 연결

    @objc func connect(_ call: CAPPluginCall) {
        guard let deviceId = call.getString("deviceId"), let uuid = UUID(uuidString: deviceId) else {
            return call.reject("deviceId 가 올바르지 않습니다.", "INVALID_ARGUMENT")
        }
        DispatchQueue.main.async {
            guard let peripheral = self.peripherals[uuid] ?? PoliBLE.shared.getPeripheral(uuid: uuid) else {
                return call.reject("기기를 찾을 수 없습니다. startScan() 으로 먼저 검색하세요.", "DEVICE_NOT_FOUND")
            }
            self.notifyConnection(deviceId, "connecting")
            PoliBLE.shared.connect(
                peripheral: peripheral,
                onConnState: { [weak self] connected, error in
                    if let error = error { CAPLog.print("PoliBand 연결 오류: \(error.localizedDescription)") }
                    self?.notifyConnection(deviceId, connected ? "connected" : "disconnected")
                },
                onDiscoverCharacteristics: { [weak self] service, characteristics in
                    self?.configureGatt(uuid: uuid, service: service, characteristics: characteristics)
                },
                onReceiveSubscriptionData: { [weak self] type, response in
                    guard let self = self else { return }
                    let event = BandEventMapper.protocolEvent(type, response)
                    DispatchQueue.main.async { self.trackSleepState(event["type"] as? String ?? "") }
                    // 앱이 백그라운드일 때 온 측정 결과도 놓치지 않도록 보관 후 전달한다.
                    self.notifyListeners("protocol", data: event, retainUntilConsumed: true)
                }
            )
            // iOS 는 포그라운드 서비스가 없다. 백그라운드 수신은 Info.plist 의 bluetooth-central 로 한다.
            call.resolve(["keepAlive": false])
        }
    }

    /// 밴드의 NUS 서비스·특성을 지정하고 수신 알림을 켠다. 이 단계가 없으면 밴드는 데이터를 보내지 않는다.
    private func configureGatt(uuid: UUID, service: CBService, characteristics: [CBCharacteristic]) {
        guard service.uuid.uuidString.caseInsensitiveCompare(serviceUUID) == .orderedSame else { return }
        PoliBLE.shared.setService(uuid: uuid, service: service)
        if let read = characteristics.first(where: { $0.uuid.uuidString.caseInsensitiveCompare(readUUID) == .orderedSame }) {
            PoliBLE.shared.setReadChar(uuid: uuid, characteristic: read)
        } else {
            CAPLog.print("PoliBand 읽기 특성 없음: \(readUUID)")
        }
        if let write = characteristics.first(where: { $0.uuid.uuidString.caseInsensitiveCompare(writeUUID) == .orderedSame }) {
            PoliBLE.shared.setWriteChar(uuid: uuid, characteristic: write)
        } else {
            CAPLog.print("PoliBand 쓰기 특성 없음: \(writeUUID)")
        }
        PoliBLE.shared.enableNotifications(uuid: uuid)
    }

    private func trackSleepState(_ type: String) {
        if type == "PROTOCOL_4_SLEEP_START" || ["PROTOCOL_6", "PROTOCOL_7", "PROTOCOL_8", "PROTOCOL_9_HR_SpO2"].contains(type) {
            sleepMeasuring = true
        } else if type.hasPrefix("PROTOCOL_5_SLEEP_END") {
            sleepMeasuring = false
            pendingSleepStop?("band")
        }
    }

    private func notifyConnection(_ deviceId: String, _ state: String) {
        notifyListeners("connectionStateChange", data: ["deviceId": deviceId, "state": state])
    }

    @objc func disconnect(_ call: CAPPluginCall) {
        guard let deviceId = call.getString("deviceId"), let uuid = UUID(uuidString: deviceId) else {
            return call.reject("deviceId 가 올바르지 않습니다.", "INVALID_ARGUMENT")
        }
        DispatchQueue.main.async {
            PoliBLE.shared.disconnect(uuid: uuid)
            call.resolve()
        }
    }

    @objc func disconnectAll(_ call: CAPPluginCall) {
        DispatchQueue.main.async {
            PoliBLE.shared.disconnectAll()
            call.resolve()
        }
    }

    /// iOS 에는 Android 와 같은 페어링 목록이 없어, 현재 연결된 밴드를 돌려준다.
    @objc func getBondedDevices(_ call: CAPPluginCall) {
        DispatchQueue.main.async {
            let devices = self.peripherals.values
                .filter { PoliBLE.shared.isConnected(uuid: $0.identifier) }
                .map { ["deviceId": $0.identifier.uuidString, "name": $0.name ?? NSNull()] as [String: Any] }
            call.resolve(["devices": devices])
        }
    }

    // MARK: - 밴드 명령

    @objc func restartDailyMeasurement(_ call: CAPPluginCall) {
        guard let deviceId = call.getString("deviceId"), let uuid = UUID(uuidString: deviceId) else {
            return call.reject("deviceId 가 올바르지 않습니다.", "INVALID_ARGUMENT")
        }
        DispatchQueue.main.async {
            guard PoliBLE.shared.isConnected(uuid: uuid) else {
                return call.reject("밴드가 연결되어 있지 않습니다: \(deviceId)", "NOT_CONNECTED")
            }
            PoliBLE.shared.writeData(uuid: uuid, Data(self.cmdEcgRestart.utf8))
            call.resolve()
        }
    }

    /// 수면 측정 종료. Android·본앱과 같은 순서:
    /// 측정 중이면 밴드에 POLICE_STOP → 밴드가 P5 로 답하면 서버 종료까지 처리된다.
    /// 3초 안에 답이 없거나 측정 중이 아니면 서버 세션만 강제 종료한다.
    @objc func stopSleep(_ call: CAPPluginCall) {
        guard let deviceId = call.getString("deviceId"), let uuid = UUID(uuidString: deviceId) else {
            return call.reject("deviceId 가 올바르지 않습니다.", "INVALID_ARGUMENT")
        }
        DispatchQueue.main.async {
            // 밴드가 연결되어 있지 않으면 종료 명령을 보낼 수 없으므로 서버 세션만 닫는다.
            guard self.sleepMeasuring, PoliBLE.shared.isConnected(uuid: uuid) else {
                self.sleepMeasuring = false
                PoliBLE.shared.stopSleepForce()
                return call.resolve(["stoppedBy": "server"])
            }
            let fallback = DispatchWorkItem { [weak self] in
                self?.pendingSleepStop = nil
                self?.sleepMeasuring = false
                PoliBLE.shared.stopSleepForce()
                call.resolve(["stoppedBy": "server"])
            }
            self.pendingSleepStop = { [weak self] by in
                fallback.cancel()
                self?.pendingSleepStop = nil
                call.resolve(["stoppedBy": by])
            }
            PoliBLE.shared.writeData(uuid: uuid, Data(self.cmdPoliceStop.utf8))
            DispatchQueue.main.asyncAfter(deadline: .now() + 3, execute: fallback)
        }
    }
}
