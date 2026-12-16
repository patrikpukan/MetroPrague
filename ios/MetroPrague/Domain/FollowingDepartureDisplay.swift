import Foundation

/// What Home shows for the departure after the next one: whole minutes, never seconds.
nonisolated enum FollowingDepartureDisplay: Hashable, Sendable {
    case cancelled
    case atStation
    case now
    case inMinutes(Int)
    case atTime(hour: Int, minute: Int)

    /// The display for `departure` at `now`.
    ///
    /// Cancelled wins over at-stop, and at-stop wins over the time. Less than 60 seconds away is
    /// "Now", less than 60 minutes shows whole minutes rounded down, and later departures show
    /// the local hour and minute in `timeZone`.
    static func make(for departure: Departure, now: Date, timeZone: TimeZone)
        -> FollowingDepartureDisplay
    {
        if departure.isCanceled { return .cancelled }
        if departure.isAtStop { return .atStation }

        let secondsUntilDeparture = departure.wholeSecondsUntilDeparture(from: now)
        if secondsUntilDeparture < 60 { return .now }
        if secondsUntilDeparture < 60 * 60 { return .inMinutes(secondsUntilDeparture / 60) }

        let time = departure.localTime(in: timeZone)
        return .atTime(hour: time.hour, minute: time.minute)
    }
}
