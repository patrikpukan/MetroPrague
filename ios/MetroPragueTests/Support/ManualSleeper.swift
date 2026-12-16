import Foundation
import Synchronization

/// Manual clocks whose `sleep` really suspends until the test moves time past its end with
/// `advance(by:)`. Cancelling a sleeping task makes its `sleep` throw `CancellationError`.
///
/// It keeps two clocks, as a device does: a wall clock (`now`, a `Date`) and a monotonic clock
/// (`monotonicNow`). `advance(by:)` moves both; `moveWallClock(by:)` changes only the wall clock,
/// like the user setting the date. Sleeps run on the monotonic clock, as `Task.sleep(for:)`
/// does.
///
/// Unlike `TestClock`, sleeping does not move time, so an endless loop that sleeps between
/// rounds stops at each sleep instead of spinning.
nonisolated final class ManualSleeper: Sendable {
    private struct Sleeper {
        let id: UUID
        let wakeAt: Duration
        let continuation: CheckedContinuation<Void, any Error>
    }

    private struct State {
        var now: Date
        /// Monotonic time since `origin`.
        var elapsed = Duration.zero
        var sleepers: [Sleeper] = []
        /// Tests waiting until enough tasks are sleeping.
        var sleeperWatchers = CountWaiters()
    }

    private let origin = ContinuousClock.now
    private let state: Mutex<State>

    init(now: Date) {
        state = Mutex(State(now: now))
    }

    var now: Date { state.withLock { $0.now } }

    var monotonicNow: ContinuousClock.Instant {
        let elapsed = state.withLock { $0.elapsed }
        return origin.advanced(by: elapsed)
    }

    /// How many tasks are suspended in `sleep`.
    var sleeperCount: Int { state.withLock { $0.sleepers.count } }

    func sleep(_ duration: Duration) async throws {
        let id = UUID()
        try await withTaskCancellationHandler {
            try await withCheckedThrowingContinuation { continuation in
                let watchers: [CheckedContinuation<Void, Never>]? = state.withLock { state in
                    // Checked under the lock, so a cancellation either sees this sleeper or
                    // happened before it was added.
                    if Task.isCancelled { return nil }
                    state.sleepers.append(
                        Sleeper(
                            id: id, wakeAt: state.elapsed + duration,
                            continuation: continuation))
                    return state.sleeperWatchers.takeReached(current: state.sleepers.count)
                }
                guard let watchers else {
                    continuation.resume(throwing: CancellationError())
                    return
                }
                for watcher in watchers { watcher.resume() }
            }
        } onCancel: {
            let sleeper = state.withLock { state in
                state.sleepers.firstIndex { $0.id == id }.map { state.sleepers.remove(at: $0) }
            }
            sleeper?.continuation.resume(throwing: CancellationError())
        }
    }

    /// Returns once `count` tasks are suspended in `sleep`.
    func waitForSleepers(count: Int = 1) async {
        await withCheckedContinuation { continuation in
            let reached = state.withLock {
                $0.sleeperWatchers.add(continuation, target: count, current: $0.sleepers.count)
            }
            if reached { continuation.resume() }
        }
    }

    /// Moves both clocks forward by `interval` and wakes every sleeper whose end has been
    /// reached.
    func advance(by interval: TimeInterval) {
        let due = state.withLock { state in
            state.now.addTimeInterval(interval)
            state.elapsed += .seconds(interval)
            let elapsed = state.elapsed
            let due = state.sleepers.filter { $0.wakeAt <= elapsed }
            state.sleepers.removeAll { $0.wakeAt <= elapsed }
            return due
        }
        for sleeper in due { sleeper.continuation.resume() }
    }

    /// Moves only the wall clock, as a date change in Settings or a network time fix does.
    /// Sleepers are unaffected.
    func moveWallClock(by interval: TimeInterval) {
        state.withLock { $0.now.addTimeInterval(interval) }
    }
}
