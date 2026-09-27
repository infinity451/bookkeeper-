package com.bookkeeper.app.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bookkeeper.app.R
import com.bookkeeper.app.core.security.BiometricGate
import com.bookkeeper.app.core.security.BiometricOutcome
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.core.security.SystemFingerprintGate

/**
 * 锁屏（Stage 6.7）：未通过生物识别验证不得进入账本。
 *
 * 路径：成功 → 标记会话解锁并进入首页；单次失败/取消 → 留在锁屏并可重试；
 * 设备无可用生物识别 → 明示并允许用户显式关闭锁（否则会把自己锁在门外）。
 */
class LockScreenActivity : AppCompatActivity() {

    private val gate: BiometricGate =
        LedgerUiDependencies.biometricGateOverride ?: SystemFingerprintGate()

    private lateinit var statusView: TextView
    private lateinit var verifyButton: Button
    private lateinit var disableButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!LedgerLock.isEnabled(this)) {
            enterLedger()
            return
        }
        setContentView(R.layout.activity_lock)
        statusView = findViewById(R.id.lock_status)
        verifyButton = findViewById(R.id.lock_verify)
        disableButton = findViewById(R.id.lock_disable)

        verifyButton.setOnClickListener { verify() }
        disableButton.setOnClickListener {
            LedgerLock.setEnabled(this, false)
            enterLedger()
        }

        if (gate.isAvailable(this)) {
            verify()
        } else {
            statusView.text = getString(R.string.lock_unavailable)
            verifyButton.isEnabled = false
            disableButton.visibility = View.VISIBLE
        }
    }

    private fun verify() {
        statusView.text = getString(R.string.lock_verifying)
        verifyButton.isEnabled = false
        gate.authenticate(this) { outcome ->
            runOnUiThread {
                verifyButton.isEnabled = true
                when (outcome) {
                    BiometricOutcome.SUCCESS -> {
                        LedgerLock.markUnlocked()
                        enterLedger()
                    }
                    BiometricOutcome.FAILED -> statusView.text = getString(R.string.lock_failed)
                    BiometricOutcome.CANCELED -> statusView.text = getString(R.string.lock_canceled)
                    BiometricOutcome.UNAVAILABLE -> {
                        statusView.text = getString(R.string.lock_unavailable)
                        disableButton.visibility = View.VISIBLE
                    }
                    BiometricOutcome.ERROR -> statusView.text = getString(R.string.lock_error)
                }
            }
        }
    }

    private fun enterLedger() {
        // 解锁后进入首页（Stage 6.8 首页 V1）。
        startActivity(Intent(this, HomeActivity::class.java))
        finish()
    }
}
