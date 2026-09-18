package com.bookkeeper.app.ui

import android.content.Context
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.core.balance.BalanceService
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.LocalPrefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 首页显示内容（0.1.1 决策 7 / 20）：4 个模块默认全开、开关持久化、允许全部关闭、
 * 显隐**不改动任何账本数据与计算**（以账本指纹前后一致证明）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeModulesUiTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LocalPrefs.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
    }

    @After
    fun tearDown() {
        LocalPrefs.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerLock.setEnabled(context, false)
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun launch() = Robolectric.buildActivity(HomeModulesActivity::class.java).setup()

    private fun switchOf(activity: HomeModulesActivity, id: Int) =
        activity.findViewById<SwitchCompat>(id)

    @Test
    fun fourModulesAreVisibleByDefault() {
        val controller = launch()
        val activity = controller.get()
        assertTrue(switchOf(activity, R.id.home_module_balance).isChecked)
        assertTrue(switchOf(activity, R.id.home_module_month_expense).isChecked)
        assertTrue(switchOf(activity, R.id.home_module_budget_progress).isChecked)
        assertTrue(switchOf(activity, R.id.home_module_recent).isChecked)
        controller.pause().stop().destroy()
    }

    @Test
    fun togglingPersistsAndSurvivesRebuild() {
        var controller = launch()
        switchOf(controller.get(), R.id.home_module_balance).performClick()
        assertFalse(LocalPrefs.homeModuleVisible(context, LocalPrefs.MODULE_BALANCE))
        assertTrue(
            "应提示已隐藏",
            controller.get().findViewById<TextView>(R.id.home_modules_status).text.toString().contains("已隐藏"),
        )
        controller.pause().stop().destroy()

        controller = launch()
        assertFalse(
            "重建页面后开关状态仍为已关闭",
            switchOf(controller.get(), R.id.home_module_balance).isChecked,
        )
        assertTrue(switchOf(controller.get(), R.id.home_module_recent).isChecked)
        controller.pause().stop().destroy()
    }

    @Test
    fun switchingAllOffShowsUnifiedEmptyStateHint() {
        val controller = launch()
        val activity = controller.get()
        switchOf(activity, R.id.home_module_balance).performClick()
        switchOf(activity, R.id.home_module_month_expense).performClick()
        switchOf(activity, R.id.home_module_budget_progress).performClick()
        switchOf(activity, R.id.home_module_recent).performClick()

        assertEquals(0, LocalPrefs.visibleModuleCount(context))
        val status = activity.findViewById<TextView>(R.id.home_modules_status).text.toString()
        assertTrue("全部关闭时应给出统一空态说明：$status", status.contains("全部关闭"))
        controller.pause().stop().destroy()
    }

    @Test
    fun togglingModulesDoesNotChangeLedgerData() {
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        dao.insertTransaction(
            TxType.EXPENSE, 1234, dao.catalog().leafByPath("餐饮·三餐")!!.id,
            LocalDate.of(2026, 9, 5), "午饭", PayMethod.WECHAT,
        )
        dao.insertTransaction(
            TxType.INCOME, 50000, dao.catalog().leafByPath("工资薪酬·工资")!!.id,
            LocalDate.of(2026, 9, 10), "工资", PayMethod.OTHER,
        )
        helper.close()

        val before = ledgerFingerprint()
        val controller = launch()
        val activity = controller.get()
        switchOf(activity, R.id.home_module_balance).performClick()
        switchOf(activity, R.id.home_module_month_expense).performClick()
        switchOf(activity, R.id.home_module_budget_progress).performClick()
        switchOf(activity, R.id.home_module_recent).performClick()
        switchOf(activity, R.id.home_module_recent).performClick()
        controller.pause().stop().destroy()

        assertEquals("显隐不得改动任何账本数据与计算", before, ledgerFingerprint())
    }

    /** 账本指纹：条数 + 每笔（金额/日期/支付方式）+ 当前余额。 */
    private fun ledgerFingerprint(): String {
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        val rows = dao.transactions()
        val fingerprint = rows.size.toString() + "|" +
            rows.joinToString(",") { "${it.amountCents}:${it.txDate}:${it.payMethod.wire}" } + "|" +
            BalanceService.currentCents(dao)
        helper.close()
        return fingerprint
    }
}
