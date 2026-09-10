package com.bookkeeper.app.importer

import com.bookkeeper.app.core.importing.AlipayParser
import com.bookkeeper.app.core.importing.Csv
import com.bookkeeper.app.core.importing.ImportAmountParser
import com.bookkeeper.app.core.importing.WechatParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** 导入解析单元测试：金额（符号/千分位/超两位）、CSV、编码、Excel 日期序列。 */
class ImportParserUnitTest {

    @Test
    fun amountParserMatchesWebSemantics() {
        assertEquals(4550L, ImportAmountParser.parseToAbsoluteCents("-45.50"))
        assertEquals(120050L, ImportAmountParser.parseToAbsoluteCents("1,200.5"))
        assertEquals(1990L, ImportAmountParser.parseToAbsoluteCents("19.9"))
        assertEquals(0L, ImportAmountParser.parseToAbsoluteCents("0"))
        assertThrows(IllegalArgumentException::class.java) { ImportAmountParser.parseToAbsoluteCents("12.345") }
        assertThrows(IllegalArgumentException::class.java) { ImportAmountParser.parseToAbsoluteCents("") }
        assertThrows(IllegalArgumentException::class.java) { ImportAmountParser.parseToAbsoluteCents("abc") }
    }

    @Test
    fun csvParsesQuotedFieldsAndLines() {
        assertEquals(listOf("a", "b,c", "d\"e"), Csv.parseLine("a,\"b,c\",\"d\"\"e\""))
        assertEquals(listOf("2026-01-01 10:00:00", "餐饮", "美团"), Csv.parseLine("2026-01-01 10:00:00,餐饮,美团"))
        assertEquals(listOf("a", "b", "c"), Csv.splitLines("a\r\nb\nc"))
    }

    @Test
    fun wechatExcelSerialDateConverts() {
        // 45900.880150... ≈ 2025-08-31 21:07:25（Excel 1900 日期系统）
        assertEquals("2025-08-31 21:07:25", WechatParser.normaliseDate("45900.88015046297"))
        // 非数值 / 非合理年份范围 → 原样返回
        assertEquals("2026-02-01 12:00:00", WechatParser.normaliseDate("2026-02-01 12:00:00"))
        assertEquals("123", WechatParser.normaliseDate("123"))
    }

    @Test
    fun alipayDecodeHandlesUtf8AndGbk() {
        val text = "交易时间,收/支\n2026-01-01,支出\n"
        assertEquals(text, AlipayParser.decode(text.toByteArray(Charsets.UTF_8)))
        assertEquals(text, AlipayParser.decode(text.toByteArray(charset("GBK"))))
    }
}
