// 方向启发（本地确定性）：对齐 Web `app/services/llm.py:detect_direction`
// 与 Android `core/ai/DirectionDetector.kt`。命中明确收入语义词 → income，否则 expense（仅启发，最终由用户确认）。
import Foundation

public enum AiDirectionDetector {

    /// 收入语义词（与 Web `_INCOME_HINT` / Android `INCOME_HINTS` 逐字一致）。
    public static let incomeHints: [String] = [
        "收到", "收款", "工资", "奖金", "报销到账", "退款到账", "红包到账", "转入到账",
    ]

    public static func detect(_ text: String?) -> TxType {
        let norm = Normalizer.normalize(text)
        return incomeHints.contains { norm.contains($0) } ? .income : .expense
    }
}
