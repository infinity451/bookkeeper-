package com.bookkeeper.app.core.balance

import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.money.AmountParser
import com.bookkeeper.app.data.db.LedgerDao

/**
 * 个人余额（Stage 6.8 用户反馈 #2）：**用户自己维护的"当前可用金额"**，独立于账本统计。
 *
 * 业务规则（本轮口径）：
 * - 首次使用由用户手动设置；**未设置时不做任何自动联动**（不会假设基数为 0，避免记错）；
 * - 新增收入 → 余额 +金额；新增支出 → 余额 −金额；
 * - 删除交易 → 撤销该笔影响（收入减回、支出加回）；
 * - 编辑交易金额 → 按**差额**调整（类型沿用既有口径不可编辑；若将来允许改类型，
 *   [deltaForEdit] 已按 (类型, 金额) 计算差额）；
 * - 用户可随时手动改成任意值（含 0 与负数），用于纠正现实资金与账本计算的差异；
 *   修改后后续交易继续按新余额自动增减；
 * - 金额一律整数分（复用冻结的 [AmountParser] 解析输入，不做浮点运算）；
 * - **批量导入（历史补录）不联动余额**：导入走 `ImportService` 直插，不经本服务；
 *   如导入后需要对齐，用"调整余额"手动纠正（与"余额用于纠正差异"的定位一致）。
 */
object BalanceService {

    /** 当前余额（分）；null = 未设置。 */
    fun currentCents(dao: LedgerDao): Long? = dao.balanceCents()

    fun isConfigured(dao: LedgerDao): Boolean = dao.balanceCents() != null

    /** 手动设置/修正余额（允许 0 与负数）。 */
    fun setManual(dao: LedgerDao, amountCents: Long) = dao.setBalanceCents(amountCents)

    /**
     * 按差额联动。**未设置余额时不做任何事**（返回 false），避免用猜测的基数累计。
     * @return true 表示已联动
     */
    fun applyDelta(dao: LedgerDao, deltaCents: Long): Boolean {
        val current = dao.balanceCents() ?: return false
        dao.setBalanceCents(current + deltaCents)
        return true
    }

    /** 一笔交易的带符号金额：收入为正、支出为负。 */
    fun signedCents(txType: TxType, amountCents: Long): Long =
        if (txType == TxType.INCOME) amountCents else -amountCents

    /** 编辑交易的差额（新 − 旧），供联动使用。 */
    fun deltaForEdit(
        oldType: TxType,
        oldAmountCents: Long,
        newType: TxType,
        newAmountCents: Long,
    ): Long = signedCents(newType, newAmountCents) - signedCents(oldType, oldAmountCents)

    /**
     * 解析用户输入的余额（元）：整数分，允许可选负号与前导零，允许 0。
     * 复用冻结的 [AmountParser]（最多两位小数、拒绝非法字符），只额外允许 "0" 与负号，
     * 保持"不静默四舍五入、不用浮点"的口径。
     * @return 解析出的分数；非法输入 → null
     */
    fun parseInput(text: String): Long? {
        val normalized = AmountParser.normalize(text)
        if (normalized.isEmpty()) return null
        val negative = normalized.startsWith("-")
        val magnitudeText = if (negative) normalized.removePrefix("-") else normalized
        if (magnitudeText.isEmpty()) return null
        val magnitude = if (magnitudeText == "0" || magnitudeText == "0.0" || magnitudeText == "0.00") {
            0L
        } else {
            runCatching { AmountParser.parse(magnitudeText) }.getOrNull() ?: return null
        }
        return if (negative) -magnitude else magnitude
    }
}
