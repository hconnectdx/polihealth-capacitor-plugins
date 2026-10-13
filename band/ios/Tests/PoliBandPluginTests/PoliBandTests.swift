import XCTest
@testable import PoliBandPlugin

class PoliBandTests: XCTestCase {
    /// iOS SDK 이벤트 이름이 Android 공통 이름으로 바뀌는지 확인
    func testProtocolNameMapping() {
        let event = BandEventMapper.protocolEvent(.PROTOCOL_3, nil)
        XCTAssertEqual(event["type"] as? String, "PROTOCOL_3_HR_SpO2")
        XCTAssertEqual(event["header"] as? Int, 3)
        XCTAssertEqual(event["isError"] as? Bool, false)
    }
}
