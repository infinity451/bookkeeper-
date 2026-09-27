package com.bookkeeper.app.ui

import android.os.Looper
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import com.bookkeeper.app.R
import com.bookkeeper.app.ask.AskTestSupport
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/**
 * 6.6 查账 UI 冒烟：四态展示、数字来自服务层、问句原样送到意图通道。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AskUiTest {

    /**
     * 本类创建的 Activity 控制器（用于在 tearDown 里真正走完 pause → stop → destroy）。
     * 只调 `activity.finish()` 不会让 AppCompat 注销它的 delegate —— 而 AppCompat 的静态 delegate 表
     * 在 Robolectric 沙箱内**跨测试类共享**，残留的已结束窗口会在其它测试切换夜间模式时被"重建"，
     * 触发框架级 `ViewRootImpl` 销毁竞态（P3 Reviewer 复现的间歇性 teardown race）。此处只做测试生命周期收口。
     */
    private val controllers = mutableListOf<ActivityController<AskActivity>>()

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerUiDependencies.todayOverride = AskTestSupport.today()
        LedgerUiDependencies.askIntentClientOverride = null
    }

    @After
    fun tearDown() {
        // 先让 Activity 走完真实的销毁生命周期，再清依赖注入 / 数据库。
        controllers.forEach { it.pause().stop().destroy() }
        controllers.clear()
        shadowOf(Looper.getMainLooper()).idle()
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.todayOverride = null
        LedgerUiDependencies.askIntentClientOverride = null
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun seed() {
        val helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
        val dao = LedgerDao(helper)
        AskTestSupport.seedDataset(
            dao, dao.catalog(), AskTestSupport.golden().getJSONObject("_meta").getJSONArray("dataset"),
        )
        helper.close()
    }

    private fun text(activity: AskActivity, id: Int): String =
        activity.findViewById<TextView>(id).text.toString()

    private fun askWith(caseId: String): Pair<AskActivity, AskTestSupport.RecordingIntentClient> {
        val case = AskTestSupport.caseById(caseId)
        val client = AskTestSupport.RecordingIntentClient(case.getJSONObject("stub"))
        LedgerUiDependencies.askIntentClientOverride = client
        val controller = Robolectric.buildActivity(AskActivity::class.java).setup()
        controllers.add(controller)
        val activity = controller.get()
        activity.findViewById<EditText>(R.id.ask_input).setText(case.getString("text"))
        activity.findViewById<Button>(R.id.ask_submit).performClick()
        return activity to client
    }

    @Test
    fun expenseQuestionShowsServiceNumbers() {
        seed()
        val (activity, client) = askWith("Q05")
        assertTrue("状态应为查证结果", text(activity, R.id.ask_status).contains("查证结果"))
        val result = text(activity, R.id.ask_result)
        assertTrue("金额应来自服务层: $result", result.contains("¥4"))
        assertTrue("期间应来自服务层: $result", result.contains("2026-09-01 ~ 2026-09-05"))
        assertTrue("类目应来自服务层: $result", result.contains("类目：餐饮"))
        assertEquals("问句应原样送通道", "这个月餐饮花了多少", client.lastText)
        activity.finish()
    }

    @Test
    fun balanceCanBeNegativeAndComesFromService() {
        seed()
        val (activity, _) = askWith("B20_balance_with_category")
        val result = text(activity, R.id.ask_result)
        // Amount Spec §13：负值统一写成 `- ¥4`（不写 `¥-4`）。
        assertTrue("结余应为负值且来自服务层: $result", result.contains("结余 - ¥4"))
        activity.finish()
    }

    @Test
    fun countQuestionShowsCount() {
        seed()
        val (activity, _) = askWith("Q08")
        assertTrue("笔数应来自服务层", text(activity, R.id.ask_result).contains("共 4 笔"))
        activity.finish()
    }

    @Test
    fun clarifyShowsServiceQuestion() {
        seed()
        val (activity, _) = askWith("B14_two_months_clarifies")
        assertTrue("状态应为需要补充信息", text(activity, R.id.ask_status).contains("需要补充信息"))
        assertTrue(
            "应展示服务层澄清问题",
            text(activity, R.id.ask_result).contains("没能确定查询的时间范围"),
        )
        activity.finish()
    }

    @Test
    fun unsupportedShowsReason() {
        seed()
        val (activity, _) = askWith("Q10")
        assertTrue("状态应为暂不支持", text(activity, R.id.ask_status).contains("暂不支持"))
        assertTrue("应展示不支持原因", text(activity, R.id.ask_result).contains("预算"))
        activity.finish()
    }

    @Test
    fun errorShowsCodeAndMessage() {
        seed()
        val (activity, _) = askWith("B27_llm_error_unconfigured")
        assertTrue("状态应为查询失败", text(activity, R.id.ask_status).contains("查询失败"))
        val result = text(activity, R.id.ask_result)
        assertTrue("应展示错误信息: $result", result.contains("打桩错误"))
        assertTrue("应展示错误码: $result", result.contains("unconfigured"))
        activity.finish()
    }

    @Test
    fun emptyInputClarifiesWithoutCallingGateway() {
        seed()
        val client = AskTestSupport.RecordingIntentClient(
            org.json.JSONObject().put("kind", "ok").put("intent", "expense_total")
                .put("time_type", "this_month"),
        )
        LedgerUiDependencies.askIntentClientOverride = client
        val controller = Robolectric.buildActivity(AskActivity::class.java).setup()
        controllers.add(controller)
        val activity = controller.get()
        activity.findViewById<Button>(R.id.ask_submit).performClick()
        assertEquals(0, client.calls)
        assertTrue(
            "空输入应提示先描述问题",
            text(activity, R.id.ask_result).contains("请描述你想查的内容"),
        )
        activity.finish()
    }
}
