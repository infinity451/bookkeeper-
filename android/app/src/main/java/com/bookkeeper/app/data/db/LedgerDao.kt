package com.bookkeeper.app.data.db

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.classify.BuiltinRule
import com.bookkeeper.app.core.model.CategoryKind
import com.bookkeeper.app.core.model.CategoryNode
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.DeleteBlockReason
import com.bookkeeper.app.core.model.DeleteResult
import com.bookkeeper.app.core.model.ExistingTransaction
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TransactionRecord
import com.bookkeeper.app.core.model.TransactionPage
import com.bookkeeper.app.core.budget.BudgetRow
import com.bookkeeper.app.core.budget.BudgetScope
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.model.UserRuleRecord
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * 账本本地数据访问（Stage 6.1 最小集：类目读取/seed 后读取、交易读写、用户规则 upsert、
 * 删除保护）。所有 SQL 使用参数绑定；批量写由调用方开事务（6.3 导入时）。
 */
class LedgerDao(private val helper: LedgerDatabaseHelper) {

    private val db: SQLiteDatabase get() = helper.writableDatabase

    /** 在一个 SQLite 事务中执行 [block]；抛异常自动回滚（导入"单事务/整批回滚"依赖）。 */
    fun <T> inTransaction(block: () -> T): T {
        db.beginTransaction()
        return try {
            val result = block()
            db.setTransactionSuccessful()
            result
        } finally {
            db.endTransaction()
        }
    }

