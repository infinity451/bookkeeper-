package com.bookkeeper.app.core.gate

import android.content.Context
import org.json.JSONObject

/**
 * Stage 6.8 门禁计数（**仅设备本地**；经领导裁决批准的最小取证计数）。
 *
 * 只保存门禁 B 需要的 **4 个整数计数器**，不保存任何账务正文或敏感明细
 * （没有金额、商户、备注、类目、交易 id、也没有逐次事件时间序列）：
 * - [GateCounterSnapshot.confirmShown]：AI 入口 confirm 卡片**展示次数**（= STAGE6-TASKBOOK §4.1 的分母）；
 * - [GateCounterSnapshot.confirmSaved]：在该卡片中**完成保存**的次数（= §4.1 的分子；
 *   接受默认候选或改选类目后保存均计入）；
 * - [GateCounterSnapshot.confirmAbandoned]：卡片展示后未保存就离开/重新解析的次数
 *   （**仍留在分母内**，按 §4.1 单独列出）；
 * - [GateCounterSnapshot.aiError]：AI 不可用（`error` 态）次数（**不进分母**，单独记录）。
 *
 * 边界（与裁决一致）：只写本机 SharedPreferences；**不上传、不埋点、不经过 Gateway、不新增任何统计 SDK**；
 * 不改变任何门禁指标/分子/分母。
 *
 * 注意：**"每日有效记账数量"不在这里计数** —— 直接由账本派生（导出文件里每条交易的日期），
 * 天然排除已删除记录（§4.1：删除的记录不计），避免出现"两套数据对不上"的情况。
 */
object GateCounters {

    /** SharedPreferences 名（公开常量，便于测试清理；内容只有 4 个整数）。 */
    const val PREFS_NAME = "bookkeeper_gate_counters"

    private const val KEY_SHOWN = "confirm_shown"
    private const val KEY_SAVED = "confirm_saved"
    private const val KEY_ABANDONED = "confirm_abandoned"
    private const val KEY_AI_ERROR = "ai_error"

    data class GateCounterSnapshot(
        val confirmShown: Int,
        val confirmSaved: Int,
        val confirmAbandoned: Int,
        val aiError: Int,
    ) {
        /** 导出用 JSON：**只含这 4 个整数键**（供 Reviewer 核对，不含任何账务内容）。 */
        fun toJson(): JSONObject = JSONObject().apply {
            put(KEY_SHOWN, confirmShown)
            put(KEY_SAVED, confirmSaved)
            put(KEY_ABANDONED, confirmAbandoned)
            put(KEY_AI_ERROR, aiError)
        }
    }

    fun snapshot(context: Context): GateCounterSnapshot = GateCounterSnapshot(
        confirmShown = read(context, KEY_SHOWN),
        confirmSaved = read(context, KEY_SAVED),
        confirmAbandoned = read(context, KEY_ABANDONED),
        aiError = read(context, KEY_AI_ERROR),
    )

    fun recordConfirmShown(context: Context) = increment(context, KEY_SHOWN)

    fun recordConfirmSaved(context: Context) = increment(context, KEY_SAVED)

    fun recordConfirmAbandoned(context: Context) = increment(context, KEY_ABANDONED)

    fun recordAiError(context: Context) = increment(context, KEY_AI_ERROR)

    private fun read(context: Context, key: String): Int =
        prefs(context).getInt(key, 0)

    private fun increment(context: Context, key: String) {
        val current = read(context, key)
        prefs(context).edit().putInt(key, current + 1).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
