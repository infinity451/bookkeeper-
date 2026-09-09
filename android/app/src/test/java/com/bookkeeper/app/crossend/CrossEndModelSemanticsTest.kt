package com.bookkeeper.app.crossend

import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.validation.LedgerValidators
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 字段语义跨端一致性：枚举、金额、叶子/kind 校验逐项与 Web 金标一致。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrossEndModelSemanticsTest {

    @Test
    fun modelSemanticsMatchWeb() {
        val cases = CrossEndTestSupport.golden().getJSONArray("model_semantics")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val check = case.getString("check")
            val expected = case.getString("expected")
            val actual = when (check) {
                "pay_method" -> ok(LedgerValidators.isValidPayMethod(case.getString("value")))
                "tx_type" -> ok(LedgerValidators.isValidTxType(case.getString("value")))
                "classification_source" ->
                    ok(LedgerValidators.isValidClassificationSource(case.getString("value")))
                "kind" -> ok(LedgerValidators.isValidKind(case.getString("value")))
                "amount" -> ok(LedgerValidators.isValidAmount(case.get("value")))
                "ensure_leaf" -> ensureLeaf(
                    case.getString("category_path"),
                    TxType.fromWire(case.getString("tx_type"))!!,
                )
                else -> error("未知 check: $check")
            }
            assertEquals("字段语义不一致: $check ${case.opt("value")} ${case.opt("category_path")}", expected, actual)
        }
    }

    private fun ensureLeaf(path: String, txType: TxType): String {
        val catalog = CrossEndTestSupport.catalog()
        val node = if ("·" in path) catalog.leafByPath(path) else catalog.topByName(path)
        return if (node == null) {
            "error"
        } else {
            runCatching { LedgerValidators.ensureLeaf(catalog, node.id, txType) }
                .fold({ "ok" }, { "error" })
        }
    }

    private fun ok(value: Boolean): String = if (value) "ok" else "error"
}
