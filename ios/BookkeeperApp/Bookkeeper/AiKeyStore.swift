// 用户自带 DeepSeek API Key 的存储（模式 B）：iOS Keychain（App 私有，随 App 卸载清除）。
// 纪律：Key 只用于 `Authorization: Bearer` 头；不写账本、不写日志、不进导出。
import Foundation
import Security

protocol AiKeyStoring {
    func load() -> String?
    func save(_ key: String) -> Bool
    func clear() -> Bool
}

/// Keychain 实现（service/account 固定；`kSecAttrAccessibleAfterFirstUnlock`）。
final class KeychainAiKeyStore: AiKeyStoring {

    private let service = "com.bookkeeper.app.ai"
    private let account = "deepseek_api_key"

    func load() -> String? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne,
        ]
        var item: CFTypeRef?
        guard SecItemCopyMatching(query as CFDictionary, &item) == errSecSuccess,
              let data = item as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }

    func save(_ key: String) -> Bool {
        clear()
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlock,
            kSecValueData as String: Data(key.utf8),
        ]
        return SecItemAdd(query as CFDictionary, nil) == errSecSuccess
    }

    func clear() -> Bool {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
        ]
        let status = SecItemDelete(query as CFDictionary)
        return status == errSecSuccess || status == errSecItemNotFound
    }
}

/// 内存实现（测试用；不触碰 Keychain）。
final class InMemoryAiKeyStore: AiKeyStoring {
    private var key: String?
    init(key: String? = nil) { self.key = key }
    func load() -> String? { key }
    func save(_ key: String) -> Bool { self.key = key; return true }
    func clear() -> Bool { key = nil; return true }
}

/// Key 掩码显示（只露末 4 位；不足 4 位则整体打码）。
enum AiKeyMask {

    static func mask(_ key: String?) -> String {
        guard let key, !key.isEmpty else { return "未配置" }
        let suffix = key.count <= 4 ? "" : String(key.suffix(4))
        return "****" + suffix
    }
}
