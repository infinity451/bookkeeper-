package com.bookkeeper.app.importer

import com.bookkeeper.app.core.model.ImportRecord
import com.bookkeeper.app.core.model.TxType
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

object ImportTestSupport {

    fun golden(name: String): JSONObject {
        val stream = ImportTestSupport::class.java.classLoader!!
            .getResourceAsStream("crossend/import/$name")
            ?: error("缺少金标 crossend/import/$name；请先运行 tests/self/stage6_import_export.py")
        return JSONObject(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    fun fixture(relativePath: String): File {
        val url = ImportTestSupport::class.java.classLoader!!.getResource(relativePath)
            ?: error("缺少 fixture $relativePath")
        val uri = url.toURI()
        if (uri.scheme == "file") return File(uri)
        val temp = File.createTempFile("fixture-", ".bin")
        url.openStream().use { input -> FileOutputStream(temp).use { output -> input.copyTo(output) } }
        return temp
    }

    fun nullableString(json: JSONObject, key: String): String? =
        if (json.isNull(key)) null else json.getString(key)

    fun record(json: JSONObject): ImportRecord = ImportRecord(
        txDate = LocalDate.parse(json.getString("tx_date")),
        amountCents = json.getLong("amount_cents"),
        txType = TxType.fromWire(json.getString("tx_type"))!!,
        remark = nullableString(json, "remark"),
        source = nullableString(json, "source"),
        counterparty = nullableString(json, "counterparty"),
        item = nullableString(json, "item"),
    )

    /** 与 Python 端一致的规范化记录串（用于真实账单本地复验的哈希比对）。 */
    fun canonical(records: List<ImportRecord>): String = records.joinToString("\n") { record ->
        listOf(
            record.txDate.toString(),
            record.txType.wire,
            record.amountCents.toString(),
            record.remark.orEmpty(),
            record.source.orEmpty(),
            record.counterparty.orEmpty(),
            record.item.orEmpty(),
        ).joinToString("|")
    }

    fun sha256(text: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        return digest.digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }
}
