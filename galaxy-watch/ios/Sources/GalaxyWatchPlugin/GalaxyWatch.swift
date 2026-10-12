import Foundation

@objc public class GalaxyWatch: NSObject {
    @objc public func echo(_ value: String) -> String {
        print(value)
        return value
    }
}
