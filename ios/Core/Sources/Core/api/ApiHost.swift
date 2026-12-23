/// The bbh-api server a build talks to for passage text, accounts and reports. Debug builds and
/// the staging workflow's build use staging; only the production workflow's build uses
/// production. The build's `BBH_SERVER` setting picks it, read by the app from its Info.plist.
public enum ApiHost {
    public enum Server: String, CaseIterable, Sendable {
        case staging
        case production

        public var label: String { rawValue }

        public var url: String {
            switch self {
            case .staging: "https://staging.biblebyheart.app/"
            case .production: "https://biblebyheart.app/"
            }
        }
    }

    /// The server named `label`; nil for a name that is no server, which the app refuses to start
    /// with rather than guess one.
    public static func server(_ label: String) -> Server? { Server(rawValue: label) }

    /// `versionName` with the build number, the build type unless it is a release, and the server,
    /// such as "0.3.12+261221123.debug.staging" or "0.3.12+261221123.production".
    public static func buildName(_ versionName: String, buildNumber: String, buildType: String, server: Server) -> String {
        let type = buildType == "release" ? "" : "\(buildType)."
        return "\(versionName)+\(buildNumber).\(type)\(server.label)"
    }
}
