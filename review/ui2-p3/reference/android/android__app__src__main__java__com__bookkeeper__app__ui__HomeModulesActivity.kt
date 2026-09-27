package com.bookkeeper.app.ui

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.data.prefs.LocalPrefs

/**
 * 首页显示内容（0.1.1 决策 7 / 20）：4 个模块的显隐开关（当前余额 / 本月支出 / 预算进度 / 近期流水）。
 *
 * 只做显隐：默认全开；开关只影响首页渲染，不改变任何账本数据、查询与计算；改动进入首页立即生效。
 * 不做拖拽排序、自定义尺寸 / 顺序、多套首页模板。
 */
class HomeModulesActivity : AppCompatActivity() {

    private lateinit var status: TextView
    private lateinit var card: LinearLayout

    /** 最近一次显隐结果（用于状态提示；全部关闭时优先显示统一空态说明）。 */
    private var lastMessage: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_home_modules)
        findViewById<View>(R.id.page_back).setOnClickListener { finish() }

        val content = findViewById<LinearLayout>(R.id.home_modules_rows)
        SettingRows.note(this, content, getString(R.string.home_modules_note))
        card = SettingRows.card(this, content, topMarginDp = 0)
        bind(
            LocalPrefs.MODULE_BALANCE, R.string.home_modules_balance,
            R.string.home_modules_balance_desc, R.id.home_module_balance,
            first = true,
        )
        bind(
            LocalPrefs.MODULE_MONTH_EXPENSE, R.string.home_modules_month_expense,
            R.string.home_modules_month_expense_desc, R.id.home_module_month_expense,
        )
        bind(
            LocalPrefs.MODULE_BUDGET_PROGRESS, R.string.home_modules_budget_progress,
            R.string.home_modules_budget_progress_desc, R.id.home_module_budget_progress,
        )
        bind(
            LocalPrefs.MODULE_RECENT, R.string.home_modules_recent,
            R.string.home_modules_recent_desc, R.id.home_module_recent,
        )

        status = TextView(this).apply {
            id = R.id.home_modules_status
            textSize = 12f
            setTextColor(ContextCompat.getColor(this@HomeModulesActivity, R.color.primary))
            setPadding(SettingRows.dp(this@HomeModulesActivity, 4), SettingRows.dp(this@HomeModulesActivity, 10), 0, 0)
        }
        content.addView(status)
        updateStatus()
    }

    private fun bind(module: String, titleRes: Int, descRes: Int, id: Int, first: Boolean = false) {
        SettingRows.switchRow(
            this, card, getString(titleRes), getString(descRes),
            id = id, checked = LocalPrefs.homeModuleVisible(this, module),
            dividerBefore = !first,
        ) { visible ->
            LocalPrefs.setHomeModuleVisible(this, module, visible)
            lastMessage = getString(
                if (visible) R.string.home_modules_status_on else R.string.home_modules_status_off,
                getString(titleRes),
            )
            updateStatus()
        }
    }

    private fun updateStatus() {
        status.text = when {
            LocalPrefs.visibleModuleCount(this) == 0 -> getString(R.string.home_modules_all_off)
            else -> lastMessage ?: ""
        }
    }
}
