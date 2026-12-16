import SwiftUI

extension TimelineSchedule where Self == PeriodicTimelineSchedule {
    /// Fires on every whole second.
    ///
    /// The anchor is a constant date in the past, so the schedule never restarts when a view's
    /// `body` runs again, and every countdown on screen changes together on the whole second.
    static var everySecond: PeriodicTimelineSchedule {
        .periodic(from: Date(timeIntervalSinceReferenceDate: 0), by: 1)
    }
}

extension TimelineViewDefaultContext {
    /// The time to evaluate departures at. A tick's `date` is the whole second, which can be
    /// earlier than a snapshot saved later in that second; using it would give that board a
    /// negative age and show it as stale until the next tick. The render time never is.
    var renderDate: Date { max(date, .now) }
}
