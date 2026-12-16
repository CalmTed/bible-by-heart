/// Which server contract versions this app may talk to. The server reports its version at
/// `ApiEndpoint.apiVersion`; with an incompatible server the app stays fully usable offline and
/// only stops calling it.
///
/// Mirrors the bbh-shared contract package; a test compares the two when both repositories are
/// checked out side by side.
public enum ApiVersion {
    /// The contract version this app is built against.
    public static let current = "0.0.1"

    /// App contract version to the server versions it can talk to. A table rather than equality,
    /// so a server change that does not break older apps can keep them working.
    private static let compatible: [String: Set<String>] = [
        "0.0.1": ["0.0.1"],
    ]

    /// Whether an app built against `appVersion` may talk to a server reporting `serverVersion`.
    public static func isCompatible(_ serverVersion: String, appVersion: String = current) -> Bool {
        compatible[appVersion]?.contains(serverVersion) ?? (serverVersion == appVersion)
    }
}
