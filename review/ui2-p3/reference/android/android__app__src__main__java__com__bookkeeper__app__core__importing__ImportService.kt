package com.bookkeeper.app.core.importing

import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.classify.BuiltinRule
import com.bookkeeper.app.core.classify.Classify
import com.bookkeeper.app.core.classify.UserRuleMatch
import com.bookkeeper.app.core.dedupe.DuplicateDetector
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.ExistingTransaction
import com.bookkeeper.app.core.model.ImportRecord
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.transaction.TransactionService
import com.bookkeeper.app.core.validation.LedgerValidators
import com.bookkeeper.app.data.db.LedgerDao

/** 预览单行（status：类目路径 / "unclassified" / "income_default"）。 */
data class ImportPreviewRow(
    val record: ImportRecord,
    val duplicate: Boolean,
    val status: String,
    val pending: Boolean,
)

/** 导入预览（对齐 Web `build_preview` + 预览页"待分类"统计口径）。 */
data class ImportPreview(
    val total: Int,
    val expenseN: Int,
    val incomeN: Int,
    val expenseSumCents: Long,
    val incomeSumCents: Long,
    val duplicateN: Int,
    val duplicateSumCents: Long,
    val pendingN: Int,
    val rows: List<ImportPreviewRow>,
)

data class ImportResult(
    val imported: Int,
    val skipped: Int,
)

/**
 * 账单导入服务（Stage 6.3，口径对齐 Web `importing.build_preview` / `import_records`）。
 *
 * 去重：复用 6.1 `DuplicateDetector`（金额+日期一致 且 备注归一化相同/互为子串；空备注不判）。
 * 预览：收支笔数与金额分列（金额**不含**将跳过的重复行）、重复行数与金额单列、
 *      待分类统计与 Web 预览页一致（含重复行；支出规则未命中即待分类）。
 * 入库：单事务；支出命中规则走规则 source，未命中落"其他·其他"并标 unclassified；
 *      收入默认"其他收入·其他"（manual）；失败整批回滚，不留半批数据。
 */
object ImportService {

    fun preview(
        catalog: CategoryCatalog,
        rules: List<BuiltinRule>,
        userRules: List<UserRuleMatch>,
        existing: List<ExistingTransaction>,
        records: List<ImportRecord>,
    ): ImportPreview {
        val duplicates = DuplicateDetector.markDuplicates(existing, records)
        var expenseN = 0
        var incomeN = 0
        var expenseSum = 0L
        var incomeSum = 0L
        var duplicateSum = 0L
        val rows = records.mapIndexed { index, record ->
            val duplicate = duplicates[index]
            if (duplicate) {
                duplicateSum += record.amountCents
            } else if (record.txType == TxType.EXPENSE) {
                expenseSum += record.amountCents
            } else {
                incomeSum += record.amountCents
            }
            if (record.txType == TxType.EXPENSE) expenseN++ else incomeN++
            val (status, pending) = classifyForPreview(catalog, rules, userRules, record)
            ImportPreviewRow(record, duplicate, status, pending)
        }
        return ImportPreview(
            total = records.size,
            expenseN = expenseN,
            incomeN = incomeN,
            expenseSumCents = expenseSum,
            incomeSumCents = incomeSum,
            duplicateN = duplicates.count { it },
            duplicateSumCents = duplicateSum,
            pendingN = rows.count { it.pending },
            rows = rows,
        )
    }

    /** 确认导入：单事务提交；任何一行失败整批回滚（错误数据不落库）。 */
    fun importRecords(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        rules: List<BuiltinRule>,
        userRules: List<UserRuleMatch>,
        records: List<ImportRecord>,
        existing: List<ExistingTransaction>,
        skipDuplicates: Boolean = true,
    ): ImportResult {
        val duplicates = DuplicateDetector.markDuplicates(existing, records)
        var imported = 0
        var skipped = 0
        dao.inTransaction {
            records.forEachIndexed { index, record ->
                if (duplicates[index] && skipDuplicates) {
                    skipped++
                    return@forEachIndexed
                }
                if (record.amountCents <= 0) {
                    throw IllegalArgumentException("导入记录金额非法（必须为大于 0 的整数分）")
                }
                val categoryId: String
                val source: ClassificationSource
                if (record.txType == TxType.INCOME) {
                    categoryId = TransactionService.fallbackLeaf(catalog, TxType.INCOME).id
                    source = ClassificationSource.MANUAL
                } else {
                    val result = Classify.classify(catalog, rules, userRules, record.remark, record.amountCents, TxType.EXPENSE)
                    val hit = result.categoryId
                    if (hit != null && !result.isUnclassified) {
                        val leaf = catalog.node(hit) ?: throw IllegalArgumentException("规则命中的类目不可用")
                        if (!leaf.isLeaf) throw IllegalArgumentException("规则命中的类目不可用")
                        categoryId = leaf.id
                        source = result.source
                    } else {
                        categoryId = TransactionService.fallbackLeaf(catalog, TxType.EXPENSE).id
                        source = ClassificationSource.UNCLASSIFIED
                    }
                }
                LedgerValidators.ensureLeaf(catalog, categoryId, record.txType)
                dao.insertTransaction(
                    txType = record.txType,
                    amountCents = record.amountCents,
                    categoryId = categoryId,
                    txDate = record.txDate,
                    remark = record.remark,
                    payMethod = PayMethod.OTHER,
                    classificationSource = source,
                )
                imported++
            }
        }
        return ImportResult(imported, skipped)
    }

    private fun classifyForPreview(
        catalog: CategoryCatalog,
        rules: List<BuiltinRule>,
        userRules: List<UserRuleMatch>,
        record: ImportRecord,
    ): Pair<String, Boolean> {
        if (record.txType == TxType.INCOME) return "income_default" to false
        val result = Classify.classify(catalog, rules, userRules, record.remark, record.amountCents, TxType.EXPENSE)
        val hit = result.categoryId
        return if (hit != null && !result.isUnclassified) {
            (catalog.pathOf(hit) ?: "unclassified") to false
        } else {
            "unclassified" to true
        }
    }
}
