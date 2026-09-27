package com.bookkeeper.app.core.model

import java.time.LocalDate

/** 类目归属（一级决定、二级继承；Stage 1-5 冻结枚举）。 */
enum class CategoryKind(val wire: String) {
    EXPENSE("expense"),
    INCOME("income"),
    ;

    companion object {
        fun fromWire(value: String?): CategoryKind? = entries.firstOrNull { it.wire == value }
    }
}

/** 交易方向（契约固定枚举）。 */
enum class TxType(val wire: String) {
    EXPENSE("expense"),
    INCOME("income"),
    ;

    companion object {
        fun fromWire(value: String?): TxType? = entries.firstOrNull { it.wire == value }
    }
}

/** 支付方式（契约固定集，不得扩展）。 */
enum class PayMethod(val wire: String) {
    CASH("现金"),
    WECHAT("微信"),
    ALIPAY("支付宝"),
    BANK_CARD("银行卡"),
    OTHER("其他"),
    ;

    companion object {
        fun fromWire(value: String?): PayMethod? = entries.firstOrNull { it.wire == value }
    }
}

/** 分类来源（契约固定枚举）。 */
enum class ClassificationSource(val wire: String) {
    MANUAL("manual"),
    BUILTIN_RULE("builtin_rule"),
    USER_RULE("user_rule"),
    UNCLASSIFIED("unclassified"),
    ;

    companion object {
        fun fromWire(value: String?): ClassificationSource? = entries.firstOrNull { it.wire == value }
    }
}

/** 类目节点（两级树；交易/用户规则只引用叶子）。 */
data class CategoryNode(
    val id: String,
    val name: String,
    val parentId: String?,
    val sortOrder: Int,
    val kind: CategoryKind,
    val isSystem: Boolean,
) {
    val isLeaf: Boolean get() = parentId != null
}

/** 一笔账（与 Web `Transaction` 字段语义一致；金额单位分）。 */
data class TransactionRecord(
    val id: String,
    val amountCents: Long,
    val txType: TxType,
    val categoryId: String,
    val txDate: LocalDate,
    val remark: String?,
    val payMethod: PayMethod,
    val classificationSource: ClassificationSource,
    val createdAtUtc: String,
    val updatedAtUtc: String,
)

/** 用户纠错规则（merchant_token 唯一、重复纠正覆盖更新）。 */
data class UserRuleRecord(
    val id: String,
    val merchantToken: String,
    val categoryId: String,
    val createdAtUtc: String,
    val updatedAtUtc: String,
)

/** 导入/去重输入的规范化记录（与 Web `importing` 的 record 语义一致）。 */
data class ImportRecord(
    val txDate: LocalDate,
    val amountCents: Long,
    val txType: TxType,
    val remark: String?,
    val source: String? = null,
    val counterparty: String? = null,
    val item: String? = null,
)

/** 去重比较所需的已有交易视图。 */
data class ExistingTransaction(
    val txDate: LocalDate,
    val amountCents: Long,
    val txType: TxType,
    val remark: String?,
)

/** 分类结果（category_id 为本地 id；跨端比较用类目路径，见跨端测试）。 */
data class ClassificationResult(
    val categoryId: String?,
    val hitRule: String?,
    val source: ClassificationSource,
    val isUnclassified: Boolean,
)

/** 日期解析结果：date=null 且 ambiguous=false 表示"无日期词（默认今天）"。 */
data class DateParseResult(
    val date: LocalDate?,
    val ambiguous: Boolean,
)

/** 删除类目失败原因分类（用于跨端一致性比较，不比较中文文案）。 */
enum class DeleteBlockReason(val wire: String) {
    NONE("none"),
    SYSTEM("system"),
    NON_LEAF("non_leaf"),
    TRANSACTION("transaction"),
    USER_RULE("user_rule"),
    BUILTIN_RULE("builtin_rule"),
    NOT_FOUND("not_found"),
    OTHER("other"),
}

data class DeleteResult(
    val ok: Boolean,
    val reason: DeleteBlockReason,
    val message: String,
)

/** 流水分页结果（每页 20 条固定；日期倒序）。 */
data class TransactionPage(
    val items: List<TransactionRecord>,
    val total: Int,
    val page: Int,
    val pages: Int,
)
