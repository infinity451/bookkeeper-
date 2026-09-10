package com.bookkeeper.app.data.prefs

import android.content.Context

/** AI 入口草稿存储：离线/网关失败时不丢用户输入。 */
interface DraftStore {
    fun save(text: String)
    fun load(): String?
    fun clear()
}

/** SharedPreferences 实现（零新增依赖；仅存用户输入文本，不存账本）。 */
class SharedPreferencesDraftStore(context: Context) : DraftStore {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun save(text: String) {
        prefs.edit().putString(KEY_DRAFT, text).apply()
    }

    override fun load(): String? = prefs.getString(KEY_DRAFT, null)

    override fun clear() {
        prefs.edit().remove(KEY_DRAFT).apply()
    }

    companion object {
        const val PREFS_NAME = "bookkeeper_ai_entry"
        const val KEY_DRAFT = "draft_text"
    }
}
