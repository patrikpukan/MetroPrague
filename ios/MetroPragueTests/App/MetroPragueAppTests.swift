import Foundation
import Testing

@testable import MetroPrague

@Suite("MetroPragueApp data source")
struct MetroPragueAppTests {
    private let dummyKey = "not-a-real-key"

    @Test("The hosted test process carries the variable the app checks")
    func testHostIsDetectable() {
        #expect(ProcessInfo.processInfo.environment["XCTestConfigurationFilePath"] != nil)
    }

    @Test("Under the test host the app uses mock data even with a key")
    func testHostUsesMock() {
        let source = MetroPragueApp.makeDataSource(
            apiKey: dummyKey, environment: ProcessInfo.processInfo.environment)
        #expect(source is MockMetroDataSource)
    }

    @Test("Outside tests a key makes the app go live")
    func keyGoesLive() {
        let source = MetroPragueApp.makeDataSource(apiKey: dummyKey, environment: [:])
        #expect(source is GolemioMetroDataSource)
    }

    @Test("Without a key the app uses mock data")
    func noKeyUsesMock() {
        #expect(MetroPragueApp.makeDataSource(apiKey: nil, environment: [:]) is MockMetroDataSource)
    }
}
