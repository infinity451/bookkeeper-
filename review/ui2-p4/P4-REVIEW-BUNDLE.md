# Bookkeeper · UI 2.0 P4 Review Bundle

> **审查对象**：UI 2.0 **P4 · Home + Budget + Month Report 页面精修**（整批一次完成，10 板）
> **冻结时间**：2026-09-24（详见 `P4-FREEZE.md`） ｜ **仓库 HEAD**：`1a272b608697fbdd225415d63d11da46c794b000`
> **文件清单与哈希**：`P4-MANIFEST.json`
> **本次 Freeze 仅冻结 P4 Review 证据，不代表 P4 已通过 Reviewer 或 Owner Acceptance。**

## 1. 审查范围

| 项 | 内容 |
|---|---|
| Penpot 修改板 | **10 板**：`首页 Home · 默认 / 部分关闭 / 全部关闭 × Light/Dark`（6）、`预算 Budget · Light/Dark`（2）、`月报 Month Report · Light/Dark`（2） |
| 未修改板 | 其余 22 板（AI 记账 6 / 我的 2 / 流水 Ledger 2 / 记账 4 / 账单导入 8） |
| 画板基准 | 390×784；Light 为编辑源；Dark 由同一构建器 + Dark Token 映射生成 |
| 执行依据 | Owner「P4 页面精修正式开工」（2026-09-24 指令）+ P4-0 裁决（F1 / F2 / F4，见 `reference/PREREQUISITE-P4-0.md`） |
| 本轮性质 | **只做 UI 2.0 页面精修**；未 Freeze 之外的任何工程改动 |

## 2. 本批做了什么（摘要）

1. **Home**：Hero 删除重复的「本月支出 / 预算剩余」（350×152 → 96）；本月支出改为**分类环图**（`¥3,520` + 5 类：`¥1,197 / ¥528 / ¥492 / ¥316 / ¥987`）；本月预算卡补**已设置专项预算**（餐饮 `¥420 / ¥800` 53%、游戏 `¥60 / ¥60` 100%）+ `预算 ¥8,000` + chevron；最近流水 5 条语义不变。
2. **Budget**：顶部总预算三列统计 + 进度条；「专项预算」只列已设置类别（含**环形进度 + 横向进度条**）；**删除 `+ 添加预算` 与「生活用品 未设置」**；新增 Android 真实的**总预算 / 分类预算保存控件**；AI 建议卡按 Android 真实初始态（**通栏 48 高次级按钮 + 空文本位 + 隐私说明**，`primary_container` 卡片底）。
3. **Month Report**：**移除预算管理语义**（进度条 / 预算使用 44% / 支出-预算对），保留消费分析（支出摘要 + 环比 + 分类环图 + 12 月趋势）；不恢复「收入 / 总览」。
4. `04 · Notes`（Penpot）：追加「UI 2.0 · P4」章节 + 「修正记录 · P4 Budget 保真度」（Notes 板 6299 → 7701，覆盖新内容）。
5. `repo:PROGRESS.md`：追加 P4 批次记录（纯追加，2255 → 2319 行；**本次 Freeze 未再修改任何 PROGRESS / Reviewer 内容**）。

> 逐板前后对比见 `evidence/P4-PAGE-CHANGES.md`；Android 依据（含 file:line）见 `reference/REFERENCE-NOTES.md`。

## 3. 文件索引

