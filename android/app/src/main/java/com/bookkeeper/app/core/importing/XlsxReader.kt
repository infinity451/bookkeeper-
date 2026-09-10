package com.bookkeeper.app.core.importing

import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.SAXParserFactory

/**
 * 最小 XLSX 读取器（手机端零依赖）：读第一个工作表为「行 → 单元格字符串」。
 *
 * 支持共享字符串（t="s"）、内联字符串（t="inlineStr"）、公式字符串（t="str"）、布尔、数值；
 * 数值保留原始文本（与 Python `str(float)` 的最短表示一致，如 9.6 / 30），日期列由调用方按需转换。
 * 空 `<row>`（如信息区跳号）不会出现在结果中——与 Web 解析逐行扫描的语义等价（空行会被跳过）。
 */
object XlsxReader {

    fun readRows(file: File): List<List<String>> {
        ZipFile(file).use { zip ->
            val sharedStrings = readSharedStrings(zip)
            val sheetEntry = pickSheetEntry(zip) ?: throw IllegalArgumentException("xlsx 缺少工作表")
            return readSheet(zip, sheetEntry, sharedStrings)
        }
    }

    private fun pickSheetEntry(zip: ZipFile): String? {
        zip.getEntry("xl/worksheets/sheet1.xml")?.let { return it.name }
        return zip.entries().asSequence()
            .map { it.name }
            .filter { it.matches(Regex("xl/worksheets/sheet\\d+\\.xml")) }
            .sorted()
            .firstOrNull()
    }

    private fun readSharedStrings(zip: ZipFile): List<String> {
        val entry = zip.getEntry("xl/sharedStrings.xml") ?: return emptyList()
        val result = mutableListOf<String>()
        val handler = object : DefaultHandler() {
            private var inItem = false
            private var inText = false
            private val buffer = StringBuilder()

            override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                when (element(localName, qName)) {
                    "si" -> { inItem = true; buffer.setLength(0) }
                    "t" -> if (inItem) inText = true
                }
            }

            override fun characters(ch: CharArray, start: Int, length: Int) {
                if (inText) buffer.append(ch, start, length)
            }

            override fun endElement(uri: String?, localName: String?, qName: String?) {
                when (element(localName, qName)) {
                    "t" -> inText = false
                    "si" -> { inItem = false; result.add(buffer.toString()) }
                }
            }
        }
        zip.getInputStream(entry).use { parse(it, handler) }
        return result
    }

    private fun readSheet(zip: ZipFile, entryName: String, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val handler = object : DefaultHandler() {
            private var row: MutableList<String>? = null
            private var column = 0
            private var cellType: String? = null
            private var valueBuffer: StringBuilder? = null
            private var inlineBuffer: StringBuilder? = null
            private var inValue = false
            private var inInlineText = false

            override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                when (element(localName, qName)) {
                    "row" -> row = mutableListOf()
                    "c" -> {
                        column = columnIndex(attributes?.getValue("r"))
                        cellType = attributes?.getValue("t")
                        valueBuffer = null
                        inlineBuffer = null
                        inValue = false
                        inInlineText = false
                    }
                    "v" -> { inValue = true; valueBuffer = StringBuilder() }
                    "t" -> if (cellType == "inlineStr") { inInlineText = true; inlineBuffer = StringBuilder() }
                }
            }

            override fun characters(ch: CharArray, start: Int, length: Int) {
                if (inValue) valueBuffer?.append(ch, start, length)
                if (inInlineText) inlineBuffer?.append(ch, start, length)
            }

            override fun endElement(uri: String?, localName: String?, qName: String?) {
                when (element(localName, qName)) {
                    "v" -> inValue = false
                    "t" -> inInlineText = false
                    "c" -> {
                        val raw = when (cellType) {
                            "s" -> valueBuffer?.toString()?.trim()?.toIntOrNull()
                                ?.let { sharedStrings.getOrNull(it) } ?: ""
                            "inlineStr" -> inlineBuffer?.toString() ?: ""
                            "str" -> valueBuffer?.toString() ?: ""
                            "b" -> if (valueBuffer?.toString() == "1") "True" else "False"
                            else -> valueBuffer?.toString() ?: ""
                        }
                        row?.let { current ->
                            while (current.size <= column) current.add("")
                            current[column] = raw
                        }
                    }
                    "row" -> { row?.let { rows.add(it) }; row = null }
                }
            }
        }
        zip.getInputStream(zip.getEntry(entryName)).use { parse(it, handler) }
        return rows
    }

    private fun parse(stream: java.io.InputStream, handler: DefaultHandler) {
        stream.use {
            val factory = SAXParserFactory.newInstance()
            factory.isNamespaceAware = true
            factory.newSAXParser().parse(it, handler)
        }
    }

    private fun element(localName: String?, qName: String?): String =
        (localName?.takeIf { it.isNotEmpty() } ?: qName ?: "").substringAfter(':')

    private fun columnIndex(reference: String?): Int {
        if (reference.isNullOrEmpty()) return 0
        var index = 0
        for (ch in reference) {
            if (ch !in 'A'..'Z' && ch !in 'a'..'z') break
            index = index * 26 + (ch.uppercaseChar() - 'A' + 1)
        }
        return (index - 1).coerceAtLeast(0)
    }
}
