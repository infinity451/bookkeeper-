package com.bookkeeper.app.core.transaction

import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.CategoryNode
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.validation.LedgerValidators
import com.bookkeeper.app.data.db.LedgerDao
import java.time.LocalDate

/**
 * 确定性入账服务（Stage 6.2 最小集：AI 确认后入账）。
 *
 * 口径对齐 Web `create_transaction` + `fallback_leaf`：
 * 金额必须 > 0 整数分；类目必须是叶子且 kind 与方向一致；未选类目 → 落方向兜底叶子。
 * 分类来源由调用方显式给出（builtin_rule / user_rule / manual / unclassified），不猜测。
 * 6.3 的手动记账/编辑/列表在此外继续扩展。
 */
object TransactionService {

    fun fallbackLeaf(catalog: CategoryCatalog, txType: TxType): CategoryNode =
        if (txType == TxType.EXPENSE) {
            catalog.leafByName("其他", "其他") ?: error("缺少支出兜底类目")
        } else {
            catalog.leafByName("其他收入", "其他") ?: error("缺少收入兜底类目")
        }

    fun createTransaction(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        amountCents: Long,
        txType: TxType,
        txDate: LocalDate,
        remark: String?,
        categoryId: String?,
        source: ClassificationSource,
    ): String {
        if (amountCents <= 0) throw IllegalArgumentException("金额必须为大于 0 的整数（分）")
        val effectiveCategoryId = categoryId ?: fallbackLeaf(catalog, txType).id
        val leaf = LedgerValidators.ensureLeaf(catalog, effectiveCategoryId, txType)
        return dao.insertTransaction(
            txType = txType,
            amountCents = amountCents,
            categoryId = leaf.id,
            txDate = txDate,
            remark = remark,
            payMethod = PayMethod.OTHER,
            classificationSource = source,
        )
    }
}
