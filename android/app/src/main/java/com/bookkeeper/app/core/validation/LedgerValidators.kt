package com.bookkeeper.app.core.validation

import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.CategoryNode
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType

/**
 * 账务字段语义校验（对齐 Web 模型 `validates`、`_ensure_leaf` 与 create_transaction 的金额检查）。
 *
 * 不负责：分类计算、入库流程（6.3 手动记账）；本阶段只保证字段口径一致。
 */
object LedgerValidators {

    fun isValidPayMethod(value: String?): Boolean = PayMethod.fromWire(value) != null

    fun isValidTxType(value: String?): Boolean = TxType.fromWire(value) != null

    fun isValidClassificationSource(value: String?): Boolean =
        ClassificationSource.fromWire(value) != null

    fun isValidKind(value: String?): Boolean =
        com.bookkeeper.app.core.model.CategoryKind.fromWire(value) != null

    /** Web create_transaction：`isinstance(amount, int) and amount > 0`。 */
    fun isValidAmount(value: Any?): Boolean = when (value) {
        is Int -> value > 0
        is Long -> value > 0
        else -> false
    }

    /** 对齐 Web `_ensure_leaf`：类目存在、为叶子、kind 与交易方向一致。 */
    fun ensureLeaf(catalog: CategoryCatalog, categoryId: String, txType: TxType): CategoryNode {
        val node = catalog.node(categoryId) ?: throw IllegalArgumentException("类目不存在")
        if (node.parentId == null) throw IllegalArgumentException("必须选择叶子类目（二级类目）")
        if (node.kind.wire != txType.wire) throw IllegalArgumentException("类目类型与交易类型不一致")
        return node
    }
}
