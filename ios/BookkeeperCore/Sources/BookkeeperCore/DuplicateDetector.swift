// 导入去重（对齐 Web `app/services/importing.py:mark_duplicates` / `_dup_remarks`
// 与 Android `core/dedupe/DuplicateDetector.kt`）。
//
// 口径（封死）：
// - 金额(分) + 日期完全一致，**且**备注归一化后相同或互为子串 → 判重（应跳过）；
// - 空备注永不判重（`""` 是任意串的子串，会造成误判：宁可不判重也不错判）；
// - 与库比较、批内比较都必须**先满足金额+日期**再比备注；
// - 与库比较**不按收支方向过滤**（与 Web 一致）。
// 本文件是纯函数口径；库侧比较由 `LedgerDao.existingTransactions()` 提供输入。
import Foundation

public enum DuplicateDetector {

    /// 备注判重：归一化后相同或互为子串；任一为空即 false。
    public static func duplicateRemarks(_ a: String?, _ b: String?) -> Bool {
        let na = Normalizer.normalize(a)
        let nb = Normalizer.normalize(b)
        if na.isEmpty || nb.isEmpty { return false }
        return na == nb || na.contains(nb) || nb.contains(na)
    }

    /// 标记重复（返回与 `records` 等长的布尔列表，True = 重复，应跳过）。
    /// 顺序与基准一致：先与库中已有交易比较，未命中再与本次记录中**前面的**行比较。
    public static func markDuplicates(existing: [ExistingTransaction], records: [ImportRecord]) -> [Bool] {
        var flags: [Bool] = []
        // (日期, 金额, 归一化备注)：只有未被判重的记录才进入"批内已见"集合（与基准一致）。
        var seenInner: [(date: LocalDate, amountCents: Cents, remarkNormalized: String)] = []

        for record in records {
            var duplicate = existing.contains { transaction in
                transaction.txDate == record.txDate
                    && transaction.amountCents == record.amountCents
                    && duplicateRemarks(record.remark, transaction.remark)
            }

            if !duplicate {
                duplicate = seenInner.contains { previous in
                    previous.date == record.txDate
                        && previous.amountCents == record.amountCents
                        && duplicateRemarks(record.remark, previous.remarkNormalized)
                }
                if !duplicate {
                    seenInner.append((record.txDate, record.amountCents, Normalizer.normalize(record.remark)))
                }
            }

            flags.append(duplicate)
        }
        return flags
    }
}
