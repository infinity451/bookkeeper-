# Bookkeeper · 0.1.2 UI Sync 执行记录（Android → Penpot）

> 依据：Owner「执行 Bookkeeper `0.1.2 UI Sync` 完整同步批次」指令
> 事实基准：**Android 0.1.2 当前实现**（`git HEAD 1a272b6`，变更集 38 文件）
> 边界：**未修改 Android**（源码 / 测试 / 构建配置零改动）、**未 Freeze、未送 Reviewer、未 Owner Acceptance**、未执行 git；P0–P5 冻结证据与历史 Review 未改。
> 本轮性质：**UI Sync（同步）**，非新设计阶段；不新增功能、不改业务语义。

---

## 1. Android → Penpot 对照清单（完整覆盖 78 板）

| Android 页面 / 状态 | Penpot 板（各 × Light/Dark） | 板数 |
|---|---|---|
| `HomeActivity`（默认 / 部分关闭 / 全部关闭 / 调整余额弹窗） | `首页 Home · 默认 / 部分关闭 / 全部关闭 / 调整余额弹窗` | 8 |
| `ReportActivity` | `月报 Month Report` | 2 |
| `LedgerListActivity` | `流水 Ledger` | 2 |
| `AiEntryActivity`（输入 / 候选确认 / 已记账 / 规则命中 / 不可用） | `AI 记账 · 输入 / 候选确认 / 已记账 / 规则命中 / 不可用` | 10 |
| `BudgetActivity`（默认 / 未设置 / 已超支） | `预算 Budget / 未设置 / 已超支` | 6 |
| `ProfileActivity` | `我的 My` | 2 |
| `ManualEntryActivity`（新增 / 编辑） | `记账 · 新增一笔 / 编辑一笔` | 4 |
| `ImportActivity`（空态 / 预览 / 成功 / 失败） | `账单导入 · 空态 / 预览 / 成功 / 失败` | 8 |
| `ImportExportActivity` | `导入 / 导出` | 2 |
| `SettingsActivity` | `设置 Settings` | 2 |
| `HomeModulesActivity` | `设置 · 首页显示内容` | 2 |
| `SecurityActivity`（默认 / 门禁计数非零） | `隐私与安全 Security / 门禁计数非零` | 4 |
| `ProfileAccountActivity` | `账号 / 个人信息` | 2 |
| `InfoPageActivity`（权限 / 帮助 / 版本 / 关于） | `信息页 · 权限管理 / 帮助与反馈 / 版本更新 / 关于` | 8 |
| `LockScreenActivity`（初始 / 验证中 / 验证未通过） | `安全锁 Lock / 验证中 / 验证未通过` | 6 |
| `AskActivity`（初始 / 结果 / 需澄清 / 暂不支持 / 查询失败） | `查账 Ask / 结果 / 需澄清 / 暂不支持 / 查询失败` | 10 |
| **合计** |  | **78** |

> 覆盖结论：**Android 全部正式页面 / 状态均有对应板**；无缺板、无孤儿板（78 板全部可映射到 Android 页面或状态）。

---

## 2. 本轮实际修改（仅 4 张板；其余 74 张未动）

### 2.1 `设置 Settings · Light / Dark`（Chevron 规则同步）

| 项 | 内容 |
|---|---|
| 依据 | Android `SettingsActivity.kt:123-127`：`SettingRows.row(..., withChevron = false)`，该行（默认支付方式）**无 `onClick`** → `SettingRows.row` 自动规则不绘制箭头 |
| 改动 | 删除 `card-记账设置` 内「默认支付方式」行的 `Icon / 右箭头` 组件实例（连同其 3 个子对象 `icon-*` / `base-background` / `svg-path`） |
| 数量 | 每板删除 **4 个对象**（实例 + 3 子对象）；2 板共 8 |
| 保留 | `card-首页显示内容` 的右箭头**保留**（Android 该行 `onClick` → 应绘制） |
| 复核 | 全量 Chevron 扫描：`设置 Settings` 由 4 → **2 个对象**（= 1 个箭头位 × 2 对象），与 Android 一致 |

### 2.2 `账单导入 · 预览 · Light / Dark`（K2 导入汇总卡片同步）

