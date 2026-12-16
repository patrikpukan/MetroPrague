import Foundation

/// Keeps the saved metro snapshot fresh while the app is visible.
///
/// `run()` reloads straight away when the saved data is missing or at least `reloadInterval`
/// old, then again each time it reaches that age. The app runs it only while its scene is not
/// in the background and cancels it there, so a backgrounded app never polls. A failed attempt,
/// or one whose caller was cancelled, also waits a full interval, so errors and rate limits
/// never cause a tight retry loop.
///
/// Attempts are spaced on a monotonic clock, which the user and the network cannot move, so
/// changing the device's date never makes the loop wait for hours or retry at once. A saved
/// reload time in the future (the date was set back after it) counts as stale, as a board's
/// negative age does.
final class MetroAutoReloader {
    /// Matches the five-minute board freshness limit.
    static let reloadInterval: TimeInterval = 5 * 60

    private let metroData: MetroDataStore
    private let now: () -> Date
    private let monotonicNow: () -> ContinuousClock.Instant
    private let sleep: (Duration) async throws -> Void
    /// Kept between runs, so returning to the app soon after an attempt does not start another.
    private var lastAttempt: ContinuousClock.Instant?

    /// `now` is the wall clock that saved reload times use; `monotonicNow` spaces attempts and
    /// must advance as `sleep` does.
    init(
        metroData: MetroDataStore,
        now: @escaping () -> Date = Date.init,
        monotonicNow: @escaping () -> ContinuousClock.Instant = { ContinuousClock.now },
        sleep: @escaping (Duration) async throws -> Void = { try await Task.sleep(for: $0) }
    ) {
        self.metroData = metroData
        self.now = now
        self.monotonicNow = monotonicNow
        self.sleep = sleep
    }

    /// Reloads whenever the saved data is due, until the calling task is cancelled. Returns at
    /// once when the data source cannot reload (mock builds).
    func run() async {
        while !Task.isCancelled {
            let status = metroData.status
            guard status.canReload else { return }

            let wait = timeUntilDue(reloadedAt: status.reloadedAt)
            if wait > .zero {
                do {
                    try await sleep(wait)
                } catch {
                    return  // Cancelled.
                }
            } else {
                // Recorded before the attempt: the store keeps the download running after this
                // task is cancelled (app backgrounded), and it may fail later. The next run must
                // still wait a full interval instead of retrying straight away.
                lastAttempt = monotonicNow()
                await metroData.reloadAndWait()
            }
        }
    }

    /// How long until the next attempt: the later of the saved data turning stale and a full
    /// interval after the last attempt. Zero or less means now.
    private func timeUntilDue(reloadedAt: Date?) -> Duration {
        let interval = Duration.seconds(Self.reloadInterval)
        var wait = Duration.zero
        if let reloadedAt {
            let age = now().timeIntervalSince(reloadedAt)
            // A negative age (a reload time in the future) is stale, like a board's.
            if age >= 0 { wait = max(wait, interval - .seconds(age)) }
        }
        if let lastAttempt {
            wait = max(wait, interval - lastAttempt.duration(to: monotonicNow()))
        }
        return wait
    }
}
