package com.bookkeeper.app.core.importing

import com.bookkeeper.app.core.model.ImportRecord
import com.bookkeeper.app.core.model.TxType
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 微信「微信支付账单流水文件」导出解析（对齐 Web `app/services/importing.py:parse_wechat_xlsx`）。
 *
 * 结构：首部导出信息区 → 含「交易时间」「收/支」的表头 → 明细。
 * 过滤：支出 ∈ {支付成功,对方已收钱,已转账}；收入 ∈ {已存入零钱}；其余（退款/提现/中性）剔除。
 * 金额超两位小数 → 整表失败（与 Web 一致）；时间异常行 → 跳过。
 * 日期列若为 Excel 日期序列（真实导出如此），转换为 "yyyy-MM-dd HH:mm:ss" 后再取前 10 位。
 */
object WechatParser {

    val KEEP: Map<String, Set<String>> = mapOf(
        "支出" to setOf("支付成功", "对方已收钱", "已转账"),
        "收入" to setOf("已存入零钱"),
    )
    private val REQUIRED = listOf("交易时间", "交易对方", "商品", "收/支", "金额(元)", "当前状态")
    private const val EXCEL_MIN_SERIAL = 36_526.0    // 2000-01-01
    private const val EXCEL_MAX_SERIAL = 73_415.0    // 2100-12-31

    fun parse(file: File): List<ImportRecord> {
        val rows = try {
            XlsxReader.readRows(file)
        } catch (error: IllegalArgumentException) {
            throw error
        } catch (error: Exception) {
            throw IllegalArgumentException(
                "无法读取微信账单文件（可能损坏、加密或不是有效的 xlsx）：${error.javaClass.simpleName}"
            )
        }
        val headerIndex = rows.indexOfFirst { row ->
            row.any { it.contains("交易时间") } && row.any { it.contains("收/支") }
        }
        if (headerIndex < 0) throw IllegalArgumentException("未找到微信账单表头（须含'交易时间'与'收/支'）")
        val header = rows[headerIndex].map { it.trim() }
        val missing = REQUIRED.filter { it !in header }
        if (missing.isNotEmpty()) throw IllegalArgumentException("微信表头缺少字段: $missing")
        val index = REQUIRED.associateWith { header.indexOf(it) }
        val maxColumn = index.values.max()

        val records = mutableListOf<ImportRecord>()
        for (row in rows.drop(headerIndex + 1)) {
            if (row.size <= maxColumn || row[index.getValue("交易时间")].trim().isEmpty()) continue
            val inout = row[index.getValue("收/支")].trim()
            val status = row[index.getValue("当前状态")].trim()
            val allowed = KEEP[inout] ?: continue
            if (status !in allowed) continue
            val dateText = normaliseDate(row[index.getValue("交易时间")].trim()).take(10)
            val txDate = runCatching { LocalDate.parse(dateText) }.getOrNull() ?: continue
            val counterparty = row[index.getValue("交易对方")].trim()
            val item = row[index.getValue("商品")].trim()
            val amount = ImportAmountParser.parseToAbsoluteCents(row[index.getValue("金额(元)")])
            records.add(
                ImportRecord(
                    txDate = txDate,
                    amountCents = amount,
                    txType = if (inout == "支出") TxType.EXPENSE else TxType.INCOME,
                    remark = "$counterparty $item".trim(),
                    source = "wechat",
                    counterparty = counterparty,
                    item = item,
                )
            )
        }
        return records
    }

    /** 数值型日期列 = Excel 序列号（1899-12-30 起）；非数值/超出合理年份范围则原样返回。 */
    internal fun normaliseDate(text: String): String {
        val serial = text.toDoubleOrNull() ?: return text
        if (serial < EXCEL_MIN_SERIAL || serial > EXCEL_MAX_SERIAL) return text
        val base = LocalDateTime.of(1899, 12, 30, 0, 0)
        val nanos = Math.round(serial * 86_400_000_000_000.0)
        return base.plusNanos(nanos).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
    }
}
