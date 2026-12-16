/// Starts `operation` in a new main-actor task and returns once that task has run up to its
/// first suspension, or finished.
///
/// The task signals as soon as it starts, but the caller is on the main actor too, so it can
/// only resume once the task gives the main actor up: at its first `await` that really
/// suspends. Tests use this to know that a caller is already waiting inside the store, without
/// counting yields.
func startOnMainActor<T: Sendable>(
    _ operation: @escaping @MainActor () async -> T
) async -> Task<T, Never> {
    var task: Task<T, Never>?
    await withCheckedContinuation { started in
        task = Task { @MainActor in
            started.resume()
            return await operation()
        }
    }
    // Assigned synchronously above, before the continuation could resume.
    return task!
}
