/// Runs work on the main thread a while from now, as Android's `View.postDelayed`.
@MainActor
enum Later {
    static func run(afterMs ms: Int64, _ work: @escaping @MainActor () -> Void) {
        Task { @MainActor in
            try? await Task.sleep(nanoseconds: UInt64(max(ms, 0)) * 1_000_000)
            work()
        }
    }
}
