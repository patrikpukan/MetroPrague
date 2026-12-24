import Foundation
import Testing

@testable import MetroPrague

@Suite("MetroPragueApp data source")
struct MetroPragueAppTests {
    @Test("The hosted test process carries the variable the app checks")
    func testHostIsDetectable() {
        #expect(ProcessInfo.processInfo.environment["XCTestConfigurationFilePath"] != nil)
    }

    @Test("Under the test host the app uses mock data")
    func testHostUsesMock() {
        let source = MetroPragueApp.makeDataSource(
            environment: ProcessInfo.processInfo.environment)
        #expect(source is MockMetroDataSource)
    }

    @Test("Outside tests the app is live")
    func appIsLive() {
        #expect(MetroPragueApp.makeDataSource(environment: [:]) is GolemioMetroDataSource)
    }
}
