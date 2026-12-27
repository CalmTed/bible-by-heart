import Core
import Foundation
import Security

/// Where the old app kept its sign-in: two generic-password items of expo-secure-store, named
/// `accessToken` and `refreshToken` (the name as UTF-8 bytes in both the account and the generic
/// attribute), under the service "app:no-auth", or "app" from its older versions. This app has the
/// old app's bundle id and team, so it reads the same Keychain.
struct OldAppKeychain: OldAppSession.Keychain {
    private static let services = ["app:no-auth", "app"]
    private static let accessKey = "accessToken"
    private static let refreshKey = "refreshToken"

    func read() -> OldAppSession.Tokens? {
        guard let access = Self.item(Self.accessKey), let refresh = Self.item(Self.refreshKey), !access.isEmpty, !refresh.isEmpty
        else { return nil }
        return OldAppSession.Tokens(accessToken: access, refreshToken: refresh)
    }

    func forget() {
        for service in Self.services {
            for key in [Self.accessKey, Self.refreshKey] { SecItemDelete(Self.query(key, service) as CFDictionary) }
        }
    }

    /// The text of the item `key`, from the first service that holds it.
    private static func item(_ key: String) -> String? {
        for service in services {
            var query = query(key, service)
            query[kSecMatchLimit as String] = kSecMatchLimitOne
            query[kSecReturnData as String] = true
            var found: CFTypeRef?
            if SecItemCopyMatching(query as CFDictionary, &found) == errSecSuccess, let data = found as? Data {
                return String(decoding: data, as: UTF8.self)
            }
        }
        return nil
    }

    private static func query(_ key: String, _ service: String) -> [String: Any] {
        let name = Data(key.utf8)
        return [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrGeneric as String: name,
            kSecAttrAccount as String: name,
        ]
    }
}
