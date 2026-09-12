package com.bookkeeper.app.ui

import android.content.Context
import android.graphics.drawable.AdaptiveIconDrawable
import android.widget.ImageView
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 品牌图标接入（Launcher Icon + 首页品牌位）：只验证"接上了、且没被改色/变形"，
 * 不验证具体像素（像素证据见 evidence/stage6-6.8/brand-icon/）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BrandIconTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
    }

    @After
    fun tearDown() {
        LedgerUiDependencies.asyncRunnerOverride = null
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun manifestDeclaresLauncherAndRoundIcon() {
        val info = context.applicationInfo
        assertTrue("manifest 必须声明 android:icon", info.icon != 0)
        // roundIconRes 在编译期 android.jar 中不是公开字段，这里用反射读取（拿不到则退化为校验资源存在）
        val roundRes = runCatching {
            android.content.pm.ApplicationInfo::class.java.getField("roundIconRes").getInt(info)
        }.getOrNull()
        if (roundRes != null) {
            assertTrue("manifest 必须声明 android:roundIcon", roundRes != 0)
        } else {
            assertNotNull(
                "圆形图标资源必须存在（manifest 的 roundIcon 指向它）",
                ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round),
            )
        }
    }

    @Test
    fun launcherIconIsAdaptiveWithWhiteBackgroundAndLogoForeground() {
        val icon = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
        assertTrue(
            "API 26+ 应解析为 Adaptive Icon，实际=${icon?.javaClass?.name}",
            icon is AdaptiveIconDrawable,
        )
        // 背景层 = Logo 原有白底（未改成品牌色）
        assertTrue(
            "背景层必须是白色（Logo 原有负形底色）",
            ContextCompat.getColor(context, R.color.ic_launcher_background) == 0xFFFFFFFF.toInt(),
        )
        val foreground = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_foreground)
        assertNotNull("前景层（Logo 墨迹）必须存在", foreground)
        assertTrue("前景层必须有实际尺寸", foreground!!.intrinsicWidth > 0 && foreground.intrinsicHeight > 0)

        val round = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round)
        assertTrue("圆形图标同样应为 Adaptive Icon", round is AdaptiveIconDrawable)
    }

    @Test
    fun homeBrandSlotUsesBrandMarkWithoutTint() {
        val controller = Robolectric.buildActivity(HomeActivity::class.java).setup()
        val activity = controller.get()

        val brand = activity.findViewById<ImageView>(R.id.home_brand_mark)
        assertNotNull("首页品牌位必须存在（Home V1 布局不变）", brand)
        assertNotNull("首页品牌位必须挂上品牌 Logo", brand.drawable)
        assertTrue("品牌图必须有实际尺寸", brand.drawable.intrinsicWidth > 0)
        assertNull(
            "品牌 Logo 不得被 tint 改色",
            (brand as AppCompatImageView).imageTintList,
        )
        controller.pause().stop().destroy()
    }
}
