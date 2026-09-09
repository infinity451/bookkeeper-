package com.bookkeeper.app.crossend

import com.bookkeeper.app.core.model.CategoryKind
import com.bookkeeper.app.core.model.DeleteBlockReason
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 类目删除保护跨端一致性：is_system / 非叶子 / 交易引用 / 用户规则引用 / 内置规则引用 /
 * 无引用可删 / 不存在，七类结果与 Web 金标一致（比较原因分类，不比较中文文案）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrossEndDeleteProtectionTest {

    private lateinit var helper: LedgerDatabaseHelper

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        helper = LedgerDatabaseHelper(context)
    }

    @After
    fun tearDown() {
        helper.close()
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun deleteProtectionMatchesWeb() {
        val cases = CrossEndTestSupport.golden().getJSONArray("delete_protection")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val id = case.getString("id")
            // 每个场景独立干净库。
            helper.close()
            RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
            helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
            val dao = LedgerDao(helper)
            val catalog = dao.catalog()
            val rules = CrossEndTestSupport.rules()

            val targetId: String = when (id) {
                "is_system" -> catalog.leafByPath("其他收入·其他")!!.id
                "non_leaf" -> catalog.topByName("餐饮")!!.id
                "referenced_by_transaction" -> catalog.leafByPath("餐饮·三餐")!!.id.also {
                    dao.insertTransaction(
                        txType = com.bookkeeper.app.core.model.TxType.EXPENSE,
                        amountCents = 100,
                        categoryId = it,
                        txDate = java.time.LocalDate.of(2026, 1, 1),
                        remark = "x",
                    )
                }
                "referenced_by_user_rule" -> catalog.leafByPath("餐饮·三餐")!!.id.also {
                    dao.upsertUserRule("某商户", it)
                }
                "referenced_by_builtin_rule" -> catalog.leafByPath("餐饮·外卖")!!.id
                "unreferenced_leaf" -> {
                    val topId = catalog.topByName("餐饮")!!.id
                    dao.insertCategory("临时子类", topId, 99, CategoryKind.EXPENSE, false)
                }
                "not_found" -> "不存在"
                else -> error("未知删除场景: $id")
            }

            val actual = dao.deleteCategory(targetId, rules)
            val expected = case.getJSONObject("expected")
            assertEquals("删除保护 ok 不一致: $id", expected.getBoolean("ok"), actual.ok)
            assertEquals(
                "删除保护原因不一致: $id",
                expected.getString("reason"),
                actual.reason.wire,
            )
            if (id == "unreferenced_leaf") {
                assertEquals(DeleteBlockReason.NONE, actual.reason)
            }
        }
    }
}
