package com.bookkeeper.app.core.transaction

import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.balance.BalanceService
import com.bookkeeper.app.core.classify.BuiltinRule
import com.bookkeeper.app.core.classify.Classify
import com.bookkeeper.app.core.classify.UserRuleMatch
import com.bookkeeper.app.core.model.CategoryNode
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TransactionPage
import com.bookkeeper.app.core.model.TransactionRecord
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.validation.LedgerValidators
import com.bookkeeper.app.data.db.LedgerDao
import java.time.LocalDate

/** 编辑结果：是否成功 + 是否触发了纠错学习（merchant token）。 */
data class UpdateOutcome(
    val ok: Boolean,
    val error: String?,
    val learnedToken: String? = null,
)

/**
 * 确定性账务服务（Stage 6.3：手动新增/编辑/删除/列表/筛选）。
 *
 * 口径严格对齐 Web：`create_transaction` / `update_transaction` / `list_transactions` /
 * `delete_transaction`。金额整数分、类目必须叶子且 kind 一致、自动分类未命中不猜（需兜底）、
 * 编辑默认不重新分类、明确选自动才重跑、用户改类目 → source=manual 并按 1.4 防误学规则学习。
 * UI 只展示本服务返回的数字，不自行计算。
 */
object TransactionService {

    fun fallbackLeaf(catalog: CategoryCatalog, txType: TxType): CategoryNode =
        if (txType == TxType.EXPENSE) {
            catalog.leafByName("其他", "其他") ?: error("缺少支出兜底类目")
        } else {
            catalog.leafByName("其他收入", "其他") ?: error("缺少收入兜底类目")
        }

    /** 新增交易（对齐 Web `create_transaction`）：自动分类在入库前完成，source 随记录落库。 */
    fun createTransaction(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        rules: List<BuiltinRule>,
        userRules: List<UserRuleMatch>,
        amountCents: Long,
        txType: TxType,
        txDate: LocalDate,
        remark: String?,
        classificationMethod: String = "manual",
        categoryId: String? = null,
        fallbackCategoryId: String? = null,
        sourceOverride: ClassificationSource? = null,
        payMethod: PayMethod = PayMethod.OTHER,
    ): String {
        var effectiveCategoryId = categoryId
        var source: ClassificationSource
        if (classificationMethod == "auto") {
            val result = Classify.classify(catalog, rules, userRules, remark, amountCents, txType)
            val hit = result.categoryId
            if (hit != null && !result.isUnclassified) {
                effectiveCategoryId = hit
                source = result.source
            } else {
                effectiveCategoryId = fallbackCategoryId
                    ?: throw IllegalArgumentException("自动分类未命中，请补选类目或确认归'其他'")
                source = ClassificationSource.MANUAL
            }
        } else {
            source = ClassificationSource.MANUAL
        }
        if (sourceOverride != null) {
            source = sourceOverride
        }
        if (effectiveCategoryId == null) throw IllegalArgumentException("必须选择叶子类目")
        if (amountCents <= 0) throw IllegalArgumentException("金额必须为大于 0 的整数（分）")
        val leaf = LedgerValidators.ensureLeaf(catalog, effectiveCategoryId, txType)
        return dao.inTransaction {
            val id = dao.insertTransaction(
                txType = txType,
                amountCents = amountCents,
                categoryId = leaf.id,
                txDate = txDate,
                remark = remark,
                payMethod = payMethod,
                classificationSource = source,
            )
            // 个人余额联动（未设置余额时不联动，见 BalanceService）。
            BalanceService.applyDelta(dao, BalanceService.signedCents(txType, amountCents))
            id
        }
    }

    /**
     * 编辑交易（对齐 Web `update_transaction`）：
     * 默认不重新分类（即使改了备注）；明确 `classification_method="auto"` 才重跑（未命中保留原值）；
     * 用户改选类目 → source=manual；若原来源是规则且能识别商户，则写入/覆盖 UserRule（防误学）。
     */
    fun updateTransaction(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        rules: List<BuiltinRule>,
        userRules: List<UserRuleMatch>,
        id: String,
        amountCents: Long,
        txDate: LocalDate,
        remark: String?,
        payMethod: PayMethod = PayMethod.OTHER,
        classificationMethod: String = "manual",
        categoryId: String? = null,
    ): UpdateOutcome {
        val transaction = dao.transaction(id) ?: throw IllegalArgumentException("交易不存在")
        if (amountCents <= 0) throw IllegalArgumentException("金额必须为大于 0 的整数（分）")

        var newCategoryId = transaction.categoryId
        var newSource = transaction.classificationSource
        var learnedToken: String? = null

        if (classificationMethod == "auto") {
            val result = Classify.classify(catalog, rules, userRules, remark, amountCents, transaction.txType)
            val hit = result.categoryId
            if (hit != null && !result.isUnclassified) {
                LedgerValidators.ensureLeaf(catalog, hit, transaction.txType)
                newCategoryId = hit
                newSource = result.source
            }
            // 未命中：保留原分类与来源（不静默改变）。
        } else if (categoryId != null) {
            val leaf = LedgerValidators.ensureLeaf(catalog, categoryId, transaction.txType)
            if (leaf.id != transaction.categoryId) {
                val oldSource = transaction.classificationSource
                newCategoryId = leaf.id
                newSource = ClassificationSource.MANUAL
                if (oldSource == ClassificationSource.BUILTIN_RULE ||
                    oldSource == ClassificationSource.USER_RULE
                ) {
                    learnedToken = Classify.detectMerchant(rules, transaction.remark)
                }
            }
        }

        dao.inTransaction {
            dao.updateTransaction(
                id = id,
                amountCents = amountCents,
                txDate = txDate,
                remark = remark,
                payMethod = payMethod,
                categoryId = newCategoryId,
                classificationSource = newSource,
            )
            if (learnedToken != null) {
                dao.upsertUserRule(learnedToken, newCategoryId)
            }
            // 个人余额联动：按 (类型, 金额) 差额调整（类型沿用既有口径不可编辑）。
            BalanceService.applyDelta(
                dao,
                BalanceService.deltaForEdit(
                    oldType = transaction.txType,
                    oldAmountCents = transaction.amountCents,
                    newType = transaction.txType,
                    newAmountCents = amountCents,
                ),
            )
        }
        return UpdateOutcome(true, null, learnedToken)
    }

    fun listTransactions(
        dao: LedgerDao,
        start: LocalDate? = null,
        end: LocalDate? = null,
        categoryId: String? = null,
        txType: TxType? = null,
        page: Int = 1,
        pageSize: Int = 20,
    ): TransactionPage = dao.listTransactions(start, end, categoryId, txType, page, pageSize)

    /** 删除交易：撤销该笔对个人余额的影响（未设置余额时不动）。 */
    fun deleteTransaction(dao: LedgerDao, id: String): Boolean {
        val existing = dao.transaction(id) ?: return false
        return dao.inTransaction {
            val deleted = dao.deleteTransaction(id)
            if (deleted) {
                BalanceService.applyDelta(
                    dao,
                    -BalanceService.signedCents(existing.txType, existing.amountCents),
                )
            }
            deleted
        }
    }

    fun getTransaction(dao: LedgerDao, id: String): TransactionRecord? = dao.transaction(id)
}