```
review/ui2-p4/
├── P4-REVIEW-BUNDLE.md            ← 本文件（Reviewer 入口）
├── P4-FREEZE.md                   ← 冻结记录（聚合 SHA-256 / 上游零变化 / 限制）
├── P4-MANIFEST.json               ← 逐文件 SHA-256 + 聚合哈希
├── evidence/
│   ├── boards/                    ← 10 板最终导出 PNG（390×784）
│   ├── contact-sheets/            ← Light/Dark 对照图 4 张
│   ├── P4-PAGE-CHANGES.md         ← 页面修改记录（前 → 后）
│   ├── UI2-P4-KNOWN-ISSUES.md     ← 本轮新发现 + 沿用遗留（K2/K3/K6/K7/K8/K9/K10/K11）
│   ├── PENPOT-LIVE-VERIFY-2026-09-24.md / .json   ← 现场只读校验（结构/几何/文本/样式）
│   ├── PENPOT-BOARD-TEXT-FINGERPRINTS.json        ← 32 板冻结时点文本指纹
│   ├── board-fingerprint-compare.txt              ← 与 P3 基线逐板比对结果
│   ├── P4-REVIEW-FIX-01.md        ← P4 Review Fix 01（前向设计登记 / 2→0 首屏记录 / 聚合哈希说明更正）
│   ├── PENPOT-NOTES-P4FIX-TEXT.txt ← Review Fix 01 的 `04 · Notes` 追加段只读导出全文（留证）
│   └── logs/                      ← 各批次执行日志 + 导出日志（含 v1 被取代记录）
└── reference/
    ├── android/                   ← 23 个 Android 依据文件副本（只读拷贝，未修改）
    ├── scripts/                   ← 本轮实际执行的 Penpot 脚本（15 个，可复现）
    ├── REFERENCE-NOTES.md         ← Android ⇄ Penpot 对应（含 file:line）
    └── PREREQUISITE-P4-0.md       ← P4-0 Freeze / Review 前置依据摘录
```

## 4. 重点校验结果（Freeze 时实测）

| 校验项 | 结果 | 证据 |
|---|---|---|
| 10 板全部存在且 390×784 | **10/10 ✅**（Home 156/102/55、Budget 111、Month Report 100 对象；均 `clipContent=true`） | `PENPOT-LIVE-VERIFY-2026-09-24.json` |
| Light / Dark 对应 | Home ×3 = 差异 **0**；Budget = **0**；Month Report = **2 处中文字形自动宽度 ±1px**（无文本 / 坐标差异） | 同上 §2 |
| Canonical Snapshot | `¥12,480` / `¥3,520` / `¥8,000` / `¥4,480` / `44%` 一致；分类合计 `1,197+528+492+316+987 = 3,520` ✅ | 同上 §4 |
| Amount Spec | 整数不带 `.00`、千分位、`¥` 后无空格、汇总不重复负号；`¥1,197` / `¥528` / `¥492` / `¥316` / `¥987` / `- ¥28` 等实测一致 | `evidence/P4-PAGE-CHANGES.md` §4 |
| 职责符合 Owner 决策 | Home = 状态 + 支出分布 + 重要预算；Budget = 预算管理（专项预算 + 真实保存控件 + AI 初始态）；Month Report = 消费分析（**无预算语义、无收入/总览**） | `evidence/P4-PAGE-CHANGES.md` §1-3 |
| 其它 22 板未受影响 | 32 板文本指纹比对：**20 板与 P3 基线一致**；变化 12 板 = 10 板 P4 修改 + 2 板 `流水 Ledger`（来自 **P3 修复批次 01** 的类目改名，非本次） | `evidence/board-fingerprint-compare.txt` |
| P0/P1/P2/P3/P4-0 冻结证据零变化 | p0 19 / p1 33 / p2 23 / ui2-p3 102 / ui2-p4-0 10 —— **全部 0 缺失、0 SHA-256 变化 ✅** | `P4-FREEZE.md` §3 |
| 引用路径有效 | Bundle 内所有文档引用路径均已逐条核对存在（脚本、证据、上游 Bundle） | `P4-MANIFEST.json` 清单 |
| SHA-256 一致 | **逐文件 SHA-256** 见 `P4-MANIFEST.json`（权威完整性判据）；**聚合哈希**按 `files` 数组顺序生成（规则与复现命令见 `evidence/P4-REVIEW-FIX-01.md` §3；值与 Ordinal 参考值见 `P4-MANIFEST.json` / `P4-FREEZE.md` §2） | — |

### 4.1 P4 Review Fix 01（2026-09-24 · 记录级修正，不改设计证据）

