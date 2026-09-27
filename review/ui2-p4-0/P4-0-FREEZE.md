# P4-0 Freeze Record

- Freeze 时间：2026-09-23 20:23:19 +08:00
- 仓库：D:\Learn\bookkeeper
- 当前 Git HEAD：`1a272b608697fbdd225415d63d11da46c794b000`
- 分支 / tags：`master` / tags = []

## 冻结对象（P4-0 范围）

1. **月报 / 预算 4 板正式归属 P4-0**（月报 L/D + 预算 L/D；非 P3 reopen 项）。
2. **预算页 AI 建议改为 Android 真实语义**：删除虚构的「已生成建议」两行（L/D 各 2 个文本对象），新增真实按钮 tn-生成调整建议（118×32）；卡片尺寸与页面结构未改。
3. **Home 最近流水决定**：不要求首屏全显；5 条存在即可；不得压缩 Hero/卡片/行高、不得版式重排（无设计改动）。
4. **Git / 证据治理**：GOVERNANCE.md（12 项资产跟踪状态 + 当前 git status + 冻结包完整性 + 5 条入库建议，均未执行 add/commit/push）。

## 重点确认

| 确认项 | 结果 | 证据 |
|---|---|---|
| 月报/预算已正式归属 P4-0 | ✅ | README.md §1；epo:PROGRESS.md P4-0 §1 |
| 预算 AI 已从虚构「已生成」改为真实「生成调整建议」 | ✅ | evidence/log-p4-0-fix.txt（removed 4 / added 2）；evidence/budget-after/*.png；evidence/contact-sheet-budget-ai-state.png |
| Android BudgetActivity.requestAdvice() 证据对应 | ✅ | eference/BudgetActivity.kt（完整副本）+ eference/REFERENCE-NOTES.md（方法行号 + 字符串 + 布局 + 对应表） |
| Home 5 条流水决定已记录 | ✅ | README.md §3；epo:PROGRESS.md P4-0 §3 |
| P3 历史结论未改写 | ✅ | P3 冻结包逐文件 SHA-256 0 变化（见下表）；PROGRESS 中 UI 2.0 Phase 3（P3-A～F） = PASS / CLOSED 与 Reviewer 两节原文仍在位 |
| 未修改 Android / 数据库 / 冻结资产 | ✅ | git status 无 ndroid/、data/、dist/ 下改动（详见下）；P4-0 仅新增/更新 eview/ui2-p4-0/ 与 PROGRESS.md（追加） |

## 上游 Bundle 完整性（零变化校验）

| Bundle | 清单文件数 | 缺失 | SHA-256 变化 |
|---|---|---|---|
| `repo:review/p0` | 19 | 0 | 0 |
| `repo:review/p1` | 33 | 0 | 0 |
| `repo:review/p2` | 23 | 0 | 0 |
| `repo:review/ui2-p3` | 102 | 0 | 0 |

## Bundle 规模与聚合哈希

- 文件总数（含 2 个自引用文件）：**12**（reference 2 / evidence 6 / root 2）
- **聚合 SHA-256**（相对路径 Ordinal 升序）：`CD1B68EF1B359699BE51F587FB5965E4FA96D20377DE764D975BA8906B1B8590`
- 逐文件 SHA-256 / 大小见 `P4-0-MANIFEST.json`。

| 相对路径 | 类型 | 来源 | 大小(bytes) | SHA-256(前 16) |
|---|---|---|---|---|
| `GOVERNANCE.md` | doc(governance) | generated in P4-0 task (git/evidence governance) | 4260 | `8F276360D2E7987B` |
| `README.md` | doc(scope) | authored in P4-0 task | 4048 | `AF20253CE95133F7` |
| `evidence/budget-after/预算 Budget · Dark · 390×784.png` | board-png(after) | re-exported from Penpot after P4-0 fix | 39086 | `74293A5D1E7C28A1` |
| `evidence/budget-after/预算 Budget · Light · 390×784.png` | board-png(after) | re-exported from Penpot after P4-0 fix | 37682 | `07D6107243FED22E` |
| `evidence/contact-sheet-budget-ai-state.png` | contact-sheet | composed from budget-after | 64747 | `810A433F08E7BCE2` |
| `evidence/log-p4-0-btn-style.txt` | log | button/card fill comparison raw result | 650 | `DFF046A4C59140E4` |
| `evidence/log-p4-0-card-before.md` | log | pre-fix card inventory | 1016 | `AF520E56A58DA62E` |
| `evidence/log-p4-0-fix.txt` | log | Penpot fix script raw result (removed/added/style) | 2321 | `B3131E82BAA42C6C` |
| `reference/BudgetActivity.kt` | android-source | copy of repo android/app/src/main/java/com/bookkeeper/app/ui/BudgetActivity.kt | 14926 | `9D2299A86BA2DE27` |
| `reference/REFERENCE-NOTES.md` | android-evidence-map | generated in P4-0 task (requestAdvice excerpt + strings + layout mapping) | 3186 | `8468ADA2B1D6F4FE` |

## Git 状态（只读快照）

```
M BLOCKED.md
 M PROGRESS.md
 M Reviewer.md
?? "Bookkeeper App Icon \350\256\276\350\256\241\357\274\210\346\265\243\347\206\212\350\236\215\345\220\210\357\274\211.png"
?? "Bookkeeper App Icon \350\256\276\350\256\241\357\274\210\346\265\243\347\206\212\350\236\215\345\220\210\357\274\2112.png"
?? "Bookkeeper App Icon \350\256\276\350\256\241\357\274\210\346\265\243\347\206\212\350\236\215\345\220\210\357\274\2113.png"
?? "Bookkeeper App Icon \350\256\276\350\256\241\357\274\210\346\265\243\347\206\212\350\236\215\345\220\210\357\274\2114.png"
?? "ChatGPT Image 2026\345\271\2649\346\234\21017\346\227\245 19_52_05.png"
?? "ChatGPT Image 2026\345\271\2649\346\234\21017\346\227\245 20_11_56.png"
?? "ChatGPT Image 2026\345\271\2649\346\234\21018\346\227\245 16_16_40.png"
?? "ChatGPT Image 2026\345\271\2649\346\234\21018\346\227\245 21_14_20.png"
?? IOS-DEV-WITHOUT-MAC-RESEARCH.md
?? UI-2.0-TASKBOOK.md
?? UI-FIX-TASKBOOK.md
?? review/
```

> 说明：`M PROGRESS.md` 含 P4-0 记录（追加）；`M Reviewer.md` / `M BLOCKED.md` 为外部进程或既有工作区改动；`?? review/` 为证据包（未跟踪）。**本任务未执行 add / commit / push。**

## 限制与未决

1. P4-0 为**状态与文案级**批次：预算 AI 卡以「重新导出 + 目视复核」为证据，**未做像素级差分**。
2. PROGRESS.md 的 P4-0 记录属**未提交的工作区改动**（无 git 版本可比对）；两份任务书与 eview/* 仍未纳入版本控制（见 GOVERNANCE.md §5 的 5 条建议）。
3. 本 Freeze **不覆盖** eview/ui2-p3 与 eview/ui2-p3-fix-01（各自独立冻结 / 留证，且本次未修改）。
4. 未决项（不阻断 P4-0）：K3 转 Android 侧；K6/K7/K8/K9 等已登记项；G1/K10 版本控制纳入。

---

**本次 Freeze 仅冻结 P4-0 证据，不代表 P4-A 已启动或被验收。**