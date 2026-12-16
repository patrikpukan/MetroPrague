import Foundation

/// What a screen shows in place of a departure time.
nonisolated enum DepartureDisplay: Hashable, Sendable {
    case noService
    case unavailable
    case stale
    case cancelled
    case atStation
    case now
    /// A live countdown shown as `M:SS`, refreshed every second.
    case countdown(minutes: Int, seconds: Int)
    case atTime(hour: Int, minute: Int)

    /// The display for `departure` at `now`.
    ///
    /// Cancelled wins over at-stop, and at-stop wins over the time. The time until departure is
    /// rounded down to whole seconds: zero or less is "Now", less than 60 minutes is a minutes
    /// and seconds countdown, and later departures show the local hour and minute in `timeZone`.
    static func make(for departure: Departure?, now: Date, timeZone: TimeZone) -> DepartureDisplay {
        guard let departure else { return .noService }
        if departure.isCanceled { return .cancelled }
        if departure.isAtStop { return .atStation }

        let secondsUntilDeparture = departure.wholeSecondsUntilDeparture(from: now)
        if secondsUntilDeparture <= 0 { return .now }
        if secondsUntilDeparture < 60 * 60 {
            return .countdown(
                minutes: secondsUntilDeparture / 60, seconds: secondsUntilDeparture % 60)
        }

        let time = departure.localTime(in: timeZone)
        return .atTime(hour: time.hour, minute: time.minute)
    }
}

extension Departure {
    /// Seconds from `now` until the effective time, rounded down.
    nonisolated func wholeSecondsUntilDeparture(from now: Date) -> Int {
        Int(effectiveTime.timeIntervalSince(now).rounded(.down))
    }

    /// The effective time's hour and minute in `timeZone`.
    nonisolated func localTime(in timeZone: TimeZone) -> (hour: Int, minute: Int) {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        let components = calendar.dateComponents([.hour, .minute], from: effectiveTime)
        return (components.hour ?? 0, components.minute ?? 0)
    }
}