| 项 | 内容 |
|---|---|
| 依据 | Android `res/layout/activity_import.xml:39`（`import_summary` = `bg_card` 卡片）+ `ImportActivity.preview()`（标题 + 5 行「标签 12sp muted / 值 15sp bold ink 右对齐」）+ 新串 `import_summary_title`「导入汇总」 |
| 改动 | `card-预览` 内：删除旧 5 行整句文本 → 新增 **1 个标题 + 5 个标签 + 5 个值 = 11 个文本对象**；卡片高度 **160 → 192**；卡片下方 4 个对象（`btn-确认导入` / `btn-取消` / 状态行 / 页脚说明）整体**下移 32px** |
| 数量 | 每板：删除 5 + 新增 11 + 位移 4 + 卡高 1；2 板共删 10、增 22、位移 8、卡高 2 |
| 数据 | 保留设计既有演示数据集（40 / 26 笔 ¥2,340 / 14 笔 ¥5,000 / 5 笔 ¥260 / 3 笔），未改 Canonical |
| 未动 | `账单导入 · 空态 / 成功 / 失败` 三态与 Android 一致（成功态 = 汇总卡清空、仅状态行），**未改** |

### 2.3 其余 74 板

- **未修改**。其中 64 板为 P3/P4/P5 正式板、14 板为整改新增状态板（C1–C7）；本轮仅**核对**（见 §3）。

---

## 3. Android → Penpot 对齐结果（逐项）

| 验收项 | 结果 | 证据 |
|---|---|---|
| 页面 / 状态覆盖完整 | ✅ 78 板 ↔ 16 个 Activity 的页面与状态一一对应 | §1；`verify-A/B/C.json`（26 + 22 + 30 = 78） |
| BottomNav 结构一致 | ✅ 全部**一级页面板**含 `导航 / 底部导航栏（设计稿）`：`nav=1, y=712, h=72` —— **16/16**（Home 默认/部分关闭/全部关闭 ×L/D = 6、月报 ×2、流水 ×2、我的 ×2、AI 记账 · 输入 ×2、预算 Budget ×2）。<br>另有 2 板 `首页 Home · 调整余额弹窗 ×L/D` 为 `nav=0`：属 **P5 冻结时的既定画法**（只绘制 Home 顶栏 + 遮罩 + 对话框，未绘制被遮罩的导航），非本批同步项（见 §5.4） | `scan-nav.json`（navCount=18，其中 nav=1 共 16） |
| Amount Spec 一致 | ✅ 全 78 板文本扫描：**违规 0**（无 `¥…​.00`、无 `¥-`、无 `-¥`/`+¥` 缺空格、无 `¥3520` 缺千分位、无 `¥6.5` 单小数） | `scan-amount.json`（`flagCount = 0`） |
| Home / Budget 图表一致 | ✅ Home 本月支出卡：`¥3,520` + `总支出` + 环图 + 图例 `餐饮 34% / ¥1,197` 等 5 行；本月预算卡：`¥8,000 / 已花 ¥3,520 / 剩余 ¥4,480 / 使用率 44% / 分类预算 餐饮 ¥420 / ¥800、游戏 ¥60 / ¥60`；Budget 专项预算行含环 53% / 100% + 横向条 | Home/Budget 板文本核对（Light/Dark 文本集一致） |
| Chevron 一致 | ✅ 修复后全库 **60 个 Chevron 对象**，逐板对应 Android 可点击行：`我的 My` 8 行、`导入 / 导出` 3 行、`设置 Settings` 1 行、`信息页 · 关于` 2 行、`首页 Home · 默认` 1 卡（本月预算整卡可点击）；**无「不可点击行带箭头」** | `scan-chevron-after.json`（byBoard） |
| 查账 / 安全锁 / 门禁状态一致 | ✅ 状态板文案与 Android 字符串逐字一致（`ask_status_ok/clarify/unsupported/error`、`lock_verifying`、`lock_failed`、门禁计数非零） | C 组 14 板（整改轮创建）+ 本轮复核未改动 |
| Light / Dark 结构一致 | ✅ 本轮改动的 4 板均成对同构（同对象数、同坐标、仅 Token 不同）；其余板沿用既有 L/D 配对（39 组） | `verify-A/B/C.json`（各板 `objs/texts` 逐板一致）+ 导出物 |
| 所有正式板 390×784 | ✅ 78/78 | `verify-A/B/C.json` |
| 无负坐标 | ✅ 78 板 `neg = 0` | 同上 |
| 无新的非预期 overlap / overflow | ✅ 两两重叠 **0**；越界仅既有 4 板（`首页 Home · 默认` L/D = 37、`设置 Settings` L/D = 11），**与同步前完全一致，未新增** | 同步前/后逐板 delta（仅 6 板变化，见 §4） |
| 文案与 Android 实现一致 | ✅ 本轮同步的 4 板已一致；另有 1 项**新发现分歧**记录后停止（§5 F-SYNC-1） | §2、§5 |
| 与 P3/P4/P5 关系明确、无无意回归 | ✅ 变化仅限 §2 的 4 板（delta 表可证）；既有 P3/P4/P5 正式板结构 / 坐标 / 其余对象未变 | §4 delta 表 |

