/// Tasks waiting until a fake's count reaches a target, such as "one caller is suspended".
///
/// Keep it inside the fake's `Mutex` state, next to the count it watches, so a count change and
/// the check of its waiters happen under one lock. Resume the returned continuations after
/// releasing the lock.
nonisolated struct CountWaiters {
    private var waiters: [(target: Int, continuation: CheckedContinuation<Void, Never>)] = []

    /// Registers `continuation` until the count reaches `target`. Returns `true` when `current`
    /// already has, and then the caller must resume it.
    mutating func add(
        _ continuation: CheckedContinuation<Void, Never>, target: Int, current: Int
    ) -> Bool {
        if current >= target { return true }
        waiters.append((target, continuation))
        return false
    }

    /// Removes and returns the waiters whose target `current` has reached.
    mutating func takeReached(current: Int) -> [CheckedContinuation<Void, Never>] {
        let reached = waiters.filter { $0.target <= current }.map(\.continuation)
        waiters.removeAll { $0.target <= current }
        return reached
    }
}
