import Core
import Foundation

/// The versions a report names, so it can be read against the build it came from.
enum AppVersion {
    /// The app's version name, or "?" when the bundle does not say.
    static let name = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "?"

    private static let number = Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String ?? "0"

    #if DEBUG
        private static let type = "debug"
    #else
        private static let type = "release"
    #endif

    /// The version name with the build's number, type and server, so a report names its build.
    static let build = ApiHost.buildName(name, buildNumber: number, buildType: type, server: AppServer.server)

    /// The version with the date and time it was built, as a person reads it.
    static func line(_ strings: Strings) -> String {
        guard let builtAt = BuildTime.of(number) else { return strings.format("settings_version", name) }
        return strings.format("settings_version_built", name, momentLabel(builtAt, now: Date(), locale: strings.locale))
    }
}
