import Core
import Foundation
import Security

/// Seals the account's tokens with a P-256 key pair that lives in the Keychain, readable only on
/// this phone once it was unlocked after a restart, and never leaves it. A seal is ECIES with
/// AES-GCM: every seal draws its own ephemeral key and nonce, so the same text never seals to the
/// same bytes twice. The sealed text sits in the database, so deleting the app or resetting it
/// leaves no session behind, though the key stays in the Keychain.
struct TokenVault: SessionStore.Vault {
    private static let tag = Data("bbh-account-tokens".utf8)
    private static let algorithm = SecKeyAlgorithm.eciesEncryptionCofactorVariableIVX963SHA256AESGCM

    func seal(_ plain: String) throws -> String {
        guard let publicKey = SecKeyCopyPublicKey(try Self.key()) else { throw InvalidValue("no public key") }
        var error: Unmanaged<CFError>?
        guard let sealed = SecKeyCreateEncryptedData(publicKey, Self.algorithm, Data(plain.utf8) as CFData, &error) else {
            throw Self.failure(error, "not sealed")
        }
        return (sealed as Data).base64EncodedString()
    }

    func open(_ sealed: String) throws -> String {
        guard let bytes = Data(base64Encoded: sealed) else { throw InvalidValue("sealed text is not base64") }
        var error: Unmanaged<CFError>?
        guard let plain = SecKeyCreateDecryptedData(try Self.key(), Self.algorithm, bytes as CFData, &error) else {
            throw Self.failure(error, "not opened")
        }
        return String(decoding: plain as Data, as: UTF8.self)
    }

    /// The private key, made and kept in the Keychain the first time it is asked for.
    private static func key() throws -> SecKey {
        let query: [String: Any] = [
            kSecClass as String: kSecClassKey,
            kSecAttrApplicationTag as String: tag,
            kSecAttrKeyType as String: kSecAttrKeyTypeECSECPrimeRandom,
            kSecReturnRef as String: true,
        ]
        var found: CFTypeRef?
        let status = SecItemCopyMatching(query as CFDictionary, &found)
        if status == errSecSuccess, let found, CFGetTypeID(found) == SecKeyGetTypeID() {
            // The type was checked just above.
            return unsafeDowncast(found, to: SecKey.self)
        }
        // A Keychain not readable now (the phone not unlocked since a restart) keeps its key: a
        // second one would leave the sealed session unopenable.
        guard status == errSecItemNotFound else { throw InvalidValue("the key is not readable now: \(status)") }
        let attributes: [String: Any] = [
            kSecAttrKeyType as String: kSecAttrKeyTypeECSECPrimeRandom,
            kSecAttrKeySizeInBits as String: 256,
            kSecPrivateKeyAttrs as String: [
                kSecAttrIsPermanent as String: true,
                kSecAttrApplicationTag as String: tag,
                kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
            ],
        ]
        var error: Unmanaged<CFError>?
        guard let made = SecKeyCreateRandomKey(attributes as CFDictionary, &error) else { throw failure(error, "no key made") }
        return made
    }

    private static func failure(_ error: Unmanaged<CFError>?, _ what: String) -> InvalidValue {
        InvalidValue("\(what): \(error.map { String(describing: $0.takeRetainedValue()) } ?? "no reason")")
    }
}
