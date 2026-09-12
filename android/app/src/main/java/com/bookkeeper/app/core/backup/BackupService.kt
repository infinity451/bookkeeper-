package com.bookkeeper.app.core.backup

import com.bookkeeper.app.core.budget.BudgetScope
import com.bookkeeper.app.core.budget.BudgetService
import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.dedupe.DuplicateDetector
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.ImportRecord
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * 基础导出 / 恢复（Stage 6.7 · MVE 范围）。
 *
 * 边界（STAGE6-PLAN §四）：只做**本地文件导出 + 从该文件恢复**，用户主动触发；
 * 不做系统分享、云上传、自动备份、云同步。导出文件里**不含任何设备标识/账号/网络信息**。
 *
 * 数据格式：JSON（`format=bookkeeper-backup`, `version=1`），字段与账务模型一一对应；
 * 类目用**路径**（一级·二级）而非本地 id —— 换机/重装后 id 会变，路径才是稳定语义。
 *
 * 恢复口径（写死，避免猜）：
 * - 先**整体校验**（格式/版本/字段类型/日期/金额/枚举），任一非法 → 抛错、**不写任何数据**；
 * - 再在**单个事务**里应用：中途任何异常 → 整批回滚，原账本保持不变；
 * - 交易去重沿用冻结口径（金额+日期一致且备注归一化相同/互为子串 → 判重跳过）；
 * - 用户规则按 `merchant_token` 覆盖更新（既有 upsert 口径）；
 * - 预算按既有 setBudget 口径覆盖更新；
 * - 类目路径在当前冻结树里找不到 → **跳过并计数**（不猜类目、不修改原数据）；
 * - 恢复只做合并（不删除、不清空原账本）。
 */
object BackupService {

    const val FORMAT = "bookkeeper-backup"
    const val VERSION = 1

    data class BackupTransaction(
        val txDate: LocalDate,
        val txType: TxType,
        val amountCents: Long,
        val categoryPath: String,
        val remark: String?,
        val payMethod: PayMethod,
        val classificationSource: ClassificationSource,
    )

    data class BackupRule(val merchantToken: String, val categoryPath: String)

    data class BackupBudget(
        val scopeType: BudgetScope,
        val categoryPath: String?,
        val amountCents: Long,
        /** 悬空预算（原类目已被删除）：导出时保留记录，恢复时跳过（没有可引用的类目）。 */
        val orphan: Boolean = false,
    )

    data class BackupDocument(
        val exportedAt: String,
        val transactions: List<BackupTransaction>,
        val rules: List<BackupRule>,
        val budgets: List<BackupBudget>,
        /** 个人余额（分）；null = 该导出文件不含余额（旧版本导出）→ 恢复时不改动现有余额。 */
        val balanceCents: Long? = null,
    )

    data class RestorePreview(
        val transactions: Int,
        val duplicateTransactions: Int,
        val unknownCategoryTransactions: Int,
        val rules: Int,
        val unknownCategoryRules: Int,
        val budgets: Int,
        val unknownCategoryBudgets: Int,
        val exportedAt: String,
    )

    data class RestoreResult(
        val addedTransactions: Int,
        val skippedDuplicateTransactions: Int,
        val skippedUnknownCategoryTransactions: Int,
        val upsertedRules: Int,
        val skippedUnknownCategoryRules: Int,
        val appliedBudgets: Int,
        val skippedUnknownCategoryBudgets: Int,
    )

    /** 导出结果：JSON 文本 + 各类条目数（供 UI 原样展示，UI 不做任何计算）。 */
    data class ExportResult(val json: String, val transactions: Int, val rules: Int, val budgets: Int)

    /** 恢复写入器（默认实现走 dao/既有预算服务口径；测试可注入以验证回滚）。 */
    interface BackupWriter {
        fun insertTransaction(transaction: BackupTransaction, categoryId: String)
        fun upsertUserRule(merchantToken: String, categoryId: String)
        fun setBudget(scopeType: BudgetScope, categoryPath: String?, amountCents: Long)
    }