    fun categories(): List<CategoryNode> {
        val result = mutableListOf<CategoryNode>()
        db.query(
            "categories",
            arrayOf("id", "name", "parent_id", "sort_order", "kind", "is_system"),
            null, null, null, null, "sort_order ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    CategoryNode(
                        id = cursor.getString(0),
                        name = cursor.getString(1),
                        parentId = if (cursor.isNull(2)) null else cursor.getString(2),
                        sortOrder = cursor.getInt(3),
                        kind = CategoryKind.fromWire(cursor.getString(4)) ?: CategoryKind.EXPENSE,
                        isSystem = cursor.getInt(5) != 0,
                    )
                )
            }
        }
        return result
    }

    fun catalog(): CategoryCatalog = CategoryCatalog(categories())

    fun insertCategory(
        name: String,
        parentId: String?,
        sortOrder: Int,
        kind: CategoryKind,
        isSystem: Boolean,
    ): String {
        val id = LedgerSchema.newId()
        val values = ContentValues().apply {
            put("id", id)
            put("name", name)
            if (parentId == null) putNull("parent_id") else put("parent_id", parentId)
            put("sort_order", sortOrder)
            put("kind", kind.wire)
            put("is_system", if (isSystem) 1 else 0)
        }
        db.insertOrThrow("categories", null, values)
        return id
    }

    fun insertTransaction(
        txType: TxType,
        amountCents: Long,
        categoryId: String,
        txDate: LocalDate,
        remark: String?,
        payMethod: PayMethod = PayMethod.OTHER,
        classificationSource: ClassificationSource = ClassificationSource.MANUAL,
    ): String {
        val id = LedgerSchema.newId()
        val now = utcNow()
        val values = ContentValues().apply {
            put("id", id)
            put("amount", amountCents)
            put("tx_type", txType.wire)
            put("category_id", categoryId)
            put("tx_date", txDate.toString())
            if (remark == null) putNull("remark") else put("remark", remark)
            put("pay_method", payMethod.wire)
            put("classification_source", classificationSource.wire)
            put("created_at", now)
            put("updated_at", now)
        }
        db.insertOrThrow("transactions", null, values)
        return id
    }

    fun transactions(): List<TransactionRecord> {
        val result = mutableListOf<TransactionRecord>()
        db.query(
            "transactions",
            arrayOf(
                "id", "amount", "tx_type", "category_id", "tx_date", "remark",
                "pay_method", "classification_source", "created_at", "updated_at",
            ),
            null, null, null, null, "tx_date DESC, id DESC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    TransactionRecord(
                        id = cursor.getString(0),
                        amountCents = cursor.getLong(1),
                        txType = TxType.fromWire(cursor.getString(2)) ?: TxType.EXPENSE,
                        categoryId = cursor.getString(3),
                        txDate = LocalDate.parse(cursor.getString(4)),
                        remark = if (cursor.isNull(5)) null else cursor.getString(5),
                        payMethod = PayMethod.fromWire(cursor.getString(6)) ?: PayMethod.OTHER,
                        classificationSource =
                            ClassificationSource.fromWire(cursor.getString(7))
                                ?: ClassificationSource.MANUAL,
                        createdAtUtc = cursor.getString(8),
                        updatedAtUtc = cursor.getString(9),
                    )
                )
            }
        }
        return result
    }

    fun countTransactions(): Int = count("transactions", "1=1", emptyArray())

    fun transaction(id: String): TransactionRecord? {
        db.query(
            "transactions",
            arrayOf(
                "id", "amount", "tx_type", "category_id", "tx_date", "remark",
                "pay_method", "classification_source", "created_at", "updated_at",
            ),
            "id=?", arrayOf(id), null, null, null,
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toTransaction() else null
        }
    }

    fun updateTransaction(
        id: String,
        amountCents: Long,
        txDate: LocalDate,
        remark: String?,
        payMethod: PayMethod,
        categoryId: String,
        classificationSource: ClassificationSource,
    ): Boolean {
        val values = ContentValues().apply {
            put("amount", amountCents)
            put("tx_date", txDate.toString())
            if (remark == null) putNull("remark") else put("remark", remark)
            put("pay_method", payMethod.wire)
            put("category_id", categoryId)
            put("classification_source", classificationSource.wire)
            put("updated_at", utcNow())
        }
        return db.update("transactions", values, "id=?", arrayOf(id)) > 0
    }

    fun deleteTransaction(id: String): Boolean =
        db.delete("transactions", "id=?", arrayOf(id)) > 0

    /**
     * 流水分页查询（对齐 Web `list_transactions`）：日期**闭区间**、类目/类型筛选、
     * 每页固定 20 条、`tx_date DESC, id DESC`；页码越界自动收敛到有效范围。
     */
    fun listTransactions(
        start: LocalDate? = null,
        end: LocalDate? = null,
        categoryId: String? = null,
        txType: TxType? = null,
        page: Int = 1,
        pageSize: Int = 20,
    ): TransactionPage {
        val conditions = mutableListOf<String>()
        val args = mutableListOf<String>()
        if (start != null) { conditions.add("tx_date >= ?"); args.add(start.toString()) }
        if (end != null) { conditions.add("tx_date <= ?"); args.add(end.toString()) }
        if (categoryId != null) { conditions.add("category_id = ?"); args.add(categoryId) }
        if (txType != null) { conditions.add("tx_type = ?"); args.add(txType.wire) }
        val where = conditions.joinToString(" AND ").ifEmpty { null }
        val total = db.query(
            "transactions", arrayOf("COUNT(*)"), where, args.toTypedArray(), null, null, null,
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
        val pages = maxOf(1, (total + pageSize - 1) / pageSize)
        val safePage = page.coerceIn(1, pages)
        val offset = (safePage - 1) * pageSize
        val sql = buildString {
            append(
                "SELECT id, amount, tx_type, category_id, tx_date, remark, pay_method, " +
                    "classification_source, created_at, updated_at FROM transactions"
            )
            if (where != null) append(" WHERE ").append(where)
            append(" ORDER BY tx_date DESC, id DESC LIMIT ").append(pageSize).append(" OFFSET ").append(offset)
        }
        val items = mutableListOf<TransactionRecord>()
        db.rawQuery(sql, args.toTypedArray()).use { cursor ->
            while (cursor.moveToNext()) items.add(cursor.toTransaction())
        }
        return TransactionPage(items, total, safePage, pages)
    }

    fun existingTransactions(): List<ExistingTransaction> = transactions().map {
        ExistingTransaction(
            txDate = it.txDate,
            amountCents = it.amountCents,
            txType = it.txType,
            remark = it.remark,
        )
    }

    fun upsertUserRule(merchantToken: String, categoryId: String): String {
        val existingId = db.query(
            "user_rules", arrayOf("id"), "merchant_token=?", arrayOf(merchantToken),
            null, null, null,
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        val now = utcNow()
        return if (existingId == null) {
            val id = LedgerSchema.newId()
            val values = ContentValues().apply {
                put("id", id)
                put("merchant_token", merchantToken)
                put("category_id", categoryId)
                put("created_at", now)
                put("updated_at", now)
            }
            db.insertOrThrow("user_rules", null, values)
            id
        } else {
            val values = ContentValues().apply {
                put("category_id", categoryId)
                put("updated_at", now)
            }
            db.update("user_rules", values, "id=?", arrayOf(existingId))
            existingId
        }
    }

    fun userRules(): List<UserRuleRecord> {
        val result = mutableListOf<UserRuleRecord>()
        db.query(
            "user_rules",
            arrayOf("id", "merchant_token", "category_id", "created_at", "updated_at"),
            null, null, null, null, "created_at ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    UserRuleRecord(
                        id = cursor.getString(0),
                        merchantToken = cursor.getString(1),
                        categoryId = cursor.getString(2),
                        createdAtUtc = cursor.getString(3),
                        updatedAtUtc = cursor.getString(4),
                    )
                )
            }
        }
        return result
    }

    // ---------------- Stage 6.5 预算 ----------------

    /**
     * 全部预算记录：对齐 Web `get_budgets` 的排序口径（scope_type, created_at），
     * 并追加 `id` 作为兜底次序——created_at 为秒级，同秒写入时 Web/Android 的返回顺序
     * 都不稳定（跨端口径未定义该次序），本端固定为确定性顺序，便于展示与断言。
     */
    fun budgets(): List<BudgetRow> {
        val result = mutableListOf<BudgetRow>()
        db.query(
            "budgets",
            arrayOf("id", "scope_type", "category_id", "amount_cents", "created_at", "updated_at"),
            null, null, null, null, "scope_type ASC, created_at ASC, id ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    BudgetRow(
                        id = cursor.getString(0),
                        scopeType = BudgetScope.fromWire(cursor.getString(1)) ?: BudgetScope.TOTAL,
                        categoryId = if (cursor.isNull(2)) null else cursor.getString(2),
                        amountCents = cursor.getLong(3),
                        createdAtUtc = cursor.getString(4),
                        updatedAtUtc = cursor.getString(5),
                    )
                )
            }
        }
        return result
    }

    fun findBudget(scopeType: BudgetScope, categoryId: String?): BudgetRow? =
        budgets().firstOrNull { it.scopeType == scopeType && it.categoryId == categoryId }

    fun insertBudget(scopeType: BudgetScope, categoryId: String?, amountCents: Long): String {
        val id = LedgerSchema.newId()
        val now = utcNow()
        val values = ContentValues().apply {
            put("id", id)
            put("scope_type", scopeType.wire)
            if (categoryId == null) putNull("category_id") else put("category_id", categoryId)
            put("amount_cents", amountCents)
            put("created_at", now)
            put("updated_at", now)
        }
        db.insertOrThrow("budgets", null, values)
        return id
    }

    fun updateBudgetAmount(id: String, amountCents: Long): Boolean {
        val values = ContentValues().apply {
            put("amount_cents", amountCents)
            put("updated_at", utcNow())
        }
        return db.update("budgets", values, "id=?", arrayOf(id)) > 0
    }

    // ---------------- Stage 6.8 个人余额（单行，用户自己维护） ----------------

    /** 当前余额（分）；**未设置 → null**（用于区分"未初始化"与"余额为 0"）。 */
    fun balanceCents(): Long? {
        db.query(
            "account_balance", arrayOf("amount_cents"), "id=?", arrayOf(BALANCE_ROW_ID),
            null, null, null,
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getLong(0) else null
        }
    }

    /** 写入/覆盖余额（整数分；允许 0 与负数）。 */
    fun setBalanceCents(amountCents: Long) {
        db.execSQL(
            "INSERT OR REPLACE INTO account_balance(id, amount_cents, updated_at) VALUES(?,?,?)",
            arrayOf(BALANCE_ROW_ID, amountCents, utcNow()),
        )
    }

    /** 未设置时删除该行（用于测试与"清空余额"）。 */
    fun clearBalance(): Boolean =
        db.delete("account_balance", "id=?", arrayOf(BALANCE_ROW_ID)) > 0

    /**
     * 删除类目（对齐 Web `delete_category` 五类阻止）。
     * 返回原因分类（不比较中文文案）；成功时 reason=NONE。
     */
    fun deleteCategory(categoryId: String, rules: List<BuiltinRule>): DeleteResult {
        val node = categories().firstOrNull { it.id == categoryId }
            ?: return DeleteResult(false, DeleteBlockReason.NOT_FOUND, "类目不存在")
        if (node.isSystem) {
            return DeleteResult(false, DeleteBlockReason.SYSTEM, "系统预置类目不可删除")
        }
        if (count("categories", "parent_id=?", arrayOf(categoryId)) > 0) {
            return DeleteResult(
                false, DeleteBlockReason.NON_LEAF,
                "该类目下仍有二级类目，请先删除或迁移其全部二级类目",
            )
        }
        if (count("transactions", "category_id=?", arrayOf(categoryId)) > 0) {
            return DeleteResult(false, DeleteBlockReason.TRANSACTION, "该类目已被交易引用，不可删除")
        }
        if (count("user_rules", "category_id=?", arrayOf(categoryId)) > 0) {
            return DeleteResult(false, DeleteBlockReason.USER_RULE, "该类目已被用户规则引用，不可删除")
        }
        val catalog = catalog()
        val builtinReferenced = rules.mapNotNull { rule ->
            if (rule.categoryPath.size == 2) {
                catalog.leafByName(rule.categoryPath[0], rule.categoryPath[1])?.id
            } else {
                null
            }
        }.toSet()
        if (categoryId in builtinReferenced) {
            return DeleteResult(false, DeleteBlockReason.BUILTIN_RULE, "该类目被内置规则库引用，不可删除")
        }
        val deleted = db.delete("categories", "id=?", arrayOf(categoryId))
        return if (deleted > 0) {
            DeleteResult(true, DeleteBlockReason.NONE, "删除成功")
        } else {
            DeleteResult(false, DeleteBlockReason.NOT_FOUND, "类目不存在")
        }
    }

    private fun count(table: String, selection: String, args: Array<String>): Int {
        db.query(table, arrayOf("COUNT(*)"), selection, args, null, null, null).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    private fun android.database.Cursor.toTransaction(): TransactionRecord = TransactionRecord(
        id = getString(0),
        amountCents = getLong(1),
        txType = TxType.fromWire(getString(2)) ?: TxType.EXPENSE,
        categoryId = getString(3),
        txDate = LocalDate.parse(getString(4)),
        remark = if (isNull(5)) null else getString(5),
        payMethod = PayMethod.fromWire(getString(6)) ?: PayMethod.OTHER,
        classificationSource = ClassificationSource.fromWire(getString(7)) ?: ClassificationSource.MANUAL,
        createdAtUtc = getString(8),
        updatedAtUtc = getString(9),
    )

    private fun utcNow(): String =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneOffset.UTC)
            .format(Instant.now())

    companion object {
        /** 个人余额固定单行的主键。 */
        const val BALANCE_ROW_ID = "current"
    }
}
