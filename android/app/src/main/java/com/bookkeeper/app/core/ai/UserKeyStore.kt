package com.bookkeeper.app.core.ai

import android.content.Context

/**
 * 用户自带 DeepSeek API Key 的**本机**存储（模式 B 专用）。
 *
 * 安全边界（Stage 6.8 要求）：
 * - 只写在 App 私有 SharedPreferences（本机），**不上传、不进 Gateway、不进账本**；
 * - **不进导出文件**（`BackupService` 只导出账务模型与门禁计数，不含本存储）；
 * - **不写日志**：本类不做任何日志输出，Key 也不出现在任何错误消息里；
 * - **不硬编码**：源码/构建产物里没有任何真实 Key，只能由用户在本机输入；
 * - 可修改、可删除（[clear]）。
 */
object UserKeyStore {

    /** SharedPreferences 名（公开常量便于测试清理；内容只有一条 Key）。 */
    const val PREFS_NAME = "bookkeeper_user_ai_key"

    private const val KEY_API = "deepseek_api_key"

    /** 读取 Key；未配置/空白 → null。 */
    fun load(context: Context): String? =
        prefs(context).getString(KEY_API, null)?.trim()?.takeIf { it.isNotEmpty() }

    fun hasKey(context: Context): Boolean = load(context) != null

    fun save(context: Context, key: String) {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) {
            clear(context)
            return
        }
        prefs(context).edit().putString(KEY_API, trimmed).apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_API).apply()
    }

    /** 仅供展示的掩码（不泄露完整 Key）：sk-****abcd；未配置 → null。 */
    fun masked(context: Context): String? {
        val key = load(context) ?: return null
        val tail = key.takeLast(4)
        return "****$tail"
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