    class DefaultBackupWriter(
        private val dao: LedgerDao,
        private val catalog: CategoryCatalog,
    ) : BackupWriter {

        override fun insertTransaction(transaction: BackupTransaction, categoryId: String) {
            dao.insertTransaction(
                txType = transaction.txType,
                amountCents = transaction.amountCents,
                categoryId = categoryId,
                txDate = transaction.txDate,
                remark = transaction.remark,
                payMethod = transaction.payMethod,
                classificationSource = transaction.classificationSource,
            )
        }

        override fun upsertUserRule(merchantToken: String, categoryId: String) {
            dao.upsertUserRule(merchantToken, categoryId)
        }

        override fun setBudget(scopeType: BudgetScope, categoryPath: String?, amountCents: Long) {
            // 预算的 category_path 是**一级类目名**（导出时由 `pathOf` 对一级节点给出），不是叶子路径。
            val categoryId = if (scopeType == BudgetScope.TOTAL) {
                null
            } else {
                catalog.topByName(categoryPath.orEmpty())?.id
            }
            BudgetService.setBudget(dao, catalog, scopeType, amountCents, categoryId)
        }
    }

    // ---------------- 导出 ----------------

    /** 导出为 JSON 文本（只读；不产生任何网络/文件副作用，由调用方决定写到哪里）。 */
    fun exportJson(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        exportedAt: String,
        gateCounters: JSONObject? = null,
    ): String = export(dao, catalog, exportedAt, gateCounters).json

    /**
     * 导出（JSON 文本 + 条目数）。
     *
     * [gateCounters]：Stage 6.8 门禁计数（**仅 4 个整数**，非账务数据），由调用方传入
     * （见 `core/gate/GateCounters`）。导出文件里它只是只读供 Reviewer 核对；**恢复时忽略**。
     */
    fun export(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        exportedAt: String,
        gateCounters: JSONObject? = null,
    ): ExportResult {
        val transactions = dao.transactions().sortedWith(
            compareBy({ it.txDate }, { it.amountCents }, { catalog.pathOf(it.categoryId).orEmpty() })
        )
        val transactionArray = JSONArray().apply {
            transactions.forEach { tx ->
                put(
                    JSONObject().apply {
                        put("tx_date", tx.txDate.toString())
                        put("tx_type", tx.txType.wire)
                        put("amount_cents", tx.amountCents)
                        put("category_path", catalog.pathOf(tx.categoryId) ?: "")
                        put("remark", tx.remark ?: JSONObject.NULL)
                        put("pay_method", tx.payMethod.wire)
                        put("classification_source", tx.classificationSource.wire)
                    }
                )
            }
        }
        val rules = dao.userRules().sortedBy { it.merchantToken }
        val ruleArray = JSONArray().apply {
            rules.forEach { rule ->
                put(
                    JSONObject().apply {
                        put("merchant_token", rule.merchantToken)
                        put("category_path", catalog.pathOf(rule.categoryId) ?: "")
                    }
                )
            }
        }
        val budgetArray = JSONArray().apply {
            dao.budgets().forEach { row ->
                val orphan = row.scopeType == BudgetScope.CATEGORY && row.categoryId == null
                put(
                    JSONObject().apply {
                        put("scope_type", row.scopeType.wire)
                        put("category_path", row.categoryId?.let { catalog.pathOf(it) } ?: JSONObject.NULL)
                        put("amount_cents", row.amountCents)
                        put("orphan", orphan)
                    }
                )
            }
        }
        // 个人余额：属于用户自有数据，随导出携带；旧导出文件没有该字段也能正常恢复（见 parse）。
        val balanceCents = dao.balanceCents()
        return ExportResult(
            json = JSONObject().apply {
                put("format", FORMAT)
                put("version", VERSION)
                put("exported_at", exportedAt)
                put("transactions", transactionArray)
                put("user_rules", ruleArray)
                put("budgets", budgetArray)
                if (balanceCents != null) {
                    put("account_balance", JSONObject().put("amount_cents", balanceCents))
                }
                if (gateCounters != null) put("gate_counters", gateCounters)
            }.toString(2),
            transactions = transactionArray.length(),
            rules = ruleArray.length(),
            budgets = budgetArray.length(),
        )
    }

