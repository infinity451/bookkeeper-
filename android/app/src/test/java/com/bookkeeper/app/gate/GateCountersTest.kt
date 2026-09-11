package com.bookkeeper.app.gate

import com.bookkeeper.app.core.gate.GateCounters
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 门禁计数只存 4 个整数、导出只有 4 个键（**不含任何账务正文/金额/商户/备注/时间序列**）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GateCountersTest {

    private val context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.getSharedPreferences(GateCounters.PREFS_NAME, 0).edit().clear().commit()
    }

    @After
    fun tearDown() {
        context.getSharedPreferences(GateCounters.PREFS_NAME, 0).edit().clear().commit()
    }

    @Test
    fun countersStartAtZeroAndIncrementIndependently() {
        assertEquals(
            GateCounters.GateCounterSnapshot(0, 0, 0, 0),
            GateCounters.snapshot(context),
        )
        GateCounters.recordConfirmShown(context)
        GateCounters.recordConfirmShown(context)
        GateCounters.recordConfirmSaved(context)
        GateCounters.recordConfirmAbandoned(context)
        GateCounters.recordAiError(context)
        assertEquals(
            GateCounters.GateCounterSnapshot(
                confirmShown = 2,
                confirmSaved = 1,
                confirmAbandoned = 1,
                aiError = 1,
            ),
            GateCounters.snapshot(context),
        )
    }

    @Test
    fun exportedJsonContainsExactlyFourIntegerKeys() {
        GateCounters.recordConfirmShown(context)
        GateCounters.recordConfirmSaved(context)
        val json = GateCounters.snapshot(context).toJson()
        assertEquals(
            setOf("confirm_shown", "confirm_saved", "confirm_abandoned", "ai_error"),
            json.keys().asSequence().toSet(),
        )
        for (key in json.keys()) {
            assertEquals("$key 必须是整数计数", Integer::class.java, json.get(key)!!::class.java)
        }
    }

    @Test
    fun storeContainsNoLedgerLikeContent() {
        GateCounters.recordConfirmShown(context)
        val stored = context.getSharedPreferences(GateCounters.PREFS_NAME, 0).all
        val allowed = setOf("confirm_shown", "confirm_saved", "confirm_abandoned", "ai_error")
        assertEquals("存储里不应出现 4 个计数器以外的任何键", emptySet<String>(), stored.keys - allowed)
        assertEquals(setOf("confirm_shown"), stored.keys)
        for (value in stored.values) {
            assertEquals("只允许整数计数", Integer::class.java, value!!::class.java)
        }
    }
}
