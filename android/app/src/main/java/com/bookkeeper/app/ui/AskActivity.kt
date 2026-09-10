package com.bookkeeper.app.ui

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bookkeeper.app.R
import com.bookkeeper.app.core.ai.GatewayConfig
import com.bookkeeper.app.core.ai.HttpGatewayClient
import com.bookkeeper.app.core.ask.AskIntent
import com.bookkeeper.app.core.ask.AskResult
import com.bookkeeper.app.core.ask.AskService
import com.bookkeeper.app.core.ask.GatewayIntentClient
import com.bookkeeper.app.core.ask.IntentClient
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import java.math.BigDecimal
import java.time.LocalDate
import java.util.concurrent.Executors

/**
 * Stage 6.6 自然语言查账页。
 *
 * 链路：问句 → Gateway（LLM 只给 intent/time_type 枚举）→ [AskService] 本地确定性解析
 * （N / 日期 / 范围 / 类目）+ 本地数据库聚合 → 四态展示（ok / clarify / unsupported / error）。
 * **UI 零计算**：金额与笔数直接来自服务层，页面只做分→元文本格式化与文案。
 */
class AskActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit =
        LedgerUiDependencies.asyncRunnerOverride ?: { executor.execute(it) }
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao

    private val intentClient: IntentClient =
        LedgerUiDependencies.askIntentClientOverride ?: GatewayIntentClient(
            HttpGatewayClient(
                GatewayConfig(
                    AiEntryDependencies.DEFAULT_BASE_URL,
                    AiEntryDependencies.DEFAULT_GATEWAY_TOKEN,
                )
            )
        )

    private lateinit var input: EditText
    private lateinit var submitButton: Button
    private lateinit var statusView: TextView
    private lateinit var resultView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Stage 6.7 门禁：启用生物识别锁且未验证时，不进账本页面。
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_ask)
        helper = LedgerDatabaseHelper(applicationContext)
        dao = LedgerDao(helper)

        input = findViewById(R.id.ask_input)
        submitButton = findViewById(R.id.ask_submit)
        statusView = findViewById(R.id.ask_status)
        resultView = findViewById(R.id.ask_result)

        submitButton.setOnClickListener { ask() }
        statusView.text = getString(R.string.ask_status_idle)
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
        // 门禁拦截时 onCreate 提前返回，helper 可能未初始化。
        if (this::helper.isInitialized) helper.close()
    }

    private fun ask() {
        val text = input.text.toString()
        submitButton.isEnabled = false
        statusView.text = getString(R.string.ask_status_loading)
        resultView.text = ""
        val today = LedgerUiDependencies.todayOverride ?: LocalDate.now()
        runAsync {
            val outcome = runCatching {
                AskService.ask(dao, dao.catalog(), text, today, intentClient)
            }
            runOnUiThread {
                submitButton.isEnabled = true
                outcome.fold(
                    onSuccess = { render(it) },
                    onFailure = {
                        statusView.text = getString(R.string.ask_status_error)
                        resultView.text =
                            getString(R.string.ask_error_format, it.message ?: "", "local")
                    },
                )
            }
        }
    }

    private fun render(result: AskResult) {
        statusView.text = when (result.status) {
            "ok" -> getString(R.string.ask_status_ok)
            "clarify" -> getString(R.string.ask_status_clarify)
            "unsupported" -> getString(R.string.ask_status_unsupported)
            else -> getString(R.string.ask_status_error)
        }
        resultView.text = when (result.status) {
            "ok" -> buildString {
                appendLine(
                    when (result.intent) {
                        AskIntent.EXPENSE_TOTAL ->
                            getString(R.string.ask_result_expense, yuan(result.amountCents ?: 0L))
                        AskIntent.INCOME_TOTAL ->
                            getString(R.string.ask_result_income, yuan(result.amountCents ?: 0L))
                        AskIntent.BALANCE ->
                            getString(R.string.ask_result_balance, yuan(result.amountCents ?: 0L))
                        else -> getString(R.string.ask_result_count, result.count ?: 0)
                    }
                )
                appendLine(
                    getString(
                        R.string.ask_result_period,
                        result.periodFrom.orEmpty(),
                        result.periodTo.orEmpty(),
                    )
                )
                append(
                    result.categoryName?.let { getString(R.string.ask_result_category, it) }
                        ?: getString(R.string.ask_result_all_categories)
                )
            }
            "clarify" -> result.question.orEmpty()
            "unsupported" -> result.reason.orEmpty()
            else -> getString(
                R.string.ask_error_format,
                result.error.orEmpty(),
                result.errorCode.orEmpty(),
            )
        }
    }

    /** 分 → 元文本（显示用；不做任何账务聚合/换算）。 */
    private fun yuan(cents: Long): String =
        "¥" + BigDecimal(cents).movePointLeft(2).stripTrailingZeros().toPlainString()
}
