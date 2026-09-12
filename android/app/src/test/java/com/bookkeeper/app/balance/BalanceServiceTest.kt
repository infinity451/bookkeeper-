package com.bookkeeper.app.balance

import android.content.Context
import com.bookkeeper.app.core.balance.BalanceService
import com.bookkeeper.app.core.backup.BackupService
import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.classify.BuiltinRule
import com.bookkeeper.app.core.classify.BuiltinRuleRepository
import com.bookkeeper.app.core.importing.ImportService
import com.bookkeeper.app.core.model.ImportRecord
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.transaction.TransactionService
import com.bookkeeper.app.core.transaction.UpdateOutcome
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 个人余额（用户反馈 #2）规则：手动维护 + 增删改联动 + 重启保持 + 导出/恢复 + 旧导出兼容。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BalanceServiceTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao
    private lateinit var catalog: CategoryCatalog
    private lateinit var rules: List<BuiltinRule>

    private val date = LocalDate.of(2026, 9, 12)

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        reset()
        rules = BuiltinRuleRepository.load(context.assets)
    }

    @After
    fun tearDown() {
        helper.close()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun reset() {
        if (this::helper.isInitialized) helper.close()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        helper = LedgerDatabaseHelper(context)
        dao = LedgerDao(helper)
        catalog = dao.catalog()
    }

    private fun leafFor(type: TxType): String =
        if (type == TxType.INCOME) {
            catalog.leafByName("工资薪酬", "工资")!!.id
        } else {
            catalog.leafByName("餐饮", "外卖")!!.id
        }

    private fun createTx(amount: Long, type: TxType, remark: String? = null): String =
        TransactionService.createTransaction(
            dao = dao,
            catalog = catalog,
            rules = rules,
            userRules = emptyList(),
            amountCents = amount,
            txType = type,
            txDate = date,
            remark = remark,
            classificationMethod = "manual",
            categoryId = leafFor(type),
            fallbackCategoryId = leafFor(type),
        )

    private fun editAmount(id: String, amount: Long): UpdateOutcome =
        TransactionService.updateTransaction(
            dao = dao,
            catalog = catalog,
            rules = rules,
            userRules = emptyList(),
            id = id,
            amountCents = amount,
            txDate = date,
            remark = null,
            classificationMethod = "manual",
            categoryId = dao.transaction(id)!!.categoryId,
        )

    // ---------------- 1) 首次状态 ----------------

    @Test
    fun firstUseHasNoBalanceAndNoAutoLink() {
        assertNull("首次没有余额时必须是'未设置'状态", BalanceService.currentCents(dao))
        assertFalse(BalanceService.isConfigured(dao))
        // 未设置时不做联动（不用猜测基数累计）：记账后仍为未设置
        createTx(1500, TxType.EXPENSE)
        assertNull(BalanceService.currentCents(dao))
    }

    @Test
    fun manualSetIsStoredAndVisible() {
        BalanceService.setManual(dao, 100000)
        assertEquals(100000L, BalanceService.currentCents(dao))
        assertTrue(BalanceService.isConfigured(dao))
    }

    // ---------------- 2)3) 新增支出/收入 ----------------

    @Test
    fun expenseDecreasesAndIncomeIncreasesBalance() {
        BalanceService.setManual(dao, 100000)
        createTx(1500, TxType.EXPENSE)
        assertEquals(98500L, BalanceService.currentCents(dao))
        createTx(5000, TxType.INCOME)
        assertEquals(103500L, BalanceService.currentCents(dao))
    }

    // ---------------- 4) 删除撤销影响 ----------------

    @Test
    fun deletingTransactionsReversesTheirEffect() {
        BalanceService.setManual(dao, 100000)
        val expenseId = createTx(1500, TxType.EXPENSE)
        val incomeId = createTx(5000, TxType.INCOME)
        assertEquals(103500L, BalanceService.currentCents(dao))

        assertTrue(TransactionService.deleteTransaction(dao, expenseId))
        assertEquals("删除支出应加回", 105000L, BalanceService.currentCents(dao))
        assertTrue(TransactionService.deleteTransaction(dao, incomeId))
        assertEquals("删除收入应减回", 100000L, BalanceService.currentCents(dao))
        assertFalse("删除不存在的交易不应改动余额", TransactionService.deleteTransaction(dao, "不存在"))
        assertEquals(100000L, BalanceService.currentCents(dao))
    }

    // ---------------- 5)6) 编辑金额/类型 ----------------

    @Test
    fun editingAmountAppliesOnlyTheDelta() {
        BalanceService.setManual(dao, 100000)
        val id = createTx(1500, TxType.EXPENSE)
        assertEquals(98500L, BalanceService.currentCents(dao))

        editAmount(id, 2000)
        assertEquals("多花 500 分 → 再减 500", 98000L, BalanceService.currentCents(dao))
        editAmount(id, 500)
        assertEquals("少花 1500 分 → 加回 1500", 99500L, BalanceService.currentCents(dao))
    }

    @Test
    fun typeChangeDeltaIsComputedCorrectlyAndEditKeepsType() {
        // 计算层已支持"类型变化"的差额（支出 1500 → 收入 1500 = +3000 分）
        assertEquals(
            3000L,
            BalanceService.deltaForEdit(TxType.EXPENSE, 1500, TxType.INCOME, 1500),
        )
        assertEquals(
            -10000L,
            BalanceService.deltaForEdit(TxType.INCOME, 5000, TxType.EXPENSE, 5000),
        )
        // 但既有编辑口径**不允许改收支类型**（冻结规则）：编辑后类型保持不变
        BalanceService.setManual(dao, 100000)
        val id = createTx(1500, TxType.EXPENSE)
        editAmount(id, 2000)
        assertEquals(TxType.EXPENSE, dao.transaction(id)!!.txType)
    }

    // ---------------- 7)8) 手动修正 + 修正后继续 ----------------

    @Test
    fun manualCorrectionThenContinuesFromNewValue() {
        BalanceService.setManual(dao, 50000)
        createTx(1000, TxType.EXPENSE)
        assertEquals(49000L, BalanceService.currentCents(dao))

        BalanceService.setManual(dao, 0)          // 用户按现实资金修正为 0
        assertEquals(0L, BalanceService.currentCents(dao))
        createTx(2500, TxType.INCOME)              // 修正后继续按新余额增减
        assertEquals(2500L, BalanceService.currentCents(dao))
        createTx(500, TxType.EXPENSE)
        assertEquals(2000L, BalanceService.currentCents(dao))
    }

    @Test
    fun zeroAndNegativeBalancesAreSupported() {
        BalanceService.setManual(dao, 0)
        assertEquals(0L, BalanceService.currentCents(dao))
        BalanceService.setManual(dao, -12345)
        assertEquals(-12345L, BalanceService.currentCents(dao))
        createTx(1000, TxType.EXPENSE)
        assertEquals(-13345L, BalanceService.currentCents(dao))
    }

    @Test
    fun parseInputUsesFrozenAmountRulesAndAllowsSignAndZero() {
        assertEquals(1234L, BalanceService.parseInput("12.34"))
        assertEquals(1234L, BalanceService.parseInput(" 12.34 "))
        assertEquals(-5000L, BalanceService.parseInput("-50"))
        assertEquals(0L, BalanceService.parseInput("0"))
        assertEquals(0L, BalanceService.parseInput("0.00"))
        assertEquals(100000L, BalanceService.parseInput("１０００"))  // 全角数字按既有口径归一
        assertNull("三位小数必须拒绝（不静默四舍五入）", BalanceService.parseInput("1.234"))
        assertNull(BalanceService.parseInput("abc"))
        assertNull(BalanceService.parseInput(""))
        assertNull(BalanceService.parseInput("-"))
    }

    // ---------------- 9) 重启保持 ----------------

    @Test
    fun balanceSurvivesAppRestart() {
        BalanceService.setManual(dao, 123456)
        createTx(2000, TxType.EXPENSE)
        val expected = 121456L
        helper.close()
        helper = LedgerDatabaseHelper(context)
        dao = LedgerDao(helper)
        assertEquals("重启（重开数据库）后余额必须保持", expected, BalanceService.currentCents(dao))
    }

    // ---------------- 10)11) 导出/恢复与旧数据兼容 ----------------

    @Test
    fun exportCarriesBalanceAndRestoreRestoresIt() {
        BalanceService.setManual(dao, 77777)
        createTx(1000, TxType.EXPENSE)
        val expected = 76777L
        val json = BackupService.exportJson(dao, catalog, "2026-09-12 10:00:00")
        assertEquals(
            expected,
            JSONObject(json).getJSONObject("account_balance").getLong("amount_cents"),
        )

        reset()   // 换机/新库
        val result = BackupService.restore(dao, catalog, BackupService.parse(json))
        assertEquals(1, result.addedTransactions)
        assertEquals("恢复后余额应与导出时一致", expected, BalanceService.currentCents(dao))
        assertEquals("交易数据也应完整恢复", 1, dao.countTransactions())
    }

    @Test
    fun oldExportWithoutBalanceFieldIsCompatibleAndDoesNotClearBalance() {
        BalanceService.setManual(dao, 5000)
        val json = JSONObject(BackupService.exportJson(dao, catalog, "2026-09-12 10:00:00"))
        json.remove("account_balance")   // 模拟旧版本导出文件（没有余额字段）
        val document = BackupService.parse(json.toString())
        assertNull("旧导出文件解析为'不含余额'，不得报错", document.balanceCents)

        val result = BackupService.restore(dao, catalog, document)
        assertEquals(0, result.addedTransactions)
        assertEquals("旧导出恢复不得清空现有余额", 5000L, BalanceService.currentCents(dao))
    }

    @Test
    fun invalidBalanceFieldInBackupIsRejectedWithoutWrites() {
        BalanceService.setManual(dao, 5000)
        val json = JSONObject(BackupService.exportJson(dao, catalog, "2026-09-12 10:00:00"))
        json.put("account_balance", JSONObject().put("amount_cents", "abc"))
        val error = runCatching { BackupService.parse(json.toString()) }.exceptionOrNull()
        assertTrue("非法余额字段应报错：$error", error is IllegalArgumentException)
        assertEquals("报错不得改动余额", 5000L, BalanceService.currentCents(dao))
    }

    // ---------------- 导入不联动（口径说明） ----------------

    @Test
    fun importDoesNotTouchBalance() {
        BalanceService.setManual(dao, 100000)
        val records = listOf(
            ImportRecord(date, 300, TxType.EXPENSE, "早餐"),
            ImportRecord(date, 20000, TxType.INCOME, "奖金"),
        )
        val result = ImportService.importRecords(
            dao, catalog, rules, emptyList(), records, dao.existingTransactions(),
        )
        assertEquals(2, result.imported)
        assertEquals(2, dao.countTransactions())
        assertEquals(
            "批量导入属于历史补录，不联动余额（需要时用『调整余额』纠正）",
            100000L,
            BalanceService.currentCents(dao),
        )
    }
}