---

## 4. 全量验证结果（同步前 vs 同步后逐板 delta）

对 78 板逐板比对「尺寸 / clip / 对象数 / 文本数 / 负坐标 / 越界 / 文本指纹」（同步前取自 `review/0.1.2-remediation/penpot/verify-phase{A,B,C}.json`）：

| 板 | 变化 |
|---|---|
| `设置 Settings · Light / Dark` | `objs 57 → 53`（删除 4 个 Chevron 相关对象） |
| `账单导入 · 预览 · Light / Dark` | `objs 31 → 37`、`texts 14 → 20`（删 5 加 11） |
| `首页 Home · 调整余额弹窗 · Light / Dark` | 仅文本指纹变化（上一轮 Closure 的 `12480.00 → 12480`，非本轮改动） |
| **其余 72 板** | **完全无变化**（尺寸 / 对象数 / 文本数 / 坐标统计 / 指纹一致） |

- 78 板三项统计：`390×784` **78/78**、`clipContent` **78/78**、`neg = 0`、`overlap = 0`、越界 **仅 4 板（既有）**。
- 导出物：本轮修改的 4 板已重导出（`boards-after/`）：`设置 Settings · {Light,Dark}`、`账单导入 · 预览 · {Light,Dark}`；目视通过（Chevron 已消失；汇总卡 = 标题 + 5 行标签/值，无溢出、无重叠）。

---

## 5. 未同步项及原因

### 5.1 新发现分歧（**记录后停止，未自行决策**）

| 编号 | 分歧 | 事实 | 处置 |
|---|---|---|---|
| **F-SYNC-1** | `AI 记账 · 输入`（idle）底部入口与 Android 当前行为不一致 | 设计：底部两枚按钮（`btn-流水` 170×44 + `btn-手动记账` 170×44）；Android：`renderIdle()` 将 `ai_confirm` / `ai_manual` 置为 **GONE**（仅「流水」可见），而「手动记账」以**卡内次级入口** `ai_manual_entry` 呈现，且 `ai_manual` 文案为「手动选类目」 | 属 P3 期结构与**产品/交互呈现**差异（非本批整改项）→ 按「新的产品设计分歧不自行决策」**记录并停止**，等待 Owner 裁决 |

### 5.2 已接受差异（不重做，保持现状）

| 编号 | 内容 | 状态 |
|---|---|---|
| N-P4-2 | Home 本月预算文案：Android `还能花` / 设计 `剩余`（跨板措辞不对称） | Owner 已接受 → 本次**不视为需同步项** |
| N-P4-1 | 预算设置区：Android 通栏「输入 + 主按钮」/ 设计紧凑同行 | Owner 已接受 |
| N-P4-3 | 分类预算 hint：设计缩短为「分类预算（元）」 | Owner 已接受 |
| N-P4-6 | Month Report 删除预算语义（Android 仍保留预算卡） | Owner 已接受 → 本次未回改设计 |

### 5.3 本批排除项（未触碰）

- **K8**（AI sparkle / 微信·支付宝品牌图形 / 类目图标近似 / 品牌视觉 / Penpot 环图 SVG 挂载方式）
- **N-P5-3 / N-P5-4**、安全锁 `gone` / 空状态行、Settings ScrollView 裁切、**K10 / K11 / N4 / N5**
- P0–P5 冻结证据包（`review/p0|p1|p2|ui2-*`）与历史 Review 正文

### 5.4 已冻结画法的既有简化（本次未改）

| 项 | 事实 | 处置 |
|---|---|---|
| `首页 Home · 调整余额弹窗 · Light / Dark` 未绘制被遮罩的底部导航 | P5 冻结记录明写「A1 保留 Home 顶栏 + 遮罩（真实 `AlertDialog` 变暗背景）」；Android 实际是「Home 页（含导航）被半透明遮罩覆盖」 | 属 **P5 已验收的既定画法**，本批未改；如需完全逐像素对齐，可作为后续小项 |

