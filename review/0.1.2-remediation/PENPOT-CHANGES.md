# Bookkeeper · 0.1.2 UI Sync 前置整改 · Penpot 改动清单

> 文件：Penpot `Bookkeeper` → `02 · Screens · Light + Dark`（P3/P4/P5 冻结板内容未改）+ `04 · Notes · 差异与未确定项`
> 边界：未新增 Token / Component；未改 P3/P4/P5 任何画板的内容（仅见下 §2 的 1px 回位）

## 1. K6 · 画板坐标重叠（复核：无需改动）

- 只读实测（`scripts/r012-scan.js`）：Screens 页全部画板**两两无重叠** → `overlapCount = 0`。
- 历史登记的 4 组重叠在当前坐标下不存在：`月报 Month Report · Light` 在 x=-440、`首页 Home · 部分关闭 · Light` 在 x=440；`流水 Ledger · Light` 在 x=880、`首页 Home · 全部关闭 · Light` 在 x=1320；Dark 行同构。
- 原始输出：`penpot/scan-before-raw.txt`。**本轮未移动任何画板**。

## 2. F11 · Home 头部 1px 回位（已修）

| 项 | 值 |
|---|---|
| 作用板 | 6 张 Home 板（默认 / 部分关闭 / 全部关闭 × Light/Dark）+ 2 张 Home 弹窗板（同 header 结构，随同对齐） |
| 移动对象 | `brand-bg` 54→55、`🌿` 61→62、`Bookkeeper` 52→53、`记账，让生活更清晰` 78→79、`chip-月份` 54→55（chip 子对象随板同步） |
| 像素复核 | 重新导出后实测头部墨迹首行：Light `56 → 57`、Dark `57`（同一阈值口径）→ **L/D 对称**，与 F11 登记的基线一致 |
| 证据 | `penpot/fix-f11-raw.txt`、`penpot/headers-raw.txt`、`penpot/boards-after/*.png`（8 张重导出） |

## 3. K7 · `04 · Notes` §5 旧「仍未确定的设计项」清理（已完成）

- 标题：`5 · 仍未确定的设计项（不臆造）` → `5 · 旧「仍未确定的设计项」清理（2026-09-25 · 0.1.2 UI Sync 前置整改）`。
- 7 条旧条目逐条改为「已确定 / 已失效 + 依据」：

| # | 旧表述（要点） | 新表述（要点） |
|---|---|---|
| 1 | 余额调整弹窗、记账确认页「只出现在 ①③ 版」 | 余额调整弹窗**已确定并出板**（P5 A1）；记账确认页**已失效**（AI 记账页候选确认版式） |
| 2 | 我的二级页「本轮未做」 | **已确定并出板**（P5 B1–B11） |
| 3 | 月报「收入」「总览」分段未确定 | **已失效**（P4 Owner 决策：月报只保留支出分析） |
| 4 | 「待导入 0 笔」之后的导入结果界面未确定 | **已确定**（P3 账单导入 · 成功 / 失败；Android `import_done` / `import_error`） |
| 5 | 「我的」页 ID / 昵称占位值 | **已失效**（不再展示账号 ID；昵称由账号页真实提供） |
| 6 | 分类色「Android 代码中没有对应 token」 | **已确定**（`cat_food / cat_transport / cat_shopping / cat_daily / cat_other`，0.1.2 已落为 Android 语义 token） |
| 7 | 记账页分类九宫格「未逐项核对」 | **已失效**（P3 已按 Android CategorySeed 真实一级类目出板） |

- 复核：7 条对象宽度均为 1000 ≤ 板宽 1080（无溢出）；原文留档 `penpot/notes-section5-before.txt`，改后 `penpot/notes-section5-after.txt`。

## 4. N-P5-5 · 状态板补齐（新增 14 板，画板总数 64 → 78）

| 板名（各 × Light/Dark） | 位置 | 关键真实依据 |
|---|---|---|
| `查账 Ask · 结果` | (0, 7300/8200) | `AskService` ok 态：`ask_status_ok` + `ask_result_expense/_period/_category` |
| `查账 Ask · 需澄清` | (440, …) | `ask_status_clarify` + `CLARIFY_NO_TIME`（"没能确定查询的时间范围，请说明（如：本月 / 上月 / 近 7 天 / 2026-03）"） |
| `查账 Ask · 暂不支持` | (880, …) | `ask_status_unsupported` + `UNSUPPORTED_REASON`（"预算/预测/建议类问题暂不支持（预算属后续阶段），仅支持查账事实"） |
| `查账 Ask · 查询失败` | (1320, …) | `ask_status_error` + `ask_error_format` + `HttpGatewayClient` 真实失败码文案（`timeout` / "AI 响应超时"） |
| `安全锁 Lock · 验证中` | (1760, …) | `lock_verifying`「验证中…」+「验证」按钮**禁用**（`LockScreenActivity.verify()` 真实行为） |
| `安全锁 Lock · 验证未通过` | (2200, …) | `lock_failed`「未通过验证，请重试」+ 按钮恢复可用 |
| `隐私与安全 Security · 门禁计数非零` | (2640, …) | `GateCounters` 四计数非零态（演示值 `2 / 1 / 1 / 1`） |

- 全部 390×784、`clipContent = true`；页头/内容整体下移 44px（避开 0–44 状态栏区域，与 P5 修正口径一致）；Light 为结构源、Dark 同构。
- **状态演示数据**（登记，未改 Canonical / 初始值定义）：查账结果的金额与期间、门禁计数非零值。
- 清理：脚本失败产生的 5 个页面级游离 text（隐私边界文案）已删除，Screens 页恢复 `78 = 64 + 14` 板、无游离对象。

## 5. F8 · 基线补强（可复核性）

- 新增 `scripts/r012-verify.js`：按**每张画板**输出 `尺寸 / clipContent / 对象数 / 文本数 / 负坐标数 / 越界数 / 文本指纹`，并对**全部画板两两**计算重叠（补上 P5 复核「仅比较顶层子级 + 仅留前 5 条」的覆盖缺口）。分两段执行以避免单次响应截断，原始输出见 `penpot/verify-phase1.json` / `penpot/verify-phase2.json`。

## 6. 执行脚本（仓库内留档）

- `scripts/r012-scan.js`（K6 只读扫描）、`r012-headers.js`（头部坐标对照）、`r012-fix-f11.js`（F11 回位）、`r012-check-f11.js`（F11 复核）
- `scripts/r012-fix-k7.js` + `r012-notes-dump5.js`（Notes §5 清理与留档）
- `scripts/r012-c-ask.js` / `r012-c-lock.js`（N-P5-5 补板构建）、`r012-c-shift.js`（页头下移 44px）、`r012-verify.js`（全板复核）
- 导出 / 对照：`p4-export.ps1`（按前缀导出）、`p4-compose.ps1`（Light/Dark 对照图）
