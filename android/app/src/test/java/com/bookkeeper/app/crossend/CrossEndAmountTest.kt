package com.bookkeeper.app.crossend

import com.bookkeeper.app.core.money.AmountParser
import com.bookkeeper.app.core.money.NaturalLanguageAmountParser
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 金额跨端一致性：表单解析（amount.py）与自然语言解析（llm.py）逐条与 Web 金标相等。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrossEndAmountTest {

    @Test
    fun formAmountMatchesWeb() {
        val cases = CrossEndTestSupport.golden().getJSONArray("amount_form")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val value: Any? = when (case.getString("value_type")) {
                "str" -> case.getString("value")
                "int" -> case.getInt("value")
                "double" -> case.getDouble("value")
                "bool" -> case.getBoolean("value")
                "null" -> null
                else -> error("未知 value_type")
            }
            val expectError = case.getBoolean("error")
            val expectedCents = if (case.isNull("cents")) null else case.getLong("cents")
            val label = "${case.getString("value_type")}:${case.get("value")}"
            try {
                val actual = AmountParser.parse(value)
                if (expectError) fail("Web 期望拒绝但 Android 接受: $label -> $actual")
                assertEquals("金额不一致: $label", expectedCents, actual)
            } catch (error: IllegalArgumentException) {
                assertTrue("Web 期望接受但 Android 拒绝: $label -> ${error.message}", expectError)
            }
        }
    }

    @Test
    fun naturalLanguageAmountMatchesWeb() {
        val cases = CrossEndTestSupport.golden().getJSONArray("amount_nl")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val input = case.getString("input")
            val expected = if (case.isNull("cents")) null else case.getLong("cents")
            val actual = NaturalLanguageAmountParser.parseAmountFromText(input)
            assertEquals("自然语言金额不一致: $input", expected, actual)
        }
    }
}
