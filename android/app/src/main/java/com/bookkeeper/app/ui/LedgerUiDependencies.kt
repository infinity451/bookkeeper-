package com.bookkeeper.app.ui

import com.bookkeeper.app.core.budget.AdviceClient
import com.bookkeeper.app.core.ask.IntentClient
import java.io.File
import java.time.LocalDate

/**
 * 6.3 UI 测试注入点（生产默认 null，走真实后台线程与真实文件选择器）。
 * - `asyncRunnerOverride`：测试改为同步执行，保证确定性；
 * - `importFileOverride` / `importPlatformOverride`：测试绕过系统文件选择器。
 */
object LedgerUiDependencies {

    @Volatile
    var asyncRunnerOverride: ((Runnable) -> Unit)? = null

    @Volatile
    var importFileOverride: File? = null

    @Volatile
    var importPlatformOverride: String? = null

    /** 测试注入固定 today（月报默认月/部分月口径需要确定性）。 */
    @Volatile
    var todayOverride: LocalDate? = null

    /** 测试注入预算建议通道（生产为 null，走 App → Gateway → DeepSeek）。 */
    @Volatile
    var budgetAdviceClientOverride: AdviceClient? = null

    /** 测试注入查账意图通道（生产为 null，走 App → Gateway → DeepSeek）。 */
    @Volatile
    var askIntentClientOverride: IntentClient? = null
}
