package com.bookkeeper.app.core.importing

/**
 * 极简 CSV 支持（对齐 Web `csv.reader` + `str.splitlines()` 的常见行为）。
 *
 * 说明：Web 先 `text.splitlines()` 再 `csv.reader`，因此字段内换行不会被合并（本项目与之一致）；
 * 支持逗号分隔、双引号包裹、`""` 转义、字段中间引号按字面处理（与 Python csv 默认方言一致）。
 */
object Csv {

    /** 按 Python `str.splitlines()` 的常见换行切分（\r\n / \n / \r / \u2028 / \u2029 / \u0085）。 */
    fun splitLines(text: String): List<String> {
        val lines = mutableListOf<String>()
        val buffer = StringBuilder()
        var index = 0
        while (index < text.length) {
            val ch = text[index]
            when {
                ch == '\r' -> {
                    lines.add(buffer.toString()); buffer.setLength(0)
                    if (index + 1 < text.length && text[index + 1] == '\n') index++
                }
                ch == '\n' || ch == '\u2028' || ch == '\u2029' || ch == '\u0085' -> {
                    lines.add(buffer.toString()); buffer.setLength(0)
                }
                else -> buffer.append(ch)
            }
            index++
        }
        if (buffer.isNotEmpty()) lines.add(buffer.toString())
        return lines
    }

    /** 解析单行 CSV 记录。 */
    fun parseLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val buffer = StringBuilder()
        var index = 0
        var inQuotes = false
        var fieldStarted = false
        while (index < line.length) {
            val ch = line[index]
            if (inQuotes) {
                if (ch == '"') {
                    if (index + 1 < line.length && line[index + 1] == '"') {
                        buffer.append('"'); index++
                    } else {
                        inQuotes = false
                    }
                } else {
                    buffer.append(ch)
                }
            } else {
                when {
                    ch == '"' && !fieldStarted -> { inQuotes = true; fieldStarted = true }
                    ch == ',' -> { fields.add(buffer.toString()); buffer.setLength(0); fieldStarted = false }
                    else -> { buffer.append(ch); fieldStarted = true }
                }
            }
            index++
        }
        fields.add(buffer.toString())
        return fields
    }
}
