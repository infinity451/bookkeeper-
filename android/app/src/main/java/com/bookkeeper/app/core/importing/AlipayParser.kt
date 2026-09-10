package com.bookkeeper.app.core.importing

import com.bookkeeper.app.core.model.ImportRecord
import com.bookkeeper.app.core.model.TxType
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.time.LocalDate

/**
 * 支付宝「交易明细」导出解析（对齐 Web `app/services/importing.py:_parse_alipay_text`）。
 *
 * 编码自适应（utf-8-sig → gbk）；跳导出信息块；表头定位；噪音过滤：
 * 收/支 ∈ {支出,收入} 且 交易状态=「交易成功」且 交易分类≠「账户存取」；
 * 金额超两位小数/时间异常 → 按 Web 口径（金额异常整表失败、时间异常跳过）。
 */
object AlipayParser {

    private val REQUIRED = listOf("交易时间", "交易对方", "商品说明", "收/支", "金额", "交易状态")

    fun parse(file: File): List<ImportRecord> = parseText(decode(file.readBytes()))

    fun parseText(text: String): List<ImportRecord> {
        val lines = Csv.splitLines(text)
        val rows = lines.map { Csv.parseLine(it) }
        val headerIndex = rows.indexOfFirst { row ->
            row.size >= 6 && row[0].trim() == "交易时间" && row.any { it.trim() == "收/支" }
        }
        if (headerIndex < 0) throw IllegalArgumentException("未找到支付宝账单表头（须含'交易时间'与'收/支'列）")
        val header = rows[headerIndex].map { it.trim() }
        val missing = REQUIRED.filter { it !in header }
        if (missing.isNotEmpty()) throw IllegalArgumentException("支付宝表头缺少字段: $missing")
        val index = REQUIRED.associateWith { header.indexOf(it) }
        val categoryIndex = header.indexOf("交易分类").takeIf { it >= 0 }
        val maxColumn = index.values.max()

        val records = mutableListOf<ImportRecord>()
        for (row in rows.drop(headerIndex + 1)) {
            if (row.size <= maxColumn || row[index.getValue("交易时间")].trim().isEmpty()) continue
            if (categoryIndex != null && row.size > categoryIndex && row[categoryIndex].trim() == "账户存取") {
                continue // 内部资金存取（小荷包等），不当普通收支入账
            }
            val inout = row[index.getValue("收/支")].trim()
            val status = row[index.getValue("交易状态")].trim()
            if (inout !in setOf("支出", "收入") || status != "交易成功") continue
            val dateText = row[index.getValue("交易时间")].trim().take(10)
            val txDate = runCatching { LocalDate.parse(dateText) }.getOrNull() ?: continue
            val counterparty = row[index.getValue("交易对方")].trim()
            val item = row[index.getValue("商品说明")].trim()
            val amount = ImportAmountParser.parseToAbsoluteCents(row[index.getValue("金额")])
            records.add(
                ImportRecord(
                    txDate = txDate,
                    amountCents = amount,
                    txType = if (inout == "支出") TxType.EXPENSE else TxType.INCOME,
                    remark = "$counterparty $item".trim(),
                    source = "alipay",
                    counterparty = counterparty,
                    item = item,
                )
            )
        }
        return records
    }

    /** 字节 → 文本：utf-8-sig（BOM）严格解码优先，其次 gbk；都失败则 gbk 宽松（与 Web 一致）。 */
    fun decode(raw: ByteArray): String {
        for (charsetName in listOf("UTF-8", "GBK")) {
            val decoded = strictDecode(raw, Charset.forName(charsetName))
            if (decoded != null) return decoded.removePrefix("\uFEFF")
        }
        return String(raw, Charset.forName("GBK"))
    }

    private fun strictDecode(raw: ByteArray, charset: Charset): String? {
        return try {
            val decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(raw)).toString()
        } catch (_: Exception) {
            null
        }
    }
}
