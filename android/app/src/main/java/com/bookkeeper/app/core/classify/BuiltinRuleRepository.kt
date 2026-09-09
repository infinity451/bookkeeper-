package com.bookkeeper.app.core.classify

import android.content.res.AssetManager
import org.json.JSONObject

/**
 * 从 `assets/builtin_rules.json` 加载冻结规则库。
 *
 * 该 JSON 由 `tests/self/stage6_crossend_export.py` 从 Web `BUILTIN_RULES` 机器生成，
 * 携带源文件 SHA-256；Android 侧只读，不得手工修改。
 */
object BuiltinRuleRepository {

    const val ASSET_NAME = "builtin_rules.json"

    fun load(assets: AssetManager): List<BuiltinRule> {
        val text = assets.open(ASSET_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(text)
        val rules = root.getJSONArray("rules")
        return (0 until rules.length()).map { index ->
            val item = rules.getJSONObject(index)
            val keywords = item.getJSONArray("keywords")
            val path = item.getJSONArray("category_path")
            BuiltinRule(
                merchant = item.getString("merchant"),
                keywords = (0 until keywords.length()).map { keywords.getString(it) },
                categoryPath = (0 until path.length()).map { path.getString(it) },
            )
        }
    }

    fun sourceSha256(assets: AssetManager): String {
        val text = assets.open(ASSET_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return JSONObject(text).getJSONObject("_meta").getString("source_sha256")
    }
}
