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