    // ---------------- 解析与校验（不做任何写入） ----------------

    fun parse(text: String): BackupDocument {
        val root = runCatching { JSONObject(text) }.getOrElse {
            throw IllegalArgumentException("备份文件不是合法 JSON")
        }
        if (root.optString("format") != FORMAT) {
            throw IllegalArgumentException("备份文件格式不匹配（期望 $FORMAT）")
        }
        if (root.optInt("version", -1) != VERSION) {
            throw IllegalArgumentException("备份文件版本不支持（期望 v$VERSION）")
        }
        val exportedAt = root.optString("exported_at", "")
        val transactions = parseArray(root.optJSONArray("transactions") ?: JSONArray()) { item ->
            val txType = TxType.fromWire(item.optString("tx_type"))
                ?: throw IllegalArgumentException("交易类型非法：${item.optString("tx_type")}")
            val amount = item.optLong("amount_cents", -1)
            if (amount <= 0) throw IllegalArgumentException("交易金额必须为大于 0 的整数（分）")
            val date = runCatching { LocalDate.parse(item.optString("tx_date")) }.getOrElse {
                throw IllegalArgumentException("交易日期非法：${item.optString("tx_date")}")
            }
            val path = item.optString("category_path")
            if (path.isEmpty()) throw IllegalArgumentException("交易缺少类目路径")
            BackupTransaction(
                txDate = date,
                txType = txType,
                amountCents = amount,
                categoryPath = path,
                remark = if (item.isNull("remark")) null else item.optString("remark"),
                payMethod = PayMethod.fromWire(item.optString("pay_method")) ?: PayMethod.OTHER,
                classificationSource =
                    ClassificationSource.fromWire(item.optString("classification_source"))
                        ?: ClassificationSource.MANUAL,
            )
        }
        val rules = parseArray(root.optJSONArray("user_rules") ?: JSONArray()) { item ->
            val token = item.optString("merchant_token")
            val path = item.optString("category_path")
            if (token.isEmpty() || path.isEmpty()) {
                throw IllegalArgumentException("用户规则缺少 merchant_token 或 category_path")
            }
            BackupRule(token, path)
        }
        val budgets = parseArray(root.optJSONArray("budgets") ?: JSONArray()) { item ->
            val scope = BudgetScope.fromWire(item.optString("scope_type"))
                ?: throw IllegalArgumentException("预算 scope 非法：${item.optString("scope_type")}")
            val amount = item.optLong("amount_cents", -1)
            if (amount <= 0) throw IllegalArgumentException("预算金额必须为大于 0 的整数（分）")
            val path = if (item.isNull("category_path")) null else item.optString("category_path")
            val orphan = item.optBoolean("orphan", false)
            if (scope == BudgetScope.TOTAL && path != null) {
                throw IllegalArgumentException("总预算不允许指定类目")
            }
            if (scope == BudgetScope.CATEGORY && path.isNullOrEmpty() && !orphan) {
                throw IllegalArgumentException("分类预算必须指定一级类目")
            }
            BackupBudget(scope, path, amount, orphan)
        }
        // 版本兼容：旧导出文件没有 account_balance → balanceCents = null（不报错、不覆盖现有余额）。
        val balanceCents = root.optJSONObject("account_balance")?.let { item ->
            val value = item.opt("amount_cents") as? Number
                ?: throw IllegalArgumentException("account_balance.amount_cents 必须是整数（分）")
            value.toLong()
        }
        return BackupDocument(exportedAt, transactions, rules, budgets, balanceCents)
    }

