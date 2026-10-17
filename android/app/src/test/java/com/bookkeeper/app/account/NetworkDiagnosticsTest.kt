package com.bookkeeper.app.account

import com.bookkeeper.app.core.account.NetworkDiagnostics
import java.io.IOException
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkDiagnosticsTest {

    @After
    fun tearDown() {
        NetworkDiagnostics.clear()
    }

    @Test
    fun reportIncludesBuildRequestStageAndExceptionChain() {
        NetworkDiagnostics.begin(
            operation = "login",
            method = "POST",
            url = "https://bookkeeper.windts.com/api/v1/auth/login",
        )
        NetworkDiagnostics.stage("等待响应/TLS")
        NetworkDiagnostics.httpStatus(0)
        val error = IOException(
            "Unable to parse TLS packet header",
            IllegalStateException("certificate chain unavailable"),
        )
        NetworkDiagnostics.failure(error)

        val report = NetworkDiagnostics.formatReport(
            buildId = "BK-TLSDIAG-20261017-A",
            versionName = "0.1.2-tlsdiag.1",
            versionCode = 4,
            apiUrl = "https://bookkeeper.windts.com",
        )

        assertTrue(report.contains("BK-TLSDIAG-20261017-A"))
        assertTrue(report.contains("0.1.2-tlsdiag.1"))
        assertTrue(report.contains("https://bookkeeper.windts.com"))
        assertTrue(report.contains("login"))
        assertTrue(report.contains("POST"))
        assertTrue(report.contains("/api/v1/auth/login"))
        assertTrue(report.contains("等待响应/TLS"))
        assertTrue(report.contains("Unable to parse TLS packet header"))
        assertTrue(report.contains("java.io.IOException"))
        assertTrue(report.contains("certificate chain unavailable"))
        assertTrue(report.contains("stack:"))
        assertTrue(report.contains("at "))
    }

    @Test
    fun reportRedactsCredentialsAndStripsUrlQuery() {
        NetworkDiagnostics.begin(
            operation = "login",
            method = "POST",
            url = "https://bookkeeper.windts.com/api/v1/auth/login?email=user@example.com&token=abc",
        )
        NetworkDiagnostics.failure(
            IOException(
                "password=secret Bearer token-value user@example.com access_token=abc",
            ),
        )

        val report = NetworkDiagnostics.formatReport(
            buildId = "BK-TLSDIAG-20261017-A",
            versionName = "0.1.2-tlsdiag.1",
            versionCode = 4,
            apiUrl = "https://bookkeeper.windts.com",
        )

        assertFalse(report.contains("secret"))
        assertFalse(report.contains("token-value"))
        assertFalse(report.contains("user@example.com"))
        assertFalse(report.contains("?email="))
        assertTrue(report.contains("<redacted>") || report.contains("<email>"))
    }

    @Test
    fun clearRemovesLastSnapshot() {
        NetworkDiagnostics.begin("login", "POST", "https://bookkeeper.windts.com/api/v1/auth/login")
        NetworkDiagnostics.clear()

        assertNull(NetworkDiagnostics.snapshot())
        assertTrue(
            NetworkDiagnostics.formatReport(
                "BK-TLSDIAG-20261017-A",
                "0.1.2-tlsdiag.1",
                4,
                "https://bookkeeper.windts.com",
            ).contains("尚无请求记录"),
        )
    }
}
