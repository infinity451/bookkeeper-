package com.bookkeeper.app.ui

import android.content.ClipboardManager
import android.content.Context
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.bookkeeper.app.BuildConfig
import com.bookkeeper.app.R
import com.bookkeeper.app.account.FakeAccountApi
import com.bookkeeper.app.core.account.AccountSession
import com.bookkeeper.app.core.account.NetworkDiagnostics
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import java.io.IOException
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AccountDiagnosticPanelTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        AccountSession.clear(context)
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
        AccountDependencies.apiOverride = FakeAccountApi()
        AccountDependencies.asyncRunnerOverride = { it.run() }
        NetworkDiagnostics.clear()
    }

    @After
    fun tearDown() {
        AccountDependencies.apiOverride = null
        AccountDependencies.asyncRunnerOverride = null
        AccountSession.clear(context)
        LedgerLock.setEnabled(context, false)
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        NetworkDiagnostics.clear()
    }

    @Test
    fun panelShowsAndCopiesDiagnosticReport() {
        NetworkDiagnostics.begin(
            "login",
            "POST",
            "https://bookkeeper.windts.com/api/v1/auth/login",
        )
        NetworkDiagnostics.stage("等待响应/TLS")
        NetworkDiagnostics.failure(IOException("Unable to parse TLS packet header"))

        val activity = Robolectric.buildActivity(AccountLoginActivity::class.java).setup().get()
        val rows = activity.findViewById<LinearLayout>(R.id.account_login_rows)
        AccountDiagnosticPanel(activity, rows)

        val report = activity.findViewById<TextView>(R.id.account_diagnostic_report)
        assertTrue(report.text.contains("Bookkeeper TLS 诊断"))
        assertTrue(report.text.contains("/api/v1/auth/login"))
        assertTrue(report.text.contains("Unable to parse TLS packet header"))
        assertTrue(report.text.contains(BuildConfig.BACKEND_BASE_URL))

        activity.findViewById<Button>(R.id.account_diagnostic_copy).performClick()
        val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertTrue(
            clipboard.primaryClip?.getItemAt(0)?.text.toString().contains("构建标识"),
        )
    }
}