| # | 修正项 | 落位 |
|---|---|---|
| 1 | **Home 本月支出分类环图 = P4 新增的前向设计**：Android Home **尚未实现**该环图；数据来源与分类统计逻辑已有 Android 依据（`ReportService.categoryList` / `ReportActivity.PIE_SLICES = 5`）；**不删除环图、不修改现有设计**；明确区分「设计已确定 ≠ Android 已实现」 | `04 · Notes`（Penpot 追加） + `evidence/P4-REVIEW-FIX-01.md` §1 |
| 2 | **Home 首屏流水 2 → 0**：P4 前可见 2 条、P4 后可见 0 条（5 条仍存在、行高 54 未压缩）；Owner「5 条存在即可、不压缩版式」决策继续有效；属 P4 版式结果，**不做额外布局修复** | `04 · Notes`（Penpot 追加） + `evidence/P4-REVIEW-FIX-01.md` §2 |
| 3 | **聚合哈希说明更正**：原「Ordinal 升序」表述不准确 → 更正为「以 `P4-MANIFEST.json` 的 `files` 数组顺序为准」，并给出复现命令、Ordinal 参考值与前值标注 | `evidence/P4-REVIEW-FIX-01.md` §3 + `P4-FREEZE.md` §2 + `P4-MANIFEST.json` |

> 该修正**未改任何设计证据**：修正后重采样 32 板文本指纹，与冻结时逐板一致（**32/32 same / 0 changed**）。

## 5. 边界检查

| 项 | 结果 |
|---|---|
| Penpot | 仅 P4 的 10 板（+ `04 · Notes` 追加）被修改；**Freeze 过程本身只读**（`execute_code` 未调用写入 API） |
| Android / iOS / Web | **未修改**（本轮仅只读引用 Android 文件并拷贝副本） |
| 数据库 / 业务逻辑 | **未修改** |
| Gold / BLIND / Baseline / 冻结资产 | **未修改** |
| `review/p0|p1|p2|ui2-p3|ui2-p3-fix-01|ui2-p4-0` | **未修改**（P4-0 与 ui2-p3 已逐文件哈希复算；`ui2-p3-fix-01` 27 文件 mtime 仍为 2026-09-23 17:52–17:57） |
| 历史 `PROGRESS.md` / `Reviewer.md` | **本次 Freeze 未修改任何内容**（P4 执行记录在 P4 开工轮已按追加方式写入 PROGRESS；Reviewer 条目由 Reviewer 自行维护） |
| git | **未执行 add / commit / push** |
| 阶段 | **未进入下一阶段**；未做任何修复 |

## 6. 已知问题（详表见 `evidence/UI2-P4-KNOWN-ISSUES.md`）

- **本轮新发现 / 新登记**：N-P4-1 Budget 预算设置区版式（Android 为通栏堆叠，Penpot 为紧凑同行）；N-P4-2 Home 预算卡「剩余」vs Android「还能花」；N-P4-3 分类预算 hint 缩短；N-P4-4 100% 非超支的配色更正；N-P4-5 Home 最近流水在首屏视口之下（沿用裁决）；N-P4-6 月报移除预算语义（取代 K5）。
- **沿用遗留**：K2 / K3 / K6 / K7 / K8 / K9 / K10 / K11（同上文件 B 表）。
- **需 Owner 裁决（不阻断）**：N-P4-1、N-P4-2 / N-P4-3、N-P4-6、K10 / K11 治理项。

## 7. 复现方式（Reviewer 可选）

1. 结构 / 几何 / 文本 / 样式：`reference/scripts/p4e-verify.js`（只读，经 Penpot 插件 `execute_code` 运行）。
2. 32 板文本指纹：`reference/scripts/p4g-fingerprint.js`。
3. 与 P3 基线比对：`reference/scripts/p4-compare-fingerprint.ps1 -CurFile <指纹输出>`。
4. 单板导出：`reference/scripts/p4-export.ps1 -Prefix "预算 Budget" -OutDir <目录>`。
5. 对照图合成：`reference/scripts/p4-compose.ps1 -FileList <a|b|c> -OutFile <png> -Cols 2 -Scale 1`。

> 注：Penpot 插件标签页长时间不活跃会被浏览器挂起（K9）；本轮取证期间出现 2 次，恢复后重跑成功。

## 8. 本 Bundle 的立场

- 本 Bundle **只提供事实与证据**；**不将 P4 标记为 PASS / CLOSED**。
- 是否通过、是否需要最小修复、是否接受已知问题，均由 **Reviewer 与 Owner** 决定。
