/// Keeps the signed-in session on this device, sealed by `vault` (the app's `TokenVault`, whose
/// key lives in the Keychain) for the API `server` this build talks to. Disk work: run it on the
/// task executor, through `Storage`.
public struct SessionStore {
    /// Seals text with a key that never leaves the phone's key store, and opens it again.
    public protocol Vault: Sendable {
        func seal(_ plain: String) throws -> String
        /// The text `seal` made; throws when the sealed text was changed or made with another key.
        func open(_ sealed: String) throws -> String
    }

    private let device: DeviceStore
    private let vault: any Vault
    private let server: ApiHost.Server

    public init(_ device: DeviceStore, vault: any Vault, server: ApiHost.Server) {
        self.device = device
        self.vault = vault
        self.server = server
    }

    /// The saved session, or nil when signed out. A stored session that cannot be opened counts
    /// as signed out: the person signs in again, and the unreadable text is left for `save` to
    /// replace. A session another server issued counts as signed out too, so its tokens are never
    /// sent to the server this build talks to.
    public func load() throws -> Session? {
        guard let sealed = try device.accountSession() else { return nil }
        guard let plain = try? vault.open(sealed), let json = try? Json.decode(plain) else { return nil }
        return try? Self.opened(json, server)
    }

    /// Keeps `session`; a new sign-in, with none before it, is asked about sync again.
    public func save(_ session: Session) throws {
        if try load() == nil { try device.forgetSync() }
        try device.setAccountSession(try vault.seal(try Json.encode(.object(Self.sealedJson(session, server)))))
    }

    /// Signs out: the choice about sync goes with the sign-in.
    public func clear() throws {
        try device.setAccountSession(nil)
        try device.forgetSync()
    }

    /// Keeps `fresh` in place of `old`, or signs out when it is nil, unless the phone holds
    /// another session by now: a late answer never undoes a sign-out or a newer sign-in.
    public func replace(_ old: Session, with fresh: Session?) throws {
        guard try load()?.accessToken == old.accessToken else { return }
        if let fresh { try save(fresh) } else { try clear() }
    }

    private static let serverKey = "server"

    /// What `save` seals: `session` and the `server` that issued it.
    public static func sealedJson(_ session: Session, _ server: ApiHost.Server) -> JsonObject {
        var json = session.toJson()
        json[serverKey] = .string(server.label)
        return json
    }

    /// The session in `json` when `server` issued it, else nil. A session sealed without a
    /// server is production's, the only server the App Store build talked to.
    public static func opened(_ json: JsonValue, _ server: ApiHost.Server) throws -> Session? {
        var issuer = ApiHost.Server.production.label
        if case .string(let named) = json[serverKey] { issuer = named }
        return issuer == server.label ? try Session.from(json) : nil
    }
}
