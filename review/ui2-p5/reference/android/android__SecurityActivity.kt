package com.bookkeeper.app.ui

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bookkeeper.app.R
import com.bookkeeper.app.core.ai.AiMode
import com.bookkeeper.app.core.gate.GateCounters
import com.bookkeeper.app.core.security.BiometricGate
import com.bookkeeper.app.core.security.BiometricOutcome
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.core.security.SystemFingerprintGate

/**
 * 隐私与安全（0.1.1 决策 24 / 25）：隐私边界与数据发送说明 + 生物识别锁开关 + 门禁计数（只读）。
 *
 * 本页**不再承载**（单入口 / 单落点，避免两处维护）：
 * - 导出账本 / 从文件恢复 → 迁到「我的 → 导入 / 导出」；
 * - API Key 的输入与保存 / 删除 → 迁到「我的 → 设置 → AI 设置」。
 *
 * 锁与计数逻辑（Stage 6.7 / 6.8 口径）零改动；本页不产生任何网络请求。
 */
class SecurityActivity : AppCompatActivity() {

    private val gate: BiometricGate =
        LedgerUiDependencies.biometricGateOverride ?: SystemFingerprintGate()

    private lateinit var statusView: TextView
    private lateinit var lockButton: Button
    private lateinit var lockNote: TextView
    private lateinit var gateCountersView: TextView
    private lateinit var aiModeView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_security)
        findViewById<View>(R.id.page_back).setOnClickListener { finish() }

        statusView = findViewById(R.id.security_status)
        lockButton = findViewById(R.id.security_lock)
        lockNote = findViewById(R.id.security_lock_note)
        gateCountersView = findViewById(R.id.security_gate_counters)
        aiModeView = findViewById(R.id.security_ai_mode)
        lockButton.setOnClickListener { toggleLock() }
        renderLock()
        renderGateCounters()
        renderAiMode()
    }

    // ---------------- 生物识别锁 ----------------

    private fun toggleLock() {
        val enabled = LedgerLock.isEnabled(this)
        if (!enabled && !gate.isAvailable(this)) {
            statusView.text = getString(R.string.security_lock_unavailable)
            return
        }
        gate.authenticate(this) { outcome ->
            runOnUiThread {
                when (outcome) {
                    BiometricOutcome.SUCCESS -> {
                        LedgerLock.setEnabled(this, !enabled)
                        if (!enabled) LedgerLock.markUnlocked()
                        renderLock()
                        statusView.text = getString(
                            if (enabled) R.string.security_lock_disabled
                            else R.string.security_lock_enabled,
                        )
                    }
                    BiometricOutcome.FAILED ->
                        statusView.text = getString(R.string.security_lock_failed)
                    BiometricOutcome.CANCELED ->
                        statusView.text = getString(R.string.security_lock_canceled)
                    BiometricOutcome.UNAVAILABLE ->
                        statusView.text = getString(R.string.security_lock_unavailable)
                    BiometricOutcome.ERROR ->
                        statusView.text = getString(R.string.security_lock_failed)
                }
            }
        }
    }

    private fun renderLock() {
        val enabled = LedgerLock.isEnabled(this)
        lockButton.text = getString(
            if (enabled) R.string.security_lock_disable else R.string.security_lock_enable,
        )
        lockNote.text = getString(
            if (enabled) R.string.security_lock_enabled else R.string.security_lock_note,
        )
    }

    /** 门禁计数展示（只读；仅数量，不含任何账务内容）。 */
    private fun renderGateCounters() {
        val counters = GateCounters.snapshot(this)
        gateCountersView.text = getString(R.string.security_gate_counters_label) + "\n" +
            getString(
                R.string.security_gate_counters_value,
                counters.confirmShown,
                counters.confirmSaved,
                counters.confirmAbandoned,
                counters.aiError,
            )
    }

    /** AI 接入模式：只读，用于说明"数据经哪条通道发送"（不是 Key 入口）。 */
    private fun renderAiMode() {
        val userKeyMode = AiProviders.mode() == AiMode.USER_KEY
        aiModeView.text = getString(
            if (userKeyMode) R.string.security_ai_mode_user_key
            else R.string.security_ai_mode_gateway,
        )
    }
}
