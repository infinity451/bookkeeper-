package com.bookkeeper.app.core.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * 显示层金额文本（`UI-FIX-TASKBOOK` §13 Amount Spec）。
 *
 * 全局口径（仅用于**展示**；数值仍是服务层整数分，本类不参与任何计算）：
 * - 整数金额不显示 `.00`；有分时保留两位小数；
 * - 千分位；
 * - `¥` 与数字之间无空格；
 * - 带方向的金额 = 符号 + 空格 + `¥`：`- ¥28` / `+ ¥8,000`；
 *   报表汇总与「剩余」等无方向语义的取值不重复负号（负数统一写成 `- ¥520`，不写 `¥-520`）；
 * - `0` 元统一显示为 `¥0`。
 *
 * 边界：本类只替换**界面文本**；写入 / 导出 / 发给模型的摘要文本继续沿用各自既有口径
 * （例如 `BudgetService.yuan` 的两位小数，用于对齐 Web `_yuan_text`），不受本类影响。
 */
object MoneyText {

    private val integerFormat = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
    private val decimalFormat = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US))

    /** 纯数字（千分位、整数不带小数）：`12,480` / `28.50` / `-520`。 */
    fun number(cents: Long): String = (if (cents < 0) "-" else "") + magnitude(cents)

    /** `¥12,480` / `¥28.50`；负值 `- ¥520`（不写 `¥-520`）。 */
    fun yuan(cents: Long): String = if (cents < 0) "- ¥" + magnitude(cents) else "¥" + magnitude(cents)

    /** 带方向：`+ ¥8,000` / `- ¥28`；`0` → `¥0`（不写 `+ ¥0`）。 */
    fun signed(cents: Long): String = when {
        cents > 0L -> "+ ¥" + magnitude(cents)
        cents < 0L -> "- ¥" + magnitude(cents)
        else -> "¥0"
    }

    /**
     * 输入框回填（不含 `¥`、不含千分位、整数不带 `.00`）：`12480` / `28.5`。
     *
     * 输入框保持「可再次编辑、可直接解析」的纯数字形态；Amount Spec 的千分位与 `¥`
     * 只作用于展示文本，不进入 `EditText`（否则会改变 `AmountParser` 的输入面）。
     */
    fun input(cents: Long): String = BigDecimal(cents)
        .movePointLeft(2)
        .setScale(2, RoundingMode.HALF_EVEN)
        .stripTrailingZeros()
        .toPlainString()

    private fun magnitude(cents: Long): String {
        val abs = if (cents < 0L) -cents else cents
        return if (abs % 100L == 0L) {
            integerFormat.format(abs / 100L)
        } else {
            decimalFormat.format(BigDecimal(abs).movePointLeft(2).setScale(2, RoundingMode.HALF_EVEN))
        }
    }
}
