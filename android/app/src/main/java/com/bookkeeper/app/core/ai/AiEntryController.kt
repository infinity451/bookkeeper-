package com.bookkeeper.app.core.ai

import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.classify.BuiltinRule
import com.bookkeeper.app.core.classify.Classify
import com.bookkeeper.app.core.classify.UserRuleMatch
import com.bookkeeper.app.core.date.DateParser
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.money.NaturalLanguageAmountParser
import com.bookkeeper.app.core.transaction.TransactionService
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.prefs.DraftStore
import java.time.LocalDate

/**
 * AI 记账入口控制器（纯逻辑，UI 无关；可单测）。
 *
 * 链路（与 Stage 3 冻结口径一致）：
 * 本地确定性金额/日期解析 → 本地方向启发 → 规则优先（命中则不调 LLM）→
 * Gateway（LLM 只给方向/商户/场景/候选）→ 候选按本地冻结树校验 → 用户确认 → 确定性入账。
 *
 * 死规矩：金额/日期只来自本地解析；LLM 不得生成/修改；未命中不猜分类；
 * 网关失败 → error 且保留草稿，可转手动。
 */
class AiEntryController(
    private val catalog: CategoryCatalog,
    private val rules: List<BuiltinRule>,
    private val gateway: Gateway,
    private val userRulesProvider: () -> List<UserRuleMatch>,
    private val draftStore: DraftStore,
    private val today: () -> LocalDate = { LocalDate.now() },
) {

    fun parse(text: String): AiParseState {
        val remark = text.trim()
        if (remark.isEmpty()) {
            return error("empty_text", "请输入要记的内容（例如：午饭 30 元）", remark, null, null, null)
        }
        // 网关失败/离线也要保住输入：先落草稿。
        draftStore.save(remark)

        val amount = NaturalLanguageAmountParser.parseAmountFromText(remark)
            ?: return confirm(
                need = AiNeed.AMOUNT,
                message = "未能唯一确定金额，请补充金额（如“30.5 元”）",
                amountCents = null,
                txDate = null,
                txType = TxType.EXPENSE,
                remark = remark,
                candidates = emptyList(),
            )
        val txType = DirectionDetector.detect(remark)
        val dateResult = DateParser.parse(remark, today())
        if (dateResult.ambiguous) {
            return confirm(
                need = AiNeed.DATE,
                message = "日期无法唯一确定，请明确日期（如 9 月 8 日 / 2026-09-08）",
                amountCents = amount,
                txDate = null,
                txType = txType,
                remark = remark,
                candidates = emptyList(),
            )
        }
        val txDate = dateResult.date ?: today()
        val dateNote = if (dateResult.date == null) "默认今天（可修改）" else null

        // 规则优先：支出命中冻结规则 → success，不调用 LLM（金额/日期仍为本地解析）。
        if (txType == TxType.EXPENSE) {
            val ruleResult = Classify.classify(catalog, rules, userRulesProvider(), remark, amount, txType)
            val categoryId = ruleResult.categoryId
            if (categoryId != null && !ruleResult.isUnclassified) {
                return AiParseState(
                    status = AiStatus.SUCCESS,
                    need = null,
                    txType = txType,
                    amountCents = amount,
                    txDate = txDate,
                    dateNote = dateNote,
                    remark = remark,
                    candidates = listOf(
                        AiCandidate(
                            categoryId = categoryId,
                            categoryPath = catalog.pathOf(categoryId),
                            source = ruleResult.source,
                            isDefault = true,
                        )
                    ),
                    errorCode = null,
                    error = null,
                )
            }
        }

        return when (val gatewayResult = gateway.suggest(remark, txType)) {
            is GatewayResult.Failure -> error(
                code = gatewayResult.code,
                message = manualHint(gatewayResult),
                remark = remark,
                amountCents = amount,
                txDate = txDate,
                txType = txType,
            )
            is GatewayResult.Ok -> {
                val effectiveType =
                    if (gatewayResult.direction == "income" && txType == TxType.EXPENSE) TxType.INCOME else txType
                confirm(
                    need = AiNeed.CATEGORY,
                    message = "请选择类目（可直接选“未分类”）",
                    amountCents = amount,
                    txDate = txDate,
                    txType = effectiveType,
                    remark = remark,
                    candidates = buildCandidates(effectiveType, gatewayResult.suggestions),
                    dateNote = dateNote,
                )
            }
        }
    }

    /** 确认入账：走确定性账务核心（校验金额/叶子/kind），成功即清草稿。 */
    fun confirm(state: AiParseState, chosenCategoryId: String?, dao: LedgerDao): AiConfirmResult {
        val amount = state.amountCents
            ?: return AiConfirmResult(false, "missing_amount", "缺少金额，请补充后重试", null)
        val txDate = state.txDate
            ?: return AiConfirmResult(false, "missing_date", "缺少日期，请明确后重试", null)
        return try {
            val source = when {
                chosenCategoryId == null -> ClassificationSource.UNCLASSIFIED
                state.status == AiStatus.SUCCESS &&
                    state.candidates.firstOrNull()?.categoryId == chosenCategoryId ->
                    state.candidates.first().source
                else -> ClassificationSource.MANUAL
            }
            // "未分类" → 落对应方向兜底叶子（对齐 Web /api/ai/confirm），再以 unclassified 来源入库。
            val effectiveCategoryId = chosenCategoryId
                ?: TransactionService.fallbackLeaf(catalog, state.txType).id
            val id = TransactionService.createTransaction(
                dao = dao,
                catalog = catalog,
                rules = rules,
                userRules = userRulesProvider(),
                amountCents = amount,
                txType = state.txType,
                txDate = txDate,
                remark = state.remark,
                categoryId = effectiveCategoryId,
                sourceOverride = source,
            )
            draftStore.clear()
            AiConfirmResult(true, null, null, id)
        } catch (error: IllegalArgumentException) {
            AiConfirmResult(false, "invalid", error.message ?: "入账失败", null)
        }
    }

    private fun buildCandidates(txType: TxType, suggestions: List<String>): List<AiCandidate> {
        val candidates = mutableListOf<AiCandidate>()
        if (txType == TxType.INCOME) {
            val fallback = TransactionService.fallbackLeaf(catalog, txType)
            candidates.add(
                AiCandidate(
                    categoryId = fallback.id,
                    categoryPath = catalog.pathOf(fallback.id),
                    source = ClassificationSource.MANUAL,
                    isDefault = true,
                )
            )
        }
        for (suggestion in suggestions.take(3)) {
            val leaf = catalog.leafByPath(suggestion) ?: continue          // 非法建议丢弃
            if (leaf.kind.wire != txType.wire) continue                    // 方向不符丢弃
            if (candidates.any { it.categoryId == leaf.id }) continue       // 去重
            candidates.add(
                AiCandidate(
                    categoryId = leaf.id,
                    categoryPath = catalog.pathOf(leaf.id),
                    source = ClassificationSource.MANUAL,
                    isDefault = false,
                )
            )
        }
        return candidates
    }

    private fun manualHint(failure: GatewayResult.Failure): String = when (failure.code) {
        "unauthorized" -> "网关鉴权失败，请稍后重试或手动选类目记账"
        "rate_limited" -> "请求过于频繁，请稍后重试或手动选类目记账"
        "timeout" -> "AI 响应超时，可重试或手动选类目记账"
        "gateway_unconfigured" -> "服务器未配置网关凭证，可手动选类目记账"
        "llm_unconfigured" -> "服务器未配置 AI，可手动选类目记账"
        else -> "AI 暂不可用（${failure.message}），可重试或手动选类目记账"
    }

    private fun confirm(
        need: AiNeed,
        message: String,
        amountCents: Long?,
        txDate: LocalDate?,
        txType: TxType,
        remark: String,
        candidates: List<AiCandidate>,
        dateNote: String? = null,
    ) = AiParseState(
        status = AiStatus.CONFIRM,
        need = need,
        txType = txType,
        amountCents = amountCents,
        txDate = txDate,
        dateNote = dateNote,
        remark = remark,
        candidates = candidates,
        errorCode = null,
        error = message,
    )

    private fun error(
        code: String,
        message: String,
        remark: String,
        amountCents: Long?,
        txDate: LocalDate?,
        txType: TxType?,
    ) = AiParseState(
        status = AiStatus.ERROR,
        need = null,
        txType = txType ?: TxType.EXPENSE,
        amountCents = amountCents,
        txDate = txDate,
        dateNote = null,
        remark = remark,
        candidates = emptyList(),
        errorCode = code,
        error = message,
    )
}
