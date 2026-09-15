// 个人余额（对齐 Android `core/balance/BalanceService.kt`；Web 无此功能，故无金标基线）。
//
// 业务规则（与 Android 逐条一致）：
// - 首次使用由用户手动设置；**未设置时不做任何自动联动**（不假设基数为 0，避免记错）；
// - 新增收入 → 余额 +金额；新增支出 → 余额 −金额；
// - 删除交易 → 撤销该笔影响（收入减回、支出加回）；
// - 编辑金额 → 按**差额**调整（类型沿用既有口径不可编辑；差额按 (类型, 金额) 计算）；
// - 用户可随时手动改成任意值（含 0 与负数），修改后后续交易继续按新余额自动增减；
// - 金额一律整数分；解析输入复用冻结的 `AmountParser`（不做浮点运算、不静默舍入）；
// - **批量导入（历史补录）不联动余额**（导入不经本服务；需要对齐时用"调整余额"手动纠正）。
import Foundation

public enum BalanceService {

    /// 当前余额（分）；nil = 未设置。
    public static func currentCents(dao: LedgerDao) throws -> Cents? {
        try dao.balanceCents()
    }

    public static func isConfigured(dao: LedgerDao) throws -> Bool {
        try dao.balanceCents() != nil
    }

    /// 手动设置/修正余额（允许 0 与负数）。
    public static func setManual(dao: LedgerDao, amountCents: Cents) throws {
        try dao.setBalanceCents(amountCents)
    }

    /// 按差额联动；**未设置余额时什么都不做**（返回 false），避免用猜测的基数累计。
    @discardableResult
    public static func applyDelta(dao: LedgerDao, deltaCents: Cents) throws -> Bool {
        guard let current = try dao.balanceCents() else { return false }
        try dao.setBalanceCents(current + deltaCents)
        return true
    }

    /// 一笔交易的带符号金额：收入为正、支出为负。
    public static func signedCents(txType: TxType, amountCents: Cents) -> Cents {
        txType == .income ? amountCents : -amountCents
    }

    /// 编辑交易的差额（新 − 旧），供联动使用。
    public static func deltaForEdit(
        oldType: TxType,
        oldAmountCents: Cents,
        newType: TxType,
        newAmountCents: Cents
    ) -> Cents {
        signedCents(txType: newType, amountCents: newAmountCents)
            - signedCents(txType: oldType, amountCents: oldAmountCents)
    }

    /// 解析用户输入的余额（元）为整数分；允许可选负号与前导零，允许 0。
    ///
    /// 复用冻结的 `AmountParser`（最多两位小数、拒绝非法字符），只额外允许 `0` 与负号；
    /// 非法输入 → nil（不静默四舍五入、不用浮点）。
    public static func parseInput(_ text: String) -> Cents? {
        let normalized = AmountParser.normalize(text)
        if normalized.isEmpty { return nil }

        let negative = normalized.hasPrefix("-")
        let magnitudeText = negative ? String(normalized.dropFirst()) : normalized
        if magnitudeText.isEmpty { return nil }

        let magnitude: Cents
        if magnitudeText == "0" || magnitudeText == "0.0" || magnitudeText == "0.00" {
            magnitude = 0
        } else {
            guard let parsed = try? AmountParser.parse(.text(magnitudeText)) else { return nil }
            magnitude = parsed
        }
        return negative ? -magnitude : magnitude
    }
}
