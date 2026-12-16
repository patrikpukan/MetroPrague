import Foundation
import Testing

@testable import MetroPrague

@Suite("FollowingDepartureDisplay")
struct FollowingDepartureDisplayTests {
    private let now = Date(timeIntervalSince1970: 1_785_924_000)  // 2026-08-05T10:00:00Z
    private let prague = TimeZone(identifier: "Europe/Prague")!

    private func display(
        secondsFromNow: TimeInterval, isAtStop: Bool = false, isCanceled: Bool = false
    ) -> FollowingDepartureDisplay {
        FollowingDepartureDisplay.make(
            for: Departure(
                tripID: "trip", line: .a, headsign: "Depo Hostivař",
                scheduled: now.addingTimeInterval(secondsFromNow), predicted: nil,
                delaySeconds: nil, isAtStop: isAtStop, isCanceled: isCanceled),
            now: now, timeZone: prague)
    }

    @Test("Cancelled wins over at-stop, and at-stop wins over the time")
    func precedence() {
        #expect(display(secondsFromNow: 120, isAtStop: true, isCanceled: true) == .cancelled)
        #expect(display(secondsFromNow: 120, isCanceled: true) == .cancelled)
        #expect(display(secondsFromNow: 120, isAtStop: true) == .atStation)
    }

    @Test(
        "Whole minutes without seconds; under a minute is now",
        arguments: [
            (-30.0, FollowingDepartureDisplay.now),
            (0, .now),
            (45, .now),
            (59.9, .now),
            (60, .inMinutes(1)),
            (2 * 60 + 45, .inMinutes(2)),
            (3599, .inMinutes(59)),
            (3600, .atTime(hour: 13, minute: 0)),
            (90 * 60, .atTime(hour: 13, minute: 30)),
        ])
    func boundaries(seconds: TimeInterval, expected: FollowingDepartureDisplay) {
        #expect(display(secondsFromNow: seconds) == expected)
    }

    @Test("Labels read \"Next:\" with the shared English copy")
    func labels() {
        #expect(
            String(localized: FollowingDepartureDisplay.inMinutes(2).nextLabel) == "Next: 2 min")
        #expect(String(localized: FollowingDepartureDisplay.now.nextLabel) == "Next: Now")
        #expect(
            String(localized: FollowingDepartureDisplay.atTime(hour: 7, minute: 5).nextLabel)
                == "Next: 07:05")
        #expect(
            String(localized: FollowingDepartureDisplay.cancelled.nextLabel) == "Next: Cancelled")
    }
}