---

## 6. 是否具备 UI Sync Freeze 条件

**基本具备，但建议先裁决 F-SYNC-1**：

- 已具备：78 板规模与校验全绿（尺寸 / clip / 负坐标 / 重叠 / 越界均达标）、修改仅 4 板且 delta 可逐板复现、Amount Spec 与 Chevron 全库扫描 0 违规、一级页面导航与 Android 结构一致。
- 待决：**F-SYNC-1**（`AI 记账 · 输入` 底部入口）是否纳入本次同步 —— 若 Owner 判定为「Android 实现为准」，则需再改 1 张板（Light/Dark 2 板）；若判定为设计侧保留，则本批即可进入 Freeze。
- 本轮**未 Freeze、未送 Reviewer、未做 Owner Acceptance**；未修改 Android。

---

## 7. F-SYNC-1 处置记录（2026-09-26 · 追加，已按「以 Android 实现为准」修正）

> 本节为**追加记录**；§5.1 保留为当时的 finding 原文（Finding 时点状态），F-SYNC-1 的**当前状态以本节为准：已关闭**。

### 7.1 依据（Android 事实基准）

- `AiEntryActivity.renderIdle()`：`confirmButton.visibility = GONE`、`manualButton.visibility = GONE`（`:319-320`）→ idle 态底部三入口行**仅「流水」可见**。
- 底部行是 `layout_weight = 1` 的等分水平布局：另外两项 GONE 时，可见的「流水」按钮**占满整行**（内容宽 350dp × 高 48dp）。
- 卡内次级入口 `ai_manual_entry`（文案 `ai_manual_entry` =「手动记账」+ 说明 `ai_manual_entry_note` =「不用 AI，自己填金额、类目与日期」）**始终可见**，与底部按钮不是同一控件。

### 7.2 实际修改（2 板）

| 板 | 改动 |
|---|---|
| `AI 记账 · 输入 · Light` | 删除底部 `btn-手动记账@200,500`（含其标签文本，共 2 个对象）；`btn-流水` 由 **170×44 → 350×48**（标签重设为居中、垂直居中） |
| `AI 记账 · 输入 · Dark` | 同上（成对、同坐标、仅 Token 不同） |

- **保留**：卡内次级入口（「手动记账」+ 说明）未改；chips、解析按钮、隐私说明、底部导航均未改。
- **未触碰**：其它 AI 状态板（`候选确认` / `已记账` / `规则命中` / `不可用`）与其余 74 板。
- 对象计数：两板各 `objs 66 → 64`、`texts 21 → 20`（删除按钮板 + 其标签）。

### 7.3 验证结果

| 项 | 结果 |
|---|---|
| 与 Android idle 行为一致 | ✅ 底部仅「流水」且为整行按钮；卡内「手动记账」次级入口保留（与 Android 控件一一对应） |
| Light / Dark 结构一致 | ✅ 逐对象同构：两板 `objs=64 / texts=20` 完全一致、文本指纹相同；导出物像素级 **ink-mask 结构失配率 0.36%**（背景自适应阈值；差异来自抗锯齿与 Token 颜色） |
| 390×784 | ✅ 两板均 `390×784`、`clipContent = true` |
| 无新增负坐标 / 重叠 / 溢出 | ✅ 全 78 板复扫：负坐标 **0**、两两重叠 **0**、越界仍仅既有 4 板（Home 默认 L/D、Settings L/D），两板 `neg=0 / over=0` |
| 其它 76 板无无意变化 | ✅ 逐板 delta（对比 §4 的同步后状态）：**仅 2 板变化**（`AI 记账 · 输入 ×L/D`），其余 76 板尺寸 / 对象数 / 文本数 / 越界 / 指纹全部一致 |
| 导出与目视 | ✅ 重导出 `boards-after-fsync1/AI 记账 · 输入 · {Light,Dark} · 390×784.png`；目视：单个整行「流水」按钮、标签居中、无溢出 |

### 7.4 边界

- **未修改 Android**（本轮为纯 Penpot 写入；Android 变更集 38/38 哈希未变）。
- **未修改** P3/P4/P5 冻结证据与历史 Review；未处理其它已登记事项（K8 / N-P4-1·2·3·6 / N-P5-3·4 / K10·K11·N4·N5 等）。
- **未 Freeze、未送 Reviewer、未做 Owner Acceptance**；未执行 git。
