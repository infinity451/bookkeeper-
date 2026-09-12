package com.bookkeeper.app.security

import android.app.Activity
import android.content.Context
import android.widget.Button
import android.widget.TextView
import com.bookkeeper.app.MainActivity
import com.bookkeeper.app.R
import com.bookkeeper.app.core.security.BiometricGate
import com.bookkeeper.app.core.security.BiometricOutcome
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.ui.AiEntryActivity
import com.bookkeeper.app.ui.HomeActivity
import com.bookkeeper.app.ui.LedgerUiDependencies
import com.bookkeeper.app.ui.LockScreenActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper
import java.time.Duration

/**
 * Stage 6.7 生物识别锁：启用/验证/失败/取消路径；未通过验证不得进入账本页面；
 * 退到后台重新上锁；锁状态本地持久化。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LockGateTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
    }

    @After
    fun tearDown() {
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.biometricGateOverride = null
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private class FakeGate(
        var available: Boolean = true,
        var outcome: BiometricOutcome = BiometricOutcome.SUCCESS,
    ) : BiometricGate {
        var calls = 0
        override fun isAvailable(context: Context): Boolean = available
        override fun authenticate(activity: Activity, onResult: (BiometricOutcome) -> Unit) {
            calls += 1
            onResult(outcome)
        }
    }

    @Test
    fun lockDisabledLetsLedgerOpen() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        assertFalse("未启用锁时不应拦截", controller.get().isFinishing)
        assertNull(shadowOf(controller.get()).nextStartedActivity)
        controller.pause().stop().destroy()
    }

    @Test
    fun enabledLockBlocksLedgerPageUntilVerified() {
        LedgerLock.setEnabled(context, true)
        LedgerLock.lockNow()

        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        assertTrue("未验证的会话不得停留在账本页", activity.isFinishing)
        val started = shadowOf(activity).nextStartedActivity
        assertEquals(LockScreenActivity::class.java.name, started?.component?.className)
        controller.pause().stop().destroy()
    }

    @Test
    fun successfulVerificationUnlocksAndEntersLedger() {
        LedgerLock.setEnabled(context, true)
        LedgerLock.lockNow()
        val gate = FakeGate(outcome = BiometricOutcome.SUCCESS)
        LedgerUiDependencies.biometricGateOverride = gate

        val controller = Robolectric.buildActivity(LockScreenActivity::class.java).setup()
        val activity = controller.get()
        assertEquals(1, gate.calls)
        assertTrue("验证成功应标记会话解锁", LedgerLock.isUnlockedInSession())
        assertEquals(
            HomeActivity::class.java.name,
            shadowOf(activity).nextStartedActivity?.component?.className,
        )
        // 锁屏起的账本页仍在同一个前台会话里，可以直接打开
        val ledger = Robolectric.buildActivity(HomeActivity::class.java).setup()
        assertFalse("验证后应能进入账本", ledger.get().isFinishing)
        ledger.pause().stop().destroy()
        controller.pause().stop().destroy()
    }

    @Test
    fun failedVerificationStaysLocked() {
        LedgerLock.setEnabled(context, true)
        LedgerLock.lockNow()
        val gate = FakeGate(outcome = BiometricOutcome.FAILED)
        LedgerUiDependencies.biometricGateOverride = gate

        val controller = Robolectric.buildActivity(LockScreenActivity::class.java).setup()
        val activity = controller.get()
        assertFalse("验证失败不得解锁", LedgerLock.isUnlockedInSession())
        assertNull("验证失败不得进入账本", shadowOf(activity).nextStartedActivity)
        assertTrue(
            "应提示未通过验证",
            activity.findViewById<TextView>(R.id.lock_status).text.toString().contains("未通过验证"),
        )
        controller.pause().stop().destroy()

        val ledger = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        assertTrue("仍应被门禁拦截", ledger.get().isFinishing)
        ledger.pause().stop().destroy()
    }

    @Test
    fun canceledVerificationStaysLocked() {
        LedgerLock.setEnabled(context, true)
        LedgerLock.lockNow()
        LedgerUiDependencies.biometricGateOverride = FakeGate(outcome = BiometricOutcome.CANCELED)

        val controller = Robolectric.buildActivity(LockScreenActivity::class.java).setup()
        val activity = controller.get()
        assertFalse(LedgerLock.isUnlockedInSession())
        assertNull(shadowOf(activity).nextStartedActivity)
        assertTrue(
            "应提示已取消",
            activity.findViewById<TextView>(R.id.lock_status).text.toString().contains("已取消"),
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun unavailableBiometricsAllowsExplicitDisable() {
        LedgerLock.setEnabled(context, true)
        LedgerLock.lockNow()
        LedgerUiDependencies.biometricGateOverride = FakeGate(available = false)

        val controller = Robolectric.buildActivity(LockScreenActivity::class.java).setup()
        val activity = controller.get()
        assertFalse(activity.findViewById<Button>(R.id.lock_verify).isEnabled)
        val disable = activity.findViewById<Button>(R.id.lock_disable)
        assertEquals(Button.VISIBLE, disable.visibility)
        disable.performClick()
        assertFalse("用户显式关闭锁后不再上锁", LedgerLock.isEnabled(context))
        controller.pause().stop().destroy()
    }

    @Test
    fun lockStatePersistsLocally() {
        LedgerLock.setEnabled(context, true)
        assertTrue(LedgerLock.isEnabled(context))
        assertTrue(LedgerLock.needsUnlock(context))
        LedgerLock.setEnabled(context, false)
        assertFalse(LedgerLock.isEnabled(context))
        assertFalse(LedgerLock.needsUnlock(context))
    }

    @Test
    fun leavingAppRelocksSession() {
        LedgerLock.setEnabled(context, true)
        LedgerLock.markUnlocked()
        assertTrue(LedgerLock.isUnlockedInSession())

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertTrue("前台时保持解锁", LedgerLock.isUnlockedInSession())
        controller.pause().stop()
        // 短暂页面切换不立即上锁：延迟窗口内仍保持解锁
        assertTrue("切换窗口内不应误锁", LedgerLock.isUnlockedInSession())
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(800))
        assertFalse("退到后台应重新上锁", LedgerLock.isUnlockedInSession())
        assertTrue(LedgerLock.needsUnlock(context))
        controller.destroy()
    }
}
