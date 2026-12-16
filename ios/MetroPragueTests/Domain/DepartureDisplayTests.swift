import Foundation
import Testing

@testable import MetroPrague

@Suite("DepartureDisplay")
struct DepartureDisplayTests {
    private let now = Date(timeIntervalSince1970: 1_785_924_000)  // 2026-08-05T10:00:00Z
    private let prague = TimeZone(identifier: "Europe/Prague")!

    private func departure(
        secondsFromNow: TimeInterval,
        isAtStop: Bool = false,
        isCanceled: Bool = false
    ) -> Departure {
        Departure(
            tripID: "trip", line: .a, headsign: "Depo Hostivař",
            scheduled: now.addingTimeInterval(secondsFromNow), predicted: nil, delaySeconds: nil,
            isAtStop: isAtStop, isCanceled: isCanceled)
    }

    private func display(_ departure: Departure?) -> DepartureDisplay {
        DepartureDisplay.make(for: departure, now: now, timeZone: prague)
    }

    @Test("No departure is no service")
    func noDeparture() {
        #expect(display(nil) == .noService)
    }

    @Test("Cancelled wins over at-stop, and at-stop wins over the time")
    func precedence() {
        #expect(
            display(departure(secondsFromNow: 300, isAtStop: true, isCanceled: true)) == .cancelled)
        #expect(display(departure(secondsFromNow: 300, isAtStop: true)) == .atStation)
    }

    @Test(
        "Time boundaries",
        arguments: [
            (0.0, DepartureDisplay.now),
            (0.9, .now),
            (1, .countdown(minutes: 0, seconds: 1)),
            (30, .countdown(minutes: 0, seconds: 30)),
            (45, .countdown(minutes: 0, seconds: 45)),
            (59, .countdown(minutes: 0, seconds: 59)),
            (59.9, .countdown(minutes: 0, seconds: 59)),
            (60, .countdown(minutes: 1, seconds: 0)),
            (300, .countdown(minutes: 5, seconds: 0)),
            (25 * 60 + 21, .countdown(minutes: 25, seconds: 21)),
            (3599, .countdown(minutes: 59, seconds: 59)),
            (3600, .atTime(hour: 13, minute: 0)),
            (5400, .atTime(hour: 13, minute: 30)),
        ])
    func boundaries(seconds: TimeInterval, expected: DepartureDisplay) {
        #expect(display(departure(secondsFromNow: seconds)) == expected)
    }

    @Test("A past departure is now", arguments: [-90.0, -5, -0.5])
    func pastDeparture(seconds: TimeInterval) {
        #expect(display(departure(secondsFromNow: seconds)) == .now)
    }

    @Test("Whole seconds round down, also before the departure, as Kotlin's Duration does")
    func wholeSecondsFloor() {
        #expect(departure(secondsFromNow: -0.5).wholeSecondsUntilDeparture(from: now) == -1)
        #expect(departure(secondsFromNow: 1.9).wholeSecondsUntilDeparture(from: now) == 1)
    }

    @Test("A countdown uses one numeral system for minutes and seconds")
    func countdownDigitsMatch() {
        var resource = DepartureDisplay.countdown(minutes: 4, seconds: 5).label
        resource.locale = Locale(identifier: "ar_SA")
        #expect(String(localized: resource) == "4:05")
    }

    @Test("The predicted time is used when present")
    func predictedTime() {
        let delayed = Departure(
            tripID: "trip", line: .a, headsign: "X", scheduled: now,
            predicted: now.addingTimeInterval(180), delaySeconds: 180, isAtStop: false,
            isCanceled: false)
        #expect(display(delayed) == .countdown(minutes: 3, seconds: 0))
    }

    @Test("Labels use the shared English copy and a zero-padded 24-hour time")
    func labels() {
        #expect(
            String(localized: DepartureDisplay.countdown(minutes: 25, seconds: 21).label)
                == "25:21")
        #expect(
            String(localized: DepartureDisplay.countdown(minutes: 0, seconds: 5).label) == "0:05")
        #expect(
            String(localized: DepartureDisplay.countdown(minutes: 59, seconds: 59).label)
                == "59:59")
        #expect(String(localized: DepartureDisplay.atTime(hour: 7, minute: 5).label) == "07:05")
        #expect(String(localized: DepartureDisplay.atTime(hour: 23, minute: 45).label) == "23:45")
        #expect(String(localized: DepartureDisplay.stale.label) == "Reload departures in Settings")
    }

    @Test("VoiceOver reads a countdown as a duration, not a clock time")
    func spokenCountdown() {
        let english = Locale(identifier: "en_US")
        #expect(
            DepartureDisplay.spokenCountdown(minutes: 25, seconds: 21, locale: english)
                == "25 minutes, 21 seconds")
        #expect(
            DepartureDisplay.spokenCountdown(minutes: 0, seconds: 45, locale: english)
                == "45 seconds")
    }
}
