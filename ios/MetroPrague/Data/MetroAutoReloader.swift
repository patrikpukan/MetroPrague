import Foundation

/// Keeps the saved metro snapshot fresh while the app is visible.
///
/// `run()` reloads straight away when the saved data is missing or at least `reloadInterval`
/// old, then again each time it reaches that age. The app runs it only while its scene is not
/// in the background and cancels it there, so a backgrounded app never polls. A failed attempt,
/// or one whose caller was cancelled, also waits a full interval, so errors and rate limits
/// never cause a tight retry loop.
final class MetroAutoReloader {
    /// Matches the five-minute board freshness limit.
    static let reloadInterval: TimeInterval = 5 * 60

    private let metroData: MetroDataStore
    private let now: () -> Date
    private let sleep: (Duration) async throws -> Void
    /// Kept between runs, so returning to the app soon after an attempt does not start another.
    private var lastAttempt: Date?

    init(
        metroData: MetroDataStore,
        now: @escaping () -> Date = Date.init,
        sleep: @escaping (Duration) async throws -> Void = { try await Task.sleep(for: $0) }
    ) {
        self.metroData = metroData
        self.now = now
        self.sleep = sleep
    }

    /// Reloads whenever the saved data is due, until the calling task is cancelled. Returns at
    /// once when the data source cannot reload (mock builds).
    func run() async {
        while !Task.isCancelled {
            let status = metroData.status
            guard status.canReload else { return }

            let anchor = [status.reloadedAt, lastAttempt].compactMap(\.self).max()
            let wait = anchor.map {
                $0.addingTimeInterval(Self.reloadInterval).timeIntervalSince(now())
            }
            if let wait, wait > 0 {
                do {
                    try await sleep(.seconds(wait))
                } catch {
                    return  // Cancelled.
                }
            } else {
                // Recorded before the attempt: the store keeps the download running after this
                // task is cancelled (app backgrounded), and it may fail later. The next run must
                // still wait a full interval instead of retrying straight away.
                lastAttempt = now()
                await metroData.reloadAndWait()
            }
        }
    }
}