    private fun <T> parseArray(array: JSONArray, map: (JSONObject) -> T): List<T> =
        (0 until array.length()).map { index ->
            val item = array.optJSONObject(index)
                ?: throw IllegalArgumentException("备份文件元素必须是对象")
            map(item)
        }

    // ---------------- 预览（只读） ----------------

    fun preview(dao: LedgerDao, catalog: CategoryCatalog, document: BackupDocument): RestorePreview {
        val unknownTx = document.transactions.count { catalog.leafByPath(it.categoryPath) == null }
        val known = document.transactions.filter { catalog.leafByPath(it.categoryPath) != null }
        val duplicates = DuplicateDetector.markDuplicates(
            dao.existingTransactions(),
            known.map { ImportRecord(it.txDate, it.amountCents, it.txType, it.remark) },
        ).count { it }
        return RestorePreview(
            transactions = document.transactions.size,
            duplicateTransactions = duplicates,
            unknownCategoryTransactions = unknownTx,
            rules = document.rules.size,
            unknownCategoryRules = document.rules.count { catalog.leafByPath(it.categoryPath) == null },
            budgets = document.budgets.size,
            unknownCategoryBudgets = document.budgets.count { budget ->
                budget.scopeType == BudgetScope.CATEGORY &&
                    (
                        budget.orphan ||
                            catalog.topByName(budget.categoryPath.orEmpty())?.let {
                                it.kind.wire == TxType.EXPENSE.wire
                            } != true
                        )
            },
            exportedAt = document.exportedAt,
        )
    }

    // ---------------- 恢复（单事务；失败整批回滚） ----------------

    fun restore(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        document: BackupDocument,
        writer: BackupWriter = DefaultBackupWriter(dao, catalog),
    ): RestoreResult = dao.inTransaction {
        // 余额先恢复（若有）：它是用户自有数据，恢复失败同样随整批回滚。
        document.balanceCents?.let { dao.setBalanceCents(it) }
        var unknownTx = 0
        val records = mutableListOf<ImportRecord>()
        val prepared = mutableListOf<Pair<BackupTransaction, String>>()
        for (transaction in document.transactions) {
            val leaf = catalog.leafByPath(transaction.categoryPath)
            if (leaf == null) {
                unknownTx += 1
                continue
            }
            prepared.add(transaction to leaf.id)
            records.add(
                ImportRecord(transaction.txDate, transaction.amountCents, transaction.txType, transaction.remark)
            )
        }
        val duplicates = DuplicateDetector.markDuplicates(dao.existingTransactions(), records)
        var added = 0
        var skipped = 0
        prepared.forEachIndexed { index, (transaction, categoryId) ->
            if (duplicates[index]) {
                skipped += 1
            } else {
                writer.insertTransaction(transaction, categoryId)
                added += 1
            }
        }

        var upsertedRules = 0
        var unknownRules = 0
        for (rule in document.rules) {
            val leaf = catalog.leafByPath(rule.categoryPath)
            if (leaf == null) {
                unknownRules += 1
                continue
            }
            writer.upsertUserRule(rule.merchantToken, leaf.id)
            upsertedRules += 1
        }

        var appliedBudgets = 0
        var unknownBudgets = 0
        for (budget in document.budgets) {
            if (budget.scopeType == BudgetScope.CATEGORY) {
                val top = if (budget.orphan) null else catalog.topByName(budget.categoryPath.orEmpty())
                if (top == null || top.kind.wire != TxType.EXPENSE.wire) {
                    unknownBudgets += 1
                    continue
                }
            }
            writer.setBudget(budget.scopeType, budget.categoryPath, budget.amountCents)
            appliedBudgets += 1
        }

        RestoreResult(
            addedTransactions = added,
            skippedDuplicateTransactions = skipped,
            skippedUnknownCategoryTransactions = unknownTx,
            upsertedRules = upsertedRules,
            skippedUnknownCategoryRules = unknownRules,
            appliedBudgets = appliedBudgets,
            skippedUnknownCategoryBudgets = unknownBudgets,
        )
    }
}
