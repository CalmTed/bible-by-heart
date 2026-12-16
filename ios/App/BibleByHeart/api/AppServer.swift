import Core
import Foundation

/// The bbh-api server this build talks to, from the `BBHServer` key of its Info.plist, which the
/// `BBH_SERVER` build setting fills: staging in the project, production only on the production
/// workflow's command line. A build naming no server stops at launch rather than guess one.
enum AppServer {
    static let server: ApiHost.Server = {
        let label = Bundle.main.object(forInfoDictionaryKey: "BBHServer") as? String ?? ""
        guard let server = ApiHost.server(label) else { fatalError("no bbh-api server named \(label)") }
        return server
    }()

    /// The one client of the app; its calls block, so they run on the task executor.
    static let api: ApiClient = {
        guard let client = ApiClient(host: server.url) else { fatalError("not an https root: \(server.url)") }
        return client
    }()
}
