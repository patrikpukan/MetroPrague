import Foundation
import Synchronization
import Testing

/// A manual `Date` clock whose `sleep` really suspends until the test moves time past its end
/// with `advance(by:)`. Cancelling a sleeping task makes its `sleep` throw `CancellationError`.
///
/// Unlike `TestClock`, sleeping does not move time, so an endless loop that sleeps between
/// rounds stops at each sleep instead of spinning.
nonisolated final class ManualSleeper: Sendable {
    private struct Sleeper {
        let id: UUID
        let wakeAt: Date
        let continuation: CheckedContinuation<Void, any Error>
    }

    private struct State {
        var now: Date
        var sleepers: [Sleeper] = []
    }

    private let state: Mutex<State>

    init(now: Date) {
        state = Mutex(State(now: now))
    }

    var now: Date { state.withLock { $0.now } }

    /// How many tasks are suspended in `sleep`.
    var sleeperCount: Int { state.withLock { $0.sleepers.count } }

    func sleep(_ duration: Duration) async throws {
        let id = UUID()
        let seconds =
            Double(duration.components.seconds)
            + Double(duration.components.attoseconds) / 1e18
        try await withTaskCancellationHandler {
            try await withCheckedThrowingContinuation { continuation in
                let cancelled = state.withLock { state in
                    // Checked under the lock, so a cancellation either sees this sleeper or
                    // happened before it was added.
                    if Task.isCancelled { return true }
                    state.sleepers.append(
                        Sleeper(
                            id: id, wakeAt: state.now.addingTimeInterval(seconds),
                            continuation: continuation))
                    return false
                }
                if cancelled { continuation.resume(throwing: CancellationError()) }
            }
        } onCancel: {
            let sleeper = state.withLock { state in
                state.sleepers.firstIndex { $0.id == id }.map { state.sleepers.remove(at: $0) }
            }
            sleeper?.continuation.resume(throwing: CancellationError())
        }
    }

    /// Moves time forward by `interval` and wakes every sleeper whose end has been reached.
    func advance(by interval: TimeInterval) {
        let due = state.withLock { state in
            state.now.addTimeInterval(interval)
            let now = state.now
            let due = state.sleepers.filter { $0.wakeAt <= now }
            state.sleepers.removeAll { $0.wakeAt <= now }
            return due
        }
        for sleeper in due { sleeper.continuation.resume() }
    }
}

/// Lets other main-actor work run until `condition` holds, without real sleeps. Records an
/// issue if it never does.
func waitUntil(
    _ condition: () -> Bool, sourceLocation: SourceLocation = #_sourceLocation
) async {
    for _ in 0..<1_000 {
        if condition() { return }
        await Task.yield()
    }
    Issue.record("Condition never became true", sourceLocation: sourceLocation)
}
