package com.bookkeeper.app.crossend

import com.bookkeeper.app.core.date.DateParser
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 日期跨端一致性（today=2026-09-07，与金标一致）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrossEndDateTest {

    @Test
    fun dateParsingMatchesWeb() {
        val cases = CrossEndTestSupport.golden().getJSONArray("date")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val input = case.getString("input")
            val expectedDate = CrossEndTestSupport.nullableString(case, "date")?.let(LocalDate::parse)
            val expectedAmbiguous = case.getBoolean("ambiguous")
            val actual = DateParser.parse(input, CrossEndTestSupport.TODAY)
            assertEquals("日期不一致: $input", expectedDate, actual.date)
            assertEquals("歧义标志不一致: $input", expectedAmbiguous, actual.ambiguous)
        }
    }
}
