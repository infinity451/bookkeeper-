// 账务字段语义校验（对齐 Web `app/models.py` 的 validates、`app/services/transaction.py:_ensure_leaf`
// 与 Android `core/validation/LedgerValidators.kt`）。
//
// 只做字段口径校验：不做分类计算、不负责入库流程（手动记账属 iOS-2）；枚举集合是契约固定集，不得扩展。
import Foundation

/// 金额字段的取值形态。
///
/// 冻结基准的判定是 Python `isinstance(amount, int) and amount > 0`：**只有整数型**才可能合法，
/// 小数 / 字符串 / 布尔 / null 一律非法（与 Android `isValidAmount` 一致）。
public enum AmountFieldValue: Sendable, Equatable {
    case integer(Cents)
    case nonInteger
}

/// `ensureLeaf` 失败原因（跨端只比较 ok/error，不比较中文文案）。
public enum LedgerValidationError: Error, Equatable {
    case categoryNotFound
    case notLeaf
    case kindMismatch
}

public enum LedgerValidators {

    /// 支付方式：契约固定集（现金 / 微信 / 支付宝 / 银行卡 / 其他）；`nil` 与空串非法。
    public static func isValidPayMethod(_ value: String?) -> Bool {
        value.flatMap(PayMethod.init(rawValue:)) != nil
    }

    /// 交易方向：`expense` / `income`。
    public static func isValidTxType(_ value: String?) -> Bool {
        value.flatMap(TxType.init(rawValue:)) != nil
    }

    /// 分类来源：`manual` / `builtin_rule` / `user_rule` / `unclassified`（无 `auto`）。
    public static func isValidClassificationSource(_ value: String?) -> Bool {
        value.flatMap(ClassificationSource.init(rawValue:)) != nil
    }

    /// 类目归属：`expense` / `income`（无 `balance`）。
    public static func isValidKind(_ value: String?) -> Bool {
        value.flatMap(CategoryKind.init(rawValue:)) != nil
    }

    /// 金额：整数型且 > 0。
    public static func isValidAmount(_ value: AmountFieldValue) -> Bool {
        if case .integer(let cents) = value { return cents > 0 }
        return false
    }

    /// 类目必须**存在**、是**叶子（二级）**、且 kind 与交易方向**一致**；任一不满足即抛错。
    /// 校验顺序与 Web `_ensure_leaf` / Android `ensureLeaf` 一致（存在 → 叶子 → kind）。
    public static func ensureLeaf(catalog: CategoryCatalog, categoryId: String, txType: TxType) throws -> CategoryNode {
        guard let node = catalog.node(categoryId) else {
            throw LedgerValidationError.categoryNotFound
        }
        guard node.parentId != nil else {
            throw LedgerValidationError.notLeaf
        }
        guard node.kind == txType.categoryKind else {
            throw LedgerValidationError.kindMismatch
        }
        return node
    }
}
