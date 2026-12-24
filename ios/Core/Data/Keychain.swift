import Foundation
import Security

/// Storage for tokens and API keys.
public protocol SecretStore: Sendable {
    func read(_ account: String) -> Data?
    func write(_ account: String, _ data: Data)
    func delete(_ account: String)
}

/// Items stay on this device and are left out of backups.
public struct Keychain: SecretStore {
    private let service: String

    public init(service: String) {
        self.service = service
    }

    private func query(_ account: String) -> [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
        ]
    }

    public func read(_ account: String) -> Data? {
        var q = query(account)
        q[kSecReturnData as String] = true
        q[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: AnyObject?
        guard SecItemCopyMatching(q as CFDictionary, &result) == errSecSuccess else { return nil }
        return result as? Data
    }

    public func write(_ account: String, _ data: Data) {
        delete(account)
        var q = query(account)
        q[kSecValueData as String] = data
        q[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        SecItemAdd(q as CFDictionary, nil)
    }

    public func delete(_ account: String) {
        SecItemDelete(query(account) as CFDictionary)
    }
}

/// Keeps secrets in memory only.
public final class MemorySecretStore: SecretStore, @unchecked Sendable {
    private let lock = NSLock()
    private var items: [String: Data] = [:]

    public init() {}

    public func read(_ account: String) -> Data? { lock.withLock { items[account] } }
    public func write(_ account: String, _ data: Data) { lock.withLock { items[account] = data } }
    public func delete(_ account: String) { lock.withLock { items[account] = nil } }
}
