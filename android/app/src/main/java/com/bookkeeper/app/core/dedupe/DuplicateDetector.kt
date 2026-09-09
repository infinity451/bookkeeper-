package com.bookkeeper.app.core.dedupe

import com.bookkeeper.app.core.classify.Normalizer
import com.bookkeeper.app.core.model.ExistingTransaction
import com.bookkeeper.app.core.model.ImportRecord
import java.time.LocalDate

/**
 * 导入去重（对齐 Web `app/services/importing.py:mark_duplicates`）。
 *
 * 口径（封死）：金额(分)+日期完全一致，且备注归一化后相同或互为子串 → 判重跳过。
 * 空备注永不判重；先满足金额+日期前提再比较备注；与库比较、批内比较一致。
 * 注意：与库比较**不按收支方向过滤**（与 Web 一致）。
 */
object DuplicateDetector {

    fun duplicateRemarks(a: String?, b: String?): Boolean {
        val na = Normalizer.normalize(a)
        val nb = Normalizer.normalize(b)
        if (na.isEmpty() || nb.isEmpty()) return false
        return na == nb || na.contains(nb) || nb.contains(na)
    }

    fun markDuplicates(
        existing: List<ExistingTransaction>,
        records: List<ImportRecord>,
    ): List<Boolean> {
        val flags = mutableListOf<Boolean>()
        val seenInner = mutableListOf<Triple<LocalDate, Long, String>>()
        for (record in records) {
            var duplicate = false
            for (transaction in existing) {
                if (transaction.txDate == record.txDate &&
                    transaction.amountCents == record.amountCents &&
                    duplicateRemarks(record.remark, transaction.remark)
                ) {
                    duplicate = true
                    break
                }
            }
            if (!duplicate) {
                for ((date, amount, previousNorm) in seenInner) {
                    if (date == record.txDate && amount == record.amountCents &&
                        duplicateRemarks(record.remark, previousNorm)
                    ) {
                        duplicate = true
                        break
                    }
                }
                if (!duplicate) {
                    seenInner.add(
                        Triple(record.txDate, record.amountCents, Normalizer.normalize(record.remark))
                    )
                }
            }
            flags.add(duplicate)
        }
        return flags
    }
}
