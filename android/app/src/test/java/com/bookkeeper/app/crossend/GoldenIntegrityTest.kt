package com.bookkeeper.app.crossend

import com.bookkeeper.app.core.classify.BuiltinRuleRepository
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 金标完整性：确认金标确实由冻结的 Web 实现生成，且规则资产与冻结规则库同源。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GoldenIntegrityTest {

    @Test
    fun goldenMetaMatchesFrozenWebSource() {
        val meta = CrossEndTestSupport.golden().getJSONObject("_meta")
        val hashes = meta.getJSONObject("web_source_sha256")
        for ((path, expected) in CrossEndTestSupport.FROZEN_WEB_SOURCE_SHA256) {
            assertEquals(
                "金标必须由冻结 Web 源文件生成（哈希不符说明 $path 被改动）",
                expected,
                hashes.getString(path),
            )
        }
        assertEquals(116, meta.getInt("builtin_rules_count"))
    }

    @Test
    fun runtimeRulesAssetMatchesFrozenSource() {
        val assets = RuntimeEnvironment.getApplication().assets
        assertEquals(
            CrossEndTestSupport.FROZEN_CLASSIFY_SHA256,
            BuiltinRuleRepository.sourceSha256(assets),
        )
        assertEquals(116, BuiltinRuleRepository.load(assets).size)
    }
}
