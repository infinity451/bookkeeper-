package com.bookkeeper.app.crossend

import com.bookkeeper.app.core.category.CategoryCatalog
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
 * 两级类目树跨端一致性：Android 纯 seed、Android DB seed 均与 Web 预置树逐节点相等。
 * 共 16 个一级 + 75 个二级（91 个节点）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrossEndCategoryTreeTest {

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
    fun pureSeedMatchesWebGolden() {
        assertTreeMatchesGolden(CategoryCatalog.fromSeedDeterministic())
    }

    @Test
    fun databaseSeedMatchesWebGolden() {
        assertTreeMatchesGolden(LedgerDao(helper).catalog())
    }

    private fun assertTreeMatchesGolden(catalog: CategoryCatalog) {
        val expectedTops = CrossEndTestSupport.golden().getJSONArray("category_tree")
        assertEquals(16, catalog.tops.size)
        assertEquals(75, catalog.allLeaves.size)
        assertEquals(16, expectedTops.length())
        for (index in 0 until expectedTops.length()) {
            val expectedTop = expectedTops.getJSONObject(index)
            val name = expectedTop.getString("name")
            val actualTop = catalog.topByName(name)
                ?: error("Android 缺少一级类目: $name")
            assertEquals("kind 不一致: $name", expectedTop.getString("kind"), actualTop.kind.wire)
            assertEquals("is_system 不一致: $name", expectedTop.getBoolean("is_system"), actualTop.isSystem)
            assertEquals("sort_order 不一致: $name", expectedTop.getInt("sort_order"), actualTop.sortOrder)

            val expectedLeaves = expectedTop.getJSONArray("leaves")
            val actualLeaves = catalog.leavesOf(actualTop.id)
            assertEquals("叶子数量不一致: $name", expectedLeaves.length(), actualLeaves.size)
            for (leafIndex in 0 until expectedLeaves.length()) {
                val expectedLeaf = expectedLeaves.getJSONObject(leafIndex)
                val actualLeaf = actualLeaves[leafIndex]
                assertEquals("叶子名称不一致: $name", expectedLeaf.getString("name"), actualLeaf.name)
                assertEquals(
                    "叶子 kind 不一致: $name·${actualLeaf.name}",
                    expectedLeaf.getString("kind"), actualLeaf.kind.wire,
                )
                assertEquals(
                    "叶子 is_system 不一致: $name·${actualLeaf.name}",
                    expectedLeaf.getBoolean("is_system"), actualLeaf.isSystem,
                )
                assertEquals(
                    "叶子 sort_order 不一致: $name·${actualLeaf.name}",
                    expectedLeaf.getInt("sort_order"), actualLeaf.sortOrder,
                )
            }
        }
    }
}
