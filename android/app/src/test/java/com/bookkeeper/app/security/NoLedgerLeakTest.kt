package com.bookkeeper.app.security

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.bookkeeper.app.core.ai.GatewayConfig
import com.bookkeeper.app.core.ai.HttpGatewayClient
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.ui.ImportExportActivity
import com.bookkeeper.app.ui.LedgerUiDependencies
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.core.model.PayMethod
import org.json.JSONObject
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
import java.io.BufferedInputStream
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Stage 6.7 无账本外传审计（可执行部分）。
 *
 * 证明三件事：
 * 1. 应用边界仍是纯本地（allowBackup=false；权限清单里没有任何统计/定位/通讯录等敏感权限）；
 * 2. 三个 AI 出口请求体**只有用户输入本身**（记账文本 / 查账问句 / 预算聚合摘要），不含账本明细；
 * 3. 没有接入任何广告/统计/社交 SDK；不点击导出就不会产生任何文件。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoLedgerLeakTest {

    private lateinit var servers: MutableList<StubGatewayServer>
    private lateinit var exportTarget: File

    @Before
    fun setUp() {
        servers = mutableListOf()
        exportTarget = File(
            RuntimeEnvironment.getApplication().cacheDir, "leak-audit-export.json",
        )
        exportTarget.delete()
        LedgerUiDependencies.backupFileOverride = null
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @After
    fun tearDown() {
        servers.forEach { it.stop() }
        LedgerUiDependencies.backupFileOverride = null
        LedgerUiDependencies.asyncRunnerOverride = null
        exportTarget.delete()
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun manifestKeepsLocalOnlyBoundaries() {
        val context = RuntimeEnvironment.getApplication()
        val info = context.packageManager.getApplicationInfo(context.packageName, 0)
        assertEquals(
            "allowBackup 必须为 false（账本不参与系统云备份）",
            0,
            info.flags and ApplicationInfo.FLAG_ALLOW_BACKUP,
        )

        val permissions = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions?.toList().orEmpty()
        val sensitive = listOf(
            "LOCATION", "CONTACTS", "ACCOUNTS", "PHONE_STATE", "CALL_LOG", "SMS",
            "RECORD_AUDIO", "CAMERA", "AD_ID", "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE",
        )
        val leaked = permissions.filter { permission -> sensitive.any { permission.contains(it) } }
        assertEquals("不应申请任何统计/隐私类权限：$permissions", emptyList<String>(), leaked)
        assertTrue(
            "必须显式声明 INTERNET（否则真机上 AI 调用会因缺少权限失败）：$permissions",
            permissions.contains("android.permission.INTERNET"),
        )
        assertTrue(
            "只允许网关与生物识别权限：$permissions",
            permissions.all {
                it == "android.permission.INTERNET" ||
                    it == "android.permission.USE_FINGERPRINT" ||
                    it == "android.permission.USE_BIOMETRIC" ||
                    // AGP 为目标 33+ 自动加入（动态注册接收器不导出），非业务权限
                    it == "com.bookkeeper.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
            },
        )
    }

    @Test
    fun gatewayRequestBodiesCarryOnlyUserInput() {
        // AI 记账：只发 {text, kind}
        val suggest = StubGatewayServer(200, """{"ok":true,"direction":"expense","suggestions":[]}""")
        servers.add(suggest)
        suggest.client().suggest("午饭 30 元", TxType.EXPENSE)
        assertEquals(
            setOf("text", "kind"),
            JSONObject(suggest.lastBody!!).keys().asSequence().toSet(),
        )

        // 查账：只发 {text}
        val ask = StubGatewayServer(200, """{"ok":true,"intent":"expense_total","time_type":"this_month"}""")
        servers.add(ask)
        ask.client().askIntent("这个月花了多少钱")
        val askBody = JSONObject(ask.lastBody!!)
        assertEquals(setOf("text"), askBody.keys().asSequence().toSet())
        assertEquals("这个月花了多少钱", askBody.getString("text"))

        // 预算建议：只发 {summary_text}（服务端构造的聚合摘要）
        val advice = StubGatewayServer(200, """{"ok":true,"advice":"建议减少外卖"}""")
        servers.add(advice)
        advice.client().budgetAdvice("【当月预算摘要】2026-09 总预算：1000.00 元")
        val adviceBody = JSONObject(advice.lastBody!!)
        assertEquals(setOf("summary_text"), adviceBody.keys().asSequence().toSet())
    }

    @Test
    fun noAnalyticsOrAdSdkOnClasspath() {
        val forbidden = listOf(
            "com.google.android.gms.ads.MobileAds",
            "com.google.firebase.analytics.FirebaseAnalytics",
            "com.sensorsdata.analytics.android.sdk.SensorsDataAPI",
            "com.umeng.analytics.MobclickAgent",
            "com.facebook.appevents.AppEventsLogger",
        )
        for (className in forbidden) {
            var found = true
            try {
                Class.forName(className)
            } catch (_: ClassNotFoundException) {
                found = false
            }
            assertFalse("不应接入广告/统计 SDK：$className", found)
        }
    }

    @Test
    fun noExportFileWithoutUserAction() {
        val helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
        val dao = LedgerDao(helper)
        dao.insertTransaction(
            TxType.EXPENSE, 300, dao.catalog().leafByPath("餐饮·三餐")!!.id,
            LocalDate.of(2026, 9, 1), "早饭", PayMethod.WECHAT,
        )
        helper.close()

        LedgerUiDependencies.backupFileOverride = exportTarget
        // 0.1.1 决策 24：导出 / 恢复入口已迁到「我的 → 导入 / 导出」。
        val controller = Robolectric.buildActivity(ImportExportActivity::class.java).setup()
        assertFalse("打开页面本身不得产生导出文件", exportTarget.exists())
        controller.pause().stop().destroy()
    }

    /** 极简 HTTP stub（仅测试用，记录请求体）。 */
    private class StubGatewayServer(private val status: Int, private val body: String) {

        private val serverSocket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        private val closed = CountDownLatch(1)

        @Volatile
        var lastBody: String? = null
            private set

        init {
            Thread {
                while (!serverSocket.isClosed) {
                    val socket = try {
                        serverSocket.accept()
                    } catch (_: SocketException) {
                        break
                    }
                    try {
                        handle(socket)
                    } catch (_: Exception) {
                        // ignore
                    } finally {
                        runCatching { socket.close() }
                    }
                }
                closed.countDown()
            }.apply { isDaemon = true }.start()
        }

        fun client(): HttpGatewayClient = HttpGatewayClient(
            GatewayConfig("http://127.0.0.1:${serverSocket.localPort}", "test-token-123"),
        )

        fun stop() {
            runCatching { serverSocket.close() }
            closed.await(2, TimeUnit.SECONDS)
        }

        private fun handle(socket: Socket) {
            val input = BufferedInputStream(socket.getInputStream())
            readLine(input) ?: return
            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                val index = line.indexOf(':')
                if (index > 0) {
                    headers[line.substring(0, index).trim().lowercase()] =
                        line.substring(index + 1).trim()
                }
            }
            val length = headers["content-length"]?.toIntOrNull() ?: 0
            val bytes = ByteArray(length)
            var read = 0
            while (read < length) {
                val count = input.read(bytes, read, length - read)
                if (count < 0) break
                read += count
            }
            lastBody = String(bytes, 0, read, Charsets.UTF_8)
            val payload = body.toByteArray(Charsets.UTF_8)
            val response = buildString {
                append("HTTP/1.1 $status OK\r\n")
                append("Content-Type: application/json; charset=utf-8\r\n")
                append("Content-Length: ${payload.size}\r\n")
                append("Connection: close\r\n\r\n")
            }.toByteArray(Charsets.UTF_8)
            socket.getOutputStream().apply {
                write(response)
                write(payload)
                flush()
            }
        }

        private fun readLine(input: BufferedInputStream): String? {
            val builder = StringBuilder()
            while (true) {
                val value = input.read()
                if (value < 0) return if (builder.isEmpty()) null else builder.toString()
                val char = value.toChar()
                if (char == '\n') return builder.toString().trimEnd('\r')
                builder.append(char)
            }
        }
    }
}
