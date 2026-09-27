<!-- 抽取自工作区 PROGRESS.md 第 1466 行至文件末尾（UI 2.0 唯一标题区间） -->
<!-- 重要：该段落在 git 中【未提交】（属于工作区改动），无 git 版本可比对 -->

## UI 优化与润色（UI 2.0）

> 本标题是 UI 2.0 的**唯一** Progress 记录区。后续所有 UI 2.0 批次都追加在本标题下，不再新建第二个 UI 2.0 标题。
> 只记录事实；计划不写成完成结果。

### 历史 UI 工作回溯

> 本节只登记 UI 2.0 **开始之前**已经真实完成的 UI / 设计工作，用于与之后的执行严格区分。
> 既有历史记录**只追加、不覆盖、不重写、不回填**。

#### 一、Android 0.1.1（UI 侧，已完成并冻结）

- Android 0.1.1 **P0 → P5 全部完成**，UI 2.0（P4）覆盖「我的」与二级页、本机偏好 4 类、首页完整重构与模块显隐、导入唯一入口、流水页查账入口、月报自绘饼图与 12 月趋势、手动记账兜底入口保留。
- 最终测试 **54 类 / 257 tests / 0 failures / 0 errors / 4 skipped**。
- **2026-09-19 正式冻结**：基线 commit `0915bd6`，`versionName 0.1.1 / versionCode 2`，APK `dist/bookkeeper-0.1.1.apk`（2,992,592 字节），SHA-256 `8BD0E5AA…DBBE19`（已复算一致）。
- 冻结约束生效：**不修改**产品代码、测试、数据库、资源、冻结资产、UI。

#### 二、Penpot 第一轮：真机反向还原（2026-09-19）

- 依据 P4 真机浅色/深色截图（1440×2560 @640dpi ≈ 360×640dp）反向还原 Home 页面。
- 建立 `00 · Foundations` / `01 · Components` / `02 · Screens · Light` / `03 · Screens · Dark` / `04 · Notes` 页面骨架。
- 建立语义色 Token（Light / Dark 同名覆盖）、Library Color、LibraryTypography、可复用组件与 Light/Dark 变体。
- 产出 Home Light / Dark 两块 360×640 基准板，关键几何与真机误差 ≤ 0.5dp（逐项像素比对）。

#### 三、Penpot 第二轮：参考图全量还原（2026-09-19 → 2026-09-20）

- 依据项目根目录 **4 张 ChatGPT UI 参考图**为主要视觉依据，扩展为**完整 8 页面**。
- 基准尺寸改为 **390 × 784**（不再受真机 360×640 viewport 限制）。
- 产出 **8 页面 × Light/Dark = 16 块基线画板**：首页 / 月报 / 流水 / 预算 / AI 记账 / 我的 / 记账（手动）/ 账单导入。
- 深色板由浅色板**克隆 + 颜色映射**生成（同页 y=900 行），非 token 驱动。
- Penpot 文件名已由 Owner 手动改为 **`Bookkeeper`**（插件 API 对 `File.name` 只读）。
- **16 块画板已全部完成导出 + 目视验收**。

#### 四、Design System 基础（UI 2.0 起点）

| 项 | UI 2.0 起点实测值（2026-09-21） |
|---|---|
| 页面 | 4 个：`00 · Foundations`(1 板) / `01 · Components`(68 板) / `02 · Screens · Light + Dark`(16 板) / `04 · Notes · 差异与未确定项`(1 板)；**03 缺号** |
| 基准尺寸 | 390 × 784（16 板一致） |
| 组件 | **68**（含 round-1 360 宽遗留组件，与 round-2 设计稿组件并存，未标 deprecated） |
| Library Color | **78** |
| Typography | **27**（存在 4 组同字号同字重重复；命名按字号+字重，无角色语义） |
| Token Set | 3 个：`Light`(38) / `Dark`(38) / `Dimensions`(16)；Light 与 Dimensions 激活 |

#### 五、已发现并已修复的问题（第二轮内）

1. 流水筛选胶囊标签缺失（错位到画板左上角被顶栏遮挡）→ 在 4 个胶囊内重建居中标签（Light + Dark）。
2. 流水 / 首页交易行图标全部相同 → 用 `swapComponent` 逐行换为对应类别图标（4 板 × 4 行）。
3. 首页第 4/5 行图标错位（工资显示游戏手柄、瑞幸咖啡显示钱包）→ 纠正为 钱包 / 餐饮。
4. 页面出现重复画板（26 块）→ 按名称去重并重排为 16 块。
5. 深色流水筛选文字对比度不足 → 改用 `#E8EAED`。
6. 环图 / 环形进度渲染错误（斜线）→ 改为 SVG 导入方案后修复。

#### 六、已知遗留问题（未修复，登记为事实）

- 首页 Light 导出 PNG **左上角存在一块彩虹弧形残留**（约 35×25px，位于手机外框之外）；已全页扫描非画板顶层对象未找到来源，画板内部内容经核验正常。
- 微信 / 支付宝图标为**抽象近似**（非真实品牌 logo）。
- 「生活用品」用书本图标、「教育」用学士帽图标，与参考图语义为**近似**。
- AI 页「一键识别」按钮缺少参考图中的小闪光装饰图标。
- 环图依赖 SVG 导入绕行方案（非原生 Path）。

#### 七、Penpot 技术限制（本文件实测确认）

1. `Path.content` **不可写**：对象 params / 数组 params / 内联参数三种格式均返回 `Value not valid: :content`。
2. `createShapeFromSvg()` 产物**不可重挂载**：`appendChild` 到已有画板或 `ungroup` 均报 `Cannot change the structure of a component copy`；可行姿势为「新建画板包裹 SVG 后再挂载画板」。
3. **跨页 `appendChild` 被禁止**：`Cannot modify a page that is not currently active` → 深浅画板必须同页排列。
4. `File.name` 对插件**只读**。
5. `export_shape` 只支持**单画板**导出；`shapeId: 'page'` 返回 500。
6. 浏览器长时间不活跃会**冻结插件标签页**（no heartbeat），连续重试无效 → 必须小批次写入（单批建议 ≤ 50 对象）。

### Phase 1 · 只读核对 + Progress 建档（2026-09-21）

**范围**：只读核对 Android 真实实现 + 补齐 `UI-FIX-TASKBOOK.md` 三处歧义 + 建立本 Progress 区。
**本轮允许修改**：`UI-FIX-TASKBOOK.md`、`PROGRESS.md`。**未修改** Android / 数据库 / 业务逻辑 / iOS / Web / 冻结资产 / Penpot。

**任务书补充（已写入 `UI-FIX-TASKBOOK.md`）**：

1. §12 新增 12.5「分类预算（固定 UI 演示数据）」：餐饮 ¥800 / 已支出 ¥420、游戏 ¥60 / ¥60、生活用品 未设置；明确分类预算**不要求**之和等于总预算 ¥8,000，不得为数学闭合凭空增加条目。
2. §12.1 补充「当前余额语义」：`¥12,480` 为固定演示值，数学关系仅用于演示自洽，**不代表** Android 自动计算；当前余额仍由用户维护，「调整余额」用于修改。
3. §12.3 补充「Home 近期流水显示条数」：Home 固定最近 5 条（对齐 `RECENT_COUNT = 5`），6 笔为跨页面完整数据集，第 6 笔在 Ledger 展示。

**核对结果（依据实测文件）**：

| 页面 | 核对文件 | 实测结论 |
|---|---|---|
| Home | `layout/activity_home.xml`、`ui/HomeActivity.kt` | 顶栏 = 品牌标记 + `home_brand` + **月份胶囊**（内含 `ic_calendar` + `home_month_label`，点击进月报）；**无搜索图标**；**无余额眼睛**；`home_balance` 为纯展示；「调整余额」有两处入口（整卡 `home_block_balance` + 文本按钮 `home_balance_action`），行为 = AlertDialog（`home_balance_title` / `home_balance_note` / 输入 hint「元，最多两位小数；可填 0 或负数」） |
| Ledger | `layout/activity_ledger_list.xml`、`ui/LedgerListActivity.kt`、`core/ask/AskService.kt` | 标题「账本流水」；右上角 `list_ask` chip 文案 = `nav_ask`「查账」→ 进 `AskActivity`（自然语言查账：LLM 只给 intent/time_type，本地确定性聚合，四态 ok/clarify/unsupported/error）；**无关键词搜索**（布局注释：决策 21「流水搜索本轮不做」）；筛选 = 开始日期 / 结束日期 / 类型 Spinner（全部/支出/收入）/ 类目 Spinner + 「筛选」+「新增」；结果行 = 38dp 圆底图标 + 标题 + 副标题 `ledger_row_subtitle`「日期 ｜ 一级类目」+ 金额 + **删除**按钮；**分页**「上一页 / x/y / 下一页」；空态 `list_empty`；金额 `yuan()` 整数不带小数 |
| AI 记账 | `layout/activity_ai_entry.xml`、`ui/AiEntryActivity.kt` | 真实链路 = 输入 → `ai_submit`「**解析**」→ 候选（`ai_candidates` 按钮列表，含「未分类」）→ `ai_confirm`「确认记账」→ `ai_saved`「已记账」；状态态：`ai_ready` / `ai_status_success`「规则命中，可直接记账」/ `ai_status_confirm`「请确认」/ `ai_status_error`「AI 暂不可用」；**两个手动入口**：`ai_manual_entry`「手动记账」（跳 ManualEntryActivity）+ `ai_manual`「手动选类目」（弹类目选择）；另有 `ai_nav_ledger`「流水」、**个人余额 `ai_balance` + `ai_balance_adjust`「调整余额」**；页脚隐私文案 `ai_privacy_note` =「账本只存本机；仅在你点击解析时把当前输入文本发送到 AI 网关，不发送任何账本内容。」；有草稿恢复 `ai_draft_restored` |
| Manual Entry | `layout/activity_manual_entry.xml`、`ui/ManualEntryActivity.kt`、`data/prefs/LocalPrefs.kt`、`core/model/LedgerModels.kt` | 结构 = 页头（`manual_title_create`「新增一笔」/ `manual_title_edit`「编辑一笔」）→ 金额卡（64dp / 26sp 粗体）→ 明细卡（类型 Spinner / 日期 EditText(date) / 类目 Spinner / 支付方式 Spinner / 备注）→ **`manual_auto` CheckBox「按规则自动分类（未命中用所选类目）」** → 「保存」→ 状态行；**日期为纯日期**（`LocalDate.now()` 默认，无时分）；**默认支付方式 = `LocalPrefs.defaultPayMethod`，默认值 `PayMethod.CASH`「现金」**（新建时预选，编辑按原值回填）；`PayMethod` 枚举 = 现金 / 微信 / 支付宝 / 银行卡 / 其他；类型为 Spinner（非分段胶囊）；**无分类九宫格**；编辑态类型不可改 |
| Budget | `layout/activity_budget.xml`、`ui/BudgetActivity.kt`、`core/budget/GatewayAdviceClient.kt` | 标题「预算与建议」；Hero 卡（本月预算 + 已支出 `budget_hero_spent` + 剩余 `budget_hero_left` + `budget_hero_over`「已超支」+ 进度条）；总预算设置卡（`budget_save_total`「保存总预算」）；分类预算设置卡（`budget_save_category`「保存分类预算」）；分类预算列表（`budget_categories_title`「分类预算：」+ `budget_orphans` 悬空预算标记）；**AI 预算建议真实存在**：`budget_advice_button`「**生成调整建议**」由用户**显式点击**触发，`GatewayAdviceClient` 为生产实现，`budget_advice_heading`「AI 建议（仅文字，不修改预算与账务）：」，`budget_privacy_note`「建议只发送当月聚合预算摘要…建议仅作参考，不自动修改任何数据。」 |

**Interaction Mapping 结果（UI element → Android 真实能力 → 页面行为）**：

| UI 元素 | Android 真实能力 | 结论 |
|---|---|---|
| Home 搜索图标 | **不存在** | 删除（任务书 A1 正确） |
| Home 日历图标 | 存在，但属「月份胶囊」内图标，`home_month_desc` =「选择月份（打开月报）」，行为 = 打开月报 | 保留但语义应为「选择月份 / 打开月报」，**不是**日期选择器或筛选 |
| Home 余额眼睛 | **不存在**（`home_balance` 纯展示） | **删除** |
| Home 调整余额 | 存在（两处入口 + 弹窗） | 保留并补弹窗（B1 / C1 正确） |
| Ledger 查账 | 存在（`AskActivity` 自然语言查账） | 保留，文案「查账」 |
| Ledger 关键词搜索 | **不存在** | 不得出现 |
| Ledger 日期/类型/类目筛选 | 存在 | 保留；Penpot 当前为「全部/支出/收入/筛选」胶囊，与真实「日期范围 + 类型 + 类目 + 筛选」不一致 → 待 Phase 3 对齐 |
| Ledger 删除 / 分页 | 存在 | **Penpot 当前缺失** → 待补 |
| AI 解析 | 存在，文案 =「解析」 | 保留；**Penpot 当前文案为「一键识别」（取自参考图），与 Android 不一致** |
| AI 候选 / 确认 | 存在 | 保留 |
| AI 手动记账 | 存在（两个入口） | 保留 |
| AI 个人余额 + 调整余额 | 存在 | **Penpot 当前缺失** → 待补 |
| Manual 自动分类 | 存在（CheckBox） | **Penpot 当前缺失** → 待补 |
| Manual 默认支付方式 | 存在（默认现金） | **Penpot 当前缺失** → 待补 |
| Manual 日期 | 存在（纯日期，无时分） | Penpot 当前显示「2026年9月18日 12:30」→ 需改为纯日期（对齐 A10） |
| My 8 个一级入口 | 存在（`profile_row_*` 8 项，均带真实描述文案） | Penpot 当前仅 5 项 → 待补齐（C3） |
| My 账号 ID | **不存在**（无对应字符串资源） | 删除「ID: 188****1234」（A3 正确） |
| Month Report 收入 / 总览 | **不存在** | 删除（B4 正确） |
| Budget AI 建议 | **存在**（显式点击 + 网关） | **应保留**；任务书 §8 的措辞（「没有真实能力则删除」）需按此结论执行 |

**新发现问题**：

1. **AI 主按钮文案冲突**：任务书 §18 提到「AI『一键识别』按钮缺失的小闪光装饰图标」，但 Android 真实文案为 `ai_submit` =「**解析**」。二者不能同时成立。
2. **Budget AI 建议判定分支未覆盖**：任务书 §8 假设「可能没有真实能力 → 删除」，实测**有真实能力**（显式点击触发、仅发聚合摘要、不修改账务）→ 结论应为保留；任务书缺少「有真实能力时保留并核对文案」的明确分支。
3. **Penpot 流水页结构与 Android 真实结构差异较大**：Penpot 当前为「搜索/日历图标 + 4 个胶囊筛选 + 日期分组列表」；Android 真实为「查账 chip + 日期范围输入 + 类型/类目 Spinner + 筛选/新增按钮 + 统计行 + 卡片列表（含删除）+ 分页」。是否按 Android 重排属 Phase 3 范围，需 Owner 明确。（任务书 §15「Ledger 筛选 → 不扩展」已暗示对齐，但未明确重排程度。）
4. **Home 顶栏未在任务书中列出改造项**：Android 顶栏只有一个「月份胶囊」（含日历图标），Penpot 当前是「搜索 + 日历」两个独立图标 → A1 删搜索后，日历图标语义需并入月份胶囊。
5. **Import 未纳入 Phase 1 核对范围**：任务书 Phase 1 列表为 Home / Ledger / AI / Manual / Budget，未含 Import；C8 要求 Preview 表达「总数 / 支出 / 收入 / 重复 / 待分类」，其真实字段需在 Phase 3 前补核 `ImportActivity` / `ImportService`。

**BLOCKER / NEED OWNER DECISION**：

| # | 项 | 类型 |
|---|---|---|
| D1 | AI 主按钮文案采用 Android「解析」还是参考图「一键识别」（影响 §18 闪光图标项是否保留） | NEED OWNER DECISION |
| D2 | Budget「AI 预算建议」是否按实测结论**保留**（显式点击触发） | NEED OWNER DECISION |
| D3 | 流水页是否按 Android 真实结构重排（日期范围 + 类型/类目筛选 + 分页 + 删除） | NEED OWNER DECISION |
| D4 | Import 真实字段补核是否纳入下一批次（Phase 3 前） | NEED OWNER DECISION |

**未完成项**：

- Import（`ImportActivity` / `ImportService`）真实字段未核对（不在 Phase 1 范围）。
- 其余 3 张参考图版本冲突项维持此前 `04 · Notes` 记录，未在本轮重新核对。

**当前状态**：Phase 1 完成。三处任务书歧义已补齐；Android 真实能力核对完成（Home / Ledger / AI / Manual / Budget）；Interaction Mapping 完成；本 Progress 区已建立且历史回溯完成；**未修改 Android / Penpot / 数据库 / 业务逻辑**。存在 4 项 NEED OWNER DECISION，不阻塞 Phase 2 的 Design System 部分，但 **D1 / D3 / D4 会影响 Phase 3 功能对齐**。

### Phase 2 · Design System 收敛（2026-09-21）— **BLOCKED**

**Batch 2-0（本批次实际完成）**

| 项 | 结果 |
|---|---|
| 日期 | 2026-09-21 |
| Phase / Batch | Phase 2 / Batch 2-0（准备） |
| 修改范围 | `UI-FIX-TASKBOOK.md`（§4.1 新增）、`PROGRESS.md`（本记录） |
| 实际修改 | ① 读取 `UI-FIX-TASKBOOK.md` 与 `PROGRESS.md`；② 将 Owner 拍板的 **D1–D4 同步进任务书**，新增 §4.1「Owner 已确认的 D1–D4（2026-09-21 追加）」；③ 追加本 Progress 记录 |
| 新发现问题 | — |
| BLOCKER | **Penpot 插件标签页被浏览器冻结**：首次盘点调用返回 `no heartbeat for 5139s`（约 85 分钟无心跳）；随后 2 次唤醒重试均返回 `suspended / frozen`。**Phase 2 的 M1–M6 全部需要 Penpot 读写，第一步「Design System 全量盘点」即无法执行。** |
| Penpot 技术限制 | 沿用「历史 UI 工作回溯 · 七」6 条（`Path.content` 不可写 / `createShapeFromSvg` 不可重挂载 / 跨页 `appendChild` 禁止 / `File.name` 只读 / `export_shape` 单画板 / 插件标签页会被浏览器冻结）。本次**再次实测确认第 6 条**（冻结后单纯重试无效，必须由 Owner 将标签页切到前台唤醒）。 |
| 未完成项 | **M1 Typography（27 → ≤14 角色样式）**、**M2 Color（单一事实来源 / 分类色入 Token / Light-Dark 原始值复核 / hero_soft、cat_fun、cat_shopping）**、**M3 Dimensions（清 360×640 legacy / 390×784 基准 / 尺寸规范）**、**M4 Components（round-1 legacy 清理 / 使用映射 / deprecated 引用归零）**、**M5 Amount Spec（全局统一格式）**、**M6 Light-Dark（同步机制 / 对比度检查）** —— **全部未开始，0 项完成**。 |
| 当前状态 | Phase 2 **未取得实质进展**：仅完成任务书决策同步与 Progress 建档；**未修改任何 Penpot 页面 / Component / Token / Style**。等待 Owner 将 Penpot 标签页唤醒后重跑 Batch 2-0 的盘点步骤。 |

**恢复方式（Owner 操作，一次性）**：在浏览器中把 Penpot 标签页切到前台并保持可见（不要最小化或长时间切到别的窗口），插件会自动恢复心跳；随后可继续执行 Phase 2。

**恢复后第一件事**：重跑 Design System 全量盘点（16 块画板实际使用的 Typography 组合、Token Light/Dark **原始值** `token.value` 逐条成对复核、Dimensions 清单、组件 ↔ 页面使用映射），再进入 M1–M6。

### Phase 2 · Batch 2-1 ～ 2-5（2026-09-21）— **部分完成，因插件再次冻结暂停**

**Batch 2-0（准备，已完成）**

| 项 | 结果 |
|---|---|
| 修改范围 | `UI-FIX-TASKBOOK.md`、`PROGRESS.md` |
| 实际修改 | D1–D4 同步进任务书（新增 §4.1）；追加 Phase 2 BLOCKED 记录 |

**Batch 2-1 · 盘点（已完成）**

- 16 块画板实际使用的 Typography 组合：**25 种**（Light 行统计）；Roboto 与 Noto Sans SC 混用；发现 **CJK 文案被设成 Roboto** 2 处（记账表单值 13/400、导入 chips 12/400）。
- 金额文本：**66 处**（Light+Dark），格式五花八门（`¥ 12,480.00` / `- ¥28.00` / `-¥1,197` / `¥0 / -` / `¥ 0.00`）。
- Token 原始值（`token.value`）复核：**Light/Dark 逐条成对正确**（此前用 `resolvedValue` 的观察会回落到激活集，已澄清）。分类色 / `tile_amber` / `ic_launcher_background` 两套同值属有意设计。
- 组件：**68 个，Screens 实际引用 35 个，未被引用 33 个**。
- Dimensions：仍含 `size.screen-width=360` / `size.screen-height=640` legacy。

**Batch 2-2 · M1 Typography（已完成）**

| 项 | 实际修改 |
|---|---|
| Library Typography | **删除 27 个旧样式，新建 14 个角色样式**：`Display/PageTitle`(20/700) `Title/Section`(15/700) `Title/Card`(13/700) `Body/Large`(14/400) `Body`(13/400) `Body/Small`(12/400) `Label`(11/400) `Caption`(10/400)｜`Numeric/Display`(28/700) `Numeric/Title`(15/700) `Numeric/Row`(13/700) `Numeric/RowSmall`(12/700) `Numeric/Caption`(11/400) `Numeric/CaptionBold`(11/700) |
| 文本重指（Light 行） | 15 处：`Roboto 24/700→28/700`、`Roboto 16/700→15/700`、`Roboto 10/400→11/400`、**`Roboto 13/400→Noto Sans SC 13/400`（CJK 误用拉丁字体）**、**`Roboto 12/400→Noto Sans SC 12/400`**、`SC 17/700→15/700`、`SC 14/700→15/700`、`SC 12/700→13/700`、`SC 9/400→10/400` |
| 结果 | Light 行组合数 **25 → 14**（+2 处 emoji 占位已登记） |
| 新发现问题 | 2 处 emoji（Home 品牌标记 / My 头像）作为 Text 元素存在，**不属于 Typography 体系**；按 §5 不得用 Emoji 作正式品牌图形 → 记为 Phase 6 待替换为矢量资产，本轮不计入 14 组合 |

**Batch 2-3 · M2 Color + M3 Dimensions（已完成）**

| 项 | 实际修改 |
|---|---|
| `hero_soft` 脱节 | Light 值 `#EAF8F0` → **`#EFFAF4`**（以页面已验收实际值为准）；Dark `#16241C` 不变 |
| 新增语义色 | `hero_text_muted` `#4E6B5C`/`#9DBFAE`、`hero_text` `#12291E`/`#E8F5EE`（Home hero + Budget AI 卡共 2 页面复用） |
| `cat_fun`/`cat_shopping` | 均为 `#A96BE8` → **判定语义不同（娱乐 vs 购物），保留双 token**，理由登记 |
| Token 计数 | Light **40** / Dark **40**；Library Color **82** |
| Dimensions legacy | **删除 `size.screen-width` / `size.screen-height`（360×640）** |
| Dimensions 修正 | `size.icon-circle` **38 → 40**（设计稿交易行圆底实际 40）；`radius.pill` → **`radius.full`** |
| Dimensions 新增 | `canvas.screen-width=390`、`canvas.screen-height=784`、`size.statusbar=44`、`size.nav=72`、`size.button=48`、`size.segment=34`、`size.tile.small=36`、`size.tile.large=44`、`size.icon.sm=16`、`size.icon.md=20`、`size.icon.lg=26`、`size.divider=1`、`size.progress.lg=10`、`radius.hero=22` |
| 失败项 | `radius.card.lg` 被拒绝（Penpot 把 `.` 视作路径，`radius.card` 已存在）→ 改用 `radius.hero` |

**Batch 2-4 · M3 间距统一（已完成）**

- `交易行-设计稿`、`区块标题-设计稿` 两个组件主页宽度 **344 → 350**（Light/Dark 两个变体各 1 次），内部右对齐文本右边缘 **+6** 跟随（Amount 右边缘 344 → 350）。
- Home Light 的 `区块标题-设计稿` ×1、`交易行-设计稿` ×5 实例 **x 23 → 20**，与 350 宽卡片（x=20…370）左右边缘对齐。

**Batch 2-5 · M5 Amount Spec（Light 行已完成）**

- **23 处金额统一**：`¥ 12,480.00 → ¥12,480`、`¥3,520.00 → ¥3,520`、`- ¥28.00 → - ¥28`、`+ ¥8,000.00 → + ¥8,000`、`¥ 3,520 / ¥ 8,000 → ¥3,520 / ¥8,000`、`-¥1,197 → ¥1,197`（报表汇总不重复负号）、`¥0 / - → ¥0`、`¥ 0.00 → ¥0`。
- 10 处原本已合规（`¥528` / `¥420 / ¥800` 等）。
- 分布：首页 8、流水 8、月报 3、预算 3、记账 1。

**Batch 2-6 · M4 Components（映射完成，标记失败）**

- 使用映射完成：**68 组件 / 35 被 Screens 引用 / 33 未被引用**。
- 14 个 round-1 legacy 候选（`底部导航栏` `最近标题行` `流水行` `进度条` `当前余额（英雄卡）` `本月支出` `本月预算` `卡片底` `英雄卡底` `预算卡底` `月份胶囊` `FAB` `图标圆底 38dp` `日期分组头`）→ **实测 Screens 引用 = 0** ✔
- **deprecated 标记两次尝试均失败**：① `LibraryComponent.name` / `.path` 赋值对变体头组件**静默无效**；② 改用 `mainInstance().name = "deprecated/…"`，请求在传输层中断（EOF），随后插件冻结，**执行结果未验证**。
- 技术限制登记：Penpot 无 deprecated 标记机制，组件名/路径对插件基本只读。

**BLOCKER**

| # | 项 | 说明 |
|---|---|---|
| B-1 | **Penpot 插件再次冻结** | 第 2 次盘点调用成功后，于 Batch 2-6 期间返回 `suspended`；连续 5 次唤醒重试全部失败。Batch 2-6 的 deprecated 标记执行结果**未验证**，M6 / Notes / 验收导出全部无法执行。 |
| B-2 | **Light / Dark 当前不同步（高优先级）** | 本轮所有修改只作用于 **Light 行**（按 M6「Light 为单一编辑源」原则）。**Dark 行仍是旧状态**：25 种字号组合、旧金额格式（`¥ 12,480.00` 等）、交易行宽 344、实例 x=23。**恢复连接后第一件事必须是执行 M6 的 Dark 重建**，否则 Dark 与 Light 不一致。 |

**未完成项**

- **M6 Light/Dark 同步机制**：Dark 行重建未执行（同步映射表也未写入 Notes）。
- **M2/M3 对比度检查**：Dark Hero 次级文字对比度、Light Budget 低比例进度条对比度 —— 未检查。
- **M4 deprecated 标记**：未生效（技术受限），替代方案待定。
- **Notes 页更新**：全部映射表（Typography / Color / Dimensions / Amount / Light-Dark / deprecated）未写入 `04 · Notes`。
- **本阶段验收导出**：未执行。

**当前状态**：Phase 2 完成 **5/6 项的 Light 侧**（M1 完成、M2 完成、M3 完成、M5 的 Light 侧完成、M4 映射完成但标记未生效）；**M6 未执行，Dark 行处于不同步状态**。未修改 Android / 数据库 / 业务逻辑 / iOS / Web / 冻结资产。

### Phase 2 · Final Gate（2026-09-21）— **PASS / CLOSED**

**日期**：2026-09-21
**范围**：16 板导出目视复核 + 必要视觉回归修复 + 归档。**未进入 Phase 3**。

#### 1) 16 板导出目视复核结果

全部 16 块 Light/Dark Board 已 `export_shape` 逐板导出（`out/gate2/`），并组成 4 张 2×2 对照图逐一目视检查：

| 对照图 | 画板 | 结果 |
|---|---|---|
| g1 | 首页 Light/Dark · 月报 Light/Dark | ✅ 通过 |
| g2 | 流水 Light/Dark · 预算 Light/Dark | ✅ 通过 |
| g3 | AI 记账 Light/Dark · 我的 Light/Dark | ⚠️ 发现 1 项缺陷（见下），修复后复检通过 |
| g4 | 记账 Light/Dark · 账单导入 Light/Dark | ✅ 通过 |

检查项全部确认：页面完整、无裁切、无异常空白；Typography 与 Amount 修改后无溢出/截断/错位；Light/Dark 结构一致；Hero / 金额 / 进度条 / 圆角正常；组件宽度 344→350 后无布局副作用；无残留旧组件或错误样式。

#### 2) 本轮实际修复（1 项）

**AI 记账页「购物消费」chip 越界**（Light + Dark 各 1 处，`chip-购物消费` 右边缘 412 > 画板 390，被裁切）。

- 性质：**非 Phase 2 造成，属本轮导出复核暴露的既有缺陷**。
- 处理：第一次仅左移，复核发现会与相邻 chip 重叠 → 改为**按 3 列网格重排两行 chips**（x=20/138/256，宽 110/110/114，间距 8，整体落在 20…370 安全区），内部文本同步居中。
- 复核：`overlap = []`、`overflow = []`（程序化实测），并重新导出 AI Light/Dark 目视确认。
- 边界：未改动 chip 文案、数量、语义，未新增组件。

#### 3) M1–M6 最终状态

| 项 | 最终状态 | 实测依据 |
|---|---|---|
| M1 Typography | ✅ 完成 | Library 27 → **14** 个角色样式；Light 与 Dark 两行均为 **16 种组合 = 14 角色 + 2 emoji 占位**；`offTarget = []` |
| M2 Color | ✅ 完成 | Token 为单一事实来源；`hero_soft` #EAF8F0→#EFFAF4；新增 `hero_text`/`hero_text_muted`；Light/Dark 原始值 **40/40 成对正确**；Library Color 82 |
| M3 Dimensions | ✅ 完成 | 删除 360×640 legacy；新增 `canvas.screen 390×784` + 12 项规范尺寸；`size.icon-circle` 38→40；`radius.pill`→`radius.full`；`radius.hero=22`；共 28 项 |
| M4 Components | ✅ 完成（标记受限） | 68 组件 / Screens 引用 **35** / 未引用 33；14 个 round-1 legacy **引用数 = 0**；deprecated 命名标记**技术不可行**，以 Notes 清单 + 引用归零验收 |
| M5 Amount Spec | ✅ 完成 | 23 处统一（另 10 处已合规）；两行金额格式全部符合 `¥3,520` / `- ¥28` / `+ ¥8,000` / 整数无 `.00` / 千分位 / 报表不重复负号 / `¥0` |
| M6 Light/Dark | ✅ 完成 | 映射表（30+ 条含渐变与分类色）写入 Notes；两行结构、字号、金额、颜色一致；对比度实测全部达标（正文 ≥5.49:1，图形 ≥4.64:1） |

#### 4) 已知未完成项（不阻塞 Phase 2 收口）

1. **2 处 emoji 正式品牌图形**（首页品牌标记 / 我的头像的 🌿）：仍为 Text 元素，属 §5「不得用 Emoji 作正式品牌图形」违规 → **保留为后续待办**（按 Final Gate 指令不扩大范围）。
2. **deprecated 命名标记**：技术不可行，以「引用归零 + Notes 登记 14 项清单」作为验收依据。
3. **`radius.card.lg`**：因 Penpot 路径前缀冲突改用 `radius.hero=22`，不再重建 token 体系。
4. **页面级功能对齐**（AI 主按钮文案「一键识别」→「解析」、AI 隐私文案、My 8 入口、流水重排、Import 核对等）→ 属 **Phase 3** 范围，本轮未动。

#### 5) 技术限制（本轮累计实测）

1. `Path.content` 不可写（三种 params 格式均 `Value not valid`）。
2. `createShapeFromSvg()` 产物不可重挂载（`appendChild`/`ungroup` 报 `Cannot change the structure of a component copy`）；可行姿势为「新建画板包裹后再挂载」。
3. 跨页 `appendChild` 被禁止。
4. `File.name` 对插件只读。
5. `export_shape` 仅支持单画板（`shapeId:'page'` 返回 500）。
6. 插件标签页会被浏览器冻结；本轮实测冻结 2 次、SSL/传输中断 1 次，冻结后单纯重试无效。
7. **`LibraryComponent.name` / `.path` 对变体头组件赋值静默无效**，主实例改名亦不落库 → 无法标记 deprecated。
8. **`delete + clone` 整行重建路径不可靠**：同一次执行内校验正确，下一次插件会话读到旧内容（疑与断线重连时文件重载有关）→ Light/Dark 同步改以「同一映射就地套用」实现。

#### 6) Blocker

**无 blocker。** 上述 8 条技术限制均已找到可行替代方案或降级口径，未阻断任何验收项。

#### 7) Phase 2 最终验收状态

> **Phase 2 = PASS / CLOSED**

验收对照：Typography ≤14 ✅（14）｜Numeric ≤4 ✅（4）｜分类色入 Token ✅｜Dimensions 无 360×640 ✅｜deprecated 引用归零 ✅（14 项 = 0）｜Amount 全局一致 ✅｜Light/Dark mapping 明确 ✅｜技术限制记录在 Notes ✅｜Design System 内容在 Penpot 中可实际使用 ✅｜16 板导出目视复核 ✅。

**可以进入 Phase 3，但本轮没有执行 Phase 3。**

### Phase 3-A/B · AI 记账 + 我的（2026-09-21）

**日期**：2026-09-21 ｜ **范围**：仅 AI 记账与「我的」两个页面模块。**未进入 P3-C Ledger**。

#### 1) Android 能力核对（只读，先行）

| 页面 | 核对文件 | 实测结论 |
|---|---|---|
| AI 记账 | `layout/activity_ai_entry.xml`、`ui/AiEntryActivity.kt`、`values/strings.xml` | 真实链路 = 输入 → `ai_submit`「**解析**」→ 候选（含「未分类」兜底）→ `ai_confirm`「确认记账」→ `ai_saved`「已记账」；四态 `ai_ready` / `ai_status_success` / `ai_status_confirm`「请确认」/ `ai_status_error`「AI 暂不可用」；`ai_manual_entry`「手动记账」+`ai_manual`「手动选类目」+`ai_nav_ledger`「流水」；`ai_balance`+`ai_balance_adjust`；`ai_privacy_note` =「账本只存本机；仅在你点击解析时把当前输入文本发送到 AI 网关，不发送任何账本内容。」 |
| 我的 | `layout/activity_profile.xml`、`ui/ProfileActivity.kt`、`values/strings.xml` | Hero 卡含「当前余额」(`home_balance_title_plain`) + 余额值 + 「调整余额」+ `profile_ledger_line`「本机账本：交易 N 笔 ｜ 类目 N 个」；两张卡共 **8 个一级入口**（账号 / 个人信息 · 设置 · 导入 / 导出 · 隐私与安全 ｜ 权限管理 · 帮助与反馈 · 版本更新 · 关于），每行均有真实描述文案；底部 `profile_footer`「让记账更简单，生活更有条理」；**不存在任何 ID / 账号字段** |

#### 2) 实际修改范围

- **Penpot `02 · Screens · Light + Dark`**：AI 记账由 1 板拆为 **3 态 × Light/Dark = 6 板**；「我的」Light/Dark 2 板原地重建。
- **Penpot `04 · Notes`**：追加「UI 2.0 · Phase 3-A/B」章节（25 个对象）。
- `PROGRESS.md`：本条记录。
- **未修改**：Android / 数据库 / 业务逻辑 / iOS / Web / Gold / BLIND / Baseline / 冻结资产；**未改** Phase 2 已 CLOSED 的 Design System（未新增 Token、未新增 legacy 组件）。

#### 3) AI 记账修改（P3-A）

| 项 | 结果 |
|---|---|
| 板名 | `AI 记账 · 输入` / `AI 记账 · 候选确认` / `AI 记账 · 已记账`（Light 行 x=1760/3520/3960，Dark 行同 x、y=900） |
| 输入态 | 输入框 hint「输入一句话…」+「**解析**」主按钮 +「手动记账」次按钮 + `ai_manual_entry_note` + 「支持的场景（示例）」4 条示例 chip + 底部仅「流水 / 手动记账」（对齐 `renderIdle()` 隐藏确认记账）+ 隐私说明 |
| 候选确认态 | 「请确认」+ 摘要「金额 ¥30 ｜ 日期 2026-09-18 ｜ 支出」+ 个人余额行 +「调整余额」+ 候选 4 枚（餐饮 / 交通出行 / 购物消费 / **未分类**）+「AI 只给候选，确认后才记账」说明 + 底部三入口「流水 / 手动选类目 / 确认记账」 |
| 已记账态 | 「已记账」+ 摘要 +「已写入本机账本」+ 余额行 + 底部「流水 / 手动记账」 |
| D1 执行 | `一键识别` → **`解析`**；实测全部 AI 板 `aiHasOneKey = false`、`aiHasParse = true` |
| 隐私文案 | 改为 Android 真实口径；实测 `aiHasLocalPrivacy = false`（「本地解析」已不存在） |
| 未表达 | AI 自动决定 / 自动入账 / 读取全部历史消费 / 「待确认账单」状态名 —— 均未出现 |

#### 4) 我的修改（P3-B）

- 新增 **Hero 余额卡**：头像 + `Bookkeeper` + `记录生活，掌控财务` + `当前余额` + `¥12,480`（Numeric/Display）+「调整余额」+ `本机账本：交易 6 笔 ｜ 类目 10 个`。
- 补齐 **8 个一级入口**（两卡各 4 行）：账号 / 个人信息 · 设置 · 导入 / 导出 · 隐私与安全 ｜ 权限管理 · 帮助与反馈 · 版本更新 · 关于（标题 + 真实描述 + 圆形图标底 + 右箭头）。
- **删除虚构 ID**：`ID: 188****1234` 已移除（实测 `myHasFakeId = false`）。
- 未设计任何二级页面。

#### 5) Light / Dark 与验收

- 程序化核查：8 块新板 **`overflow = []`**（无越界 / 裁切 / 重叠）；Light 与 Dark 结构一致。
- 金额遵循 Amount Spec（`¥12,480` / `¥30`：整数无 `.00`、`¥` 后无空格、千分位）。
- 复用 Phase 2 体系：Typography 14 角色样式、既有 Token（`hero_soft` / `hero_text` / `hero_text_muted` 等）、既有组件（状态栏 / 底部导航栏（设计稿）/ 图标）。
- **导出目视复核**：导出 5 板（AI 输入 / 候选确认 / 已记账 Light + 我的 Light / Dark）并集成为对照图完成检查 —— **通过**（`out/gate3/g-ai-my.png`）。
- 画板总数：**20**（8 基础屏 ×2 行 − 旧 AI 2 板 + 新 AI 6 板 + 我的 2 板）。

#### 6) 新发现问题 / 待裁决

1. **措辞冲突（NEED OWNER DECISION）**：`ProfileActivity` 真实标签为「**账号 / 个人信息**」，含「账号」字样，与任务书「不使用账号 / 登录 / 注册 / 在线账户语义」的要求冲突。本轮**按 Android 真实字符串落地**（配合真实描述「默认头像与本地昵称」，不产生互联网账号暗示），**未自行改写**，待 Owner 裁决是否改为「个人信息」。
2. 输入态底部两按钮位于隐私说明之上、候选确认态三按钮位于其下，两态底部节奏略有差异（未影响结构一致性，未视为缺陷）。
3. 2 处 emoji 品牌图形（首页品牌标记 / 我的头像）仍为 Text 元素 → 维持 Phase 6 待办。

#### 7) Blocker / 未完成项

- **无 blocker**。
- 未完成：P3-C Ledger（按边界不执行）；AI 闪光装饰图标（D1 允许但不强制）；上述 3 项待办。

#### 8) 当前状态

**Phase 3-A + 3-B 完成**（AI 记账 6 板 + 我的 2 板），Notes 与 Progress 均已归档；**未进入 P3-C Ledger**。

### Phase 3-C/D · Ledger + Home（2026-09-22）— **PASS / CLOSED**

**日期**：2026-09-22 ｜ **范围**：Ledger / 流水 与 Home / 首页。**未进入 P3-E Manual Entry / P3-F Bill Import**。

#### 1) Android 能力核对（只读，先行）

- **Ledger**（`layout/activity_ledger_list.xml` + `ui/LedgerListActivity.kt` + `core/ask/AskService.kt`）：页头「账本流水」+ 右上角 `list_ask` chip = `nav_ask`「查账」→ `AskActivity`（自然语言查账；LLM 只给 intent/time_type，聚合由本地确定性逻辑完成）；**无关键词搜索**（布局注释：决策 21「流水搜索本轮不做」）；筛选 = `filter_start`/`filter_end` 日期 + `filter_type` 类型 + `filter_category` 类目 + `filter_apply`「筛选」；`list_add`「新增」；统计 `list_summary`「共 N 条 ｜ 第 x/y 页」；列表行 = 38dp 圆底图标 + 标题 + `ledger_row_subtitle`「日期 ｜ 一级类目」+ 金额 + `list_delete`「删除」；分页 `list_prev`「上一页」/`list_page`/`list_next`「下一页」；空态 `list_empty`。
- **Home**（`layout/activity_home.xml` + `ui/HomeActivity.kt`）：顶栏 = 品牌标记 + `home_brand` + **月份胶囊**（`ic_calendar` + `home_month_label`「9月」，语义 = 当前月份 / 打开月报）；**无搜索图标、无余额眼睛**；Hero = `home_balance_title_plain`「当前余额」+ `home_balance` + chevron + `home_hero_expense`/`home_hero_left` + `home_balance_action`「调整余额」（两处入口 + AlertDialog）；四模块 = 当前余额 / 本月支出 / 预算进度 / 近期流水，受 `LocalPrefs.HOME_MODULES` 控制；近期流水 `RECENT_COUNT = 5` 且带「今天 / 昨天 / 日期」分组头；`home_all_off` 全关空态。

#### 2) Ledger 实际修改（已完成）

`流水 Ledger · Light / Dark · 390×784` **按 Android 真实结构整板重建**（页边距 16）：

- 页头：「账本流水」+ 右上角「**查账**」chip（替代原「搜索 + 日历」图标）。
- 筛选卡 358×176：开始日期 / 结束日期（各 161×44 `bg_field`）+ 类型「全部」+ 类目「全部（全部类目）」两个 Spinner + 「筛选」「新增」按钮。
- 统计行：「共 6 条 ｜ 第 1/1 页」。
- 列表：5 条可见行（午餐 - ¥28 / 地铁 - ¥6 / 京东购物 - ¥159 / Steam - ¥68 / 瑞幸咖啡 - ¥16），每行 = 38dp 圆底图标 + 标题 + 「日期 ｜ 一级类目」+ 金额 + 「删除」按钮；第 6 条（工资 + ¥8,000）位于滚动区下方（与 Android 一致）。
- 分页：固定于列表下方「上一页 / 1 / 1 / 下一页」。
- **未出现**：关键词搜索、假搜索框、假日历查询、排序/批量等未确认功能。

#### 3) Home 实际修改（已完成）

`首页 Home` 由 1 板 → **3 态 × Light/Dark = 6 板**（`默认` / `部分关闭` / `全部关闭`）：

- **Hero**：`本月可用` → 「**当前余额**」+ `¥12,480`（Numeric/Display）+ 右箭头；下方「本月支出 ¥3,520」｜「预算剩余 ¥4,480」；新增「**调整余额**」入口按钮。
- **顶栏**：删除搜索图标；保留品牌标记 + 月份胶囊（日历图标 + 「9月」），语义 = 当前月份 / 打开月报。
- **本月支出卡**：`¥3,520` + 「本月累计（1 日至今）」+「预算使用 **44%**」+ 进度条（数值对齐 Canonical）。
- **本月预算卡**：`¥8,000` / 已花 `¥3,520` / 还能花 `¥4,480` / 「使用率 44%」（对齐 Canonical；原 `¥3,000`/42% 已纠正）。
- **最近流水**：「最近」+「查看全部 >」+ **今天 / 昨天**分组头 + **固定 5 条**（午餐 - ¥28 · 地铁 - ¥6 · 京东购物 - ¥159 · Steam - ¥68 · 瑞幸咖啡 - ¥16）；**第六笔工资不在 Home**。
- **三态**：`默认`（四模块全开）· `部分关闭`（仅余额 + 最近流水）· `全部关闭`（统一空态「首页模块已全部关闭 / 可在「我的 → 设置 → 首页显示内容」重新打开。」）。
- **未表达**：Home 搜索、AI 洞察、余额隐藏/显示、日历筛选、拖拽排序、自由布局、自定义尺寸、模板。

#### 4) 数据一致性检查（实测）

- Ledger 统计「共 6 条 ｜ 第 1/1 页」与 Canonical 六笔交易一致；金额全部符合 Amount Spec（`- ¥28` / `+ ¥8,000` 等，整数无 `.00`）。
- Home `¥12,480` / `¥3,520` / `¥4,480` / `¥8,000` / `44%` 与 Canonical Snapshot 一致（原 42% / 43% / `¥3,000` 已纠正）。
- Home 最近流水条数实测 **5**（`homeRecentCount = 5`）。

#### 5) Light / Dark 检查（实测）

- Ledger 与 Home 两行均按同一构建器生成（就地重建，**未使用 `delete + clone` 整行重建**），结构一致。
- 程序化断言：`ledgerHasSearchIcon = false`、`homeHasSearch = false`、`homeHasEye = false`、`homeBalanceTitle = true`、`homeNoMonthUsable = true`、`homeHasAdjust = true`、`homeAllOffText = true`。
- 未新增 Token、未新增组件、未改 Phase 2 Design System。

#### 6) 收尾结果（Finalization，2026-09-22）

| 项 | 结果 |
|---|---|
| **Home clipping 修复** | 6 块 Home 画板（默认 / 部分关闭 / 全部关闭 × Light/Dark）已设置 **`clipContent = true`**（实测 `clip = true` × 6）。超出画板下边界的内容按视口裁切，等价 Android ScrollView 语义；**未删除交易行、未改数据、未改布局、未改 Board 尺寸**。程序化复核：**`overlap = []`**。 |
| **几何溢出说明** | 默认态第 4/5 条流水行仍位于画板边界之外（滚动内容），这是 Android 的真实行为；裁切后不再溢出到画布，属预期而非缺陷。 |
| **导出目视复核** | 导出 8 板（Ledger Light/Dark + Home 三态 × Light/Dark）并集成为 4×2 对照图逐板检查（`out/gate5/g-p3cd.png`）—— **通过**。确认：无溢出画布、无重叠、金额对齐、Typography 正常、Light/Dark 一一对应；Ledger 查账 / 筛选 / 新增 / 删除 / 分页清晰；**未出现**旧搜索语义、旧「本月可用」、余额眼睛、Home AI 洞察；Home 三态正确。 |
| **Notes 归档** | `04 · Notes` 已追加「UI 2.0 · Phase 3-C/D · Ledger + Home（2026-09-22）」章节（31 个对象），含 Android 核对、Ledger 最终结构、Home 最终结构与三态、Canonical 一致性、Light/Dark、clipping 修复结果、导出目视结果、技术限制与最终状态。 |
| **新发现问题** | 无新增缺陷。仅记录：Home 默认态第 4/5 条流水行在导航栏下方被视口裁切 —— Android 真实表现，非缺陷。 |
| **BLOCKER** | **无**。此前阻塞的 3 项（clipping 修复 / 导出目视 / Notes）已全部完成；Penpot 中断后经 4 次重试恢复。 |

#### 7) 最终验收

对照 15 项验收标准：Ledger L/D 正常 ✅ · Home 三态 L/D 正常 ✅ · Home 无越界溢出 ✅（clipContent）· 无新 overlap ✅ · 导出目视通过 ✅ · Canonical Snapshot 一致 ✅ · Amount Spec 一致 ✅ · Light/Dark 结构一致 ✅ · Ledger 无关键词搜索语义 ✅ · Home 无搜索 / AI Insight / 余额眼睛 ✅ · Home 当前余额与调整余额正确 ✅ · Home 最近流水固定 5 条 ✅ · Notes 已归档 ✅ · PROGRESS 已归档 ✅ · 无 blocker ✅。

> **Phase 3-C/D = PASS / CLOSED**

**当前状态**：Phase 3-C/D 完成并关闭（Ledger 2 板 + Home 6 板）。**未进入 P3-E Manual Entry / P3-F Bill Import / Budget 改造**。未修改 Android / 数据库 / 业务逻辑 / iOS / Web / Gold / BLIND / Baseline / 冻结资产。

### Phase 3-E/F · Manual Entry + Bill Import（2026-09-22）— **PASS / CLOSED**

**日期**：2026-09-22 ｜ **范围**：P3-E Manual Entry（新增一笔 / 编辑一笔）+ P3-F Bill Import（空态 / 预览 / 成功 / 失败）。**未进入 P3 后续阶段、未进入 Budget 改造**。

#### 1) Android 能力核对（只读，先行）

| 页面 | 核对文件 | 实测结论 |
|---|---|---|
| Manual Entry | `layout/activity_manual_entry.xml`、`ui/ManualEntryActivity.kt`、`data/prefs/LocalPrefs.kt` | 页头 `manual_title_create`「新增一笔」/ `manual_title_edit`「编辑一笔」；金额输入（64dp / 26sp 粗体）**初始为空** + hint「金额（最多两位小数）」；明细 = 类型 Spinner（默认「支出」）/ 日期（**纯日期、默认当天、无时分**）/ 类目 Spinner（一级 / 叶子，显示为「一级 / 叶子」）/ 支付方式 Spinner（默认 `LocalPrefs.defaultPayMethod` = `PayMethod.CASH`「现金」）/ 备注；`manual_auto` CheckBox「按规则自动分类（未命中用所选类目）」**默认未勾选**；`manual_save`「保存」；状态行 `manual_status` **初始为空**；编辑态**类型不可修改**。**不存在**分类九宫格 / 支出收入分段胶囊 / 时间或时分字段 / 账户字段 / 商户独立字段 |
| Bill Import | `layout/activity_import.xml`、`ui/ImportActivity.kt`、`core/importing/ImportService.kt`、`values/strings.xml` | 逐字确认：`import_pick`「选择文件（微信 xlsx / 支付宝 csv）」· `import_file`「文件：%1$s」· `import_confirm`「确认导入」· `import_cancel`「取消」· `import_ready`「解析完成，请核对后确认导入」· `import_importing`「导入中…」· `import_done`「导入成功 %1$d 笔，跳过重复 %2$d 笔」· `import_error`「解析失败：%1$s。未写入任何数据，请检查文件后重试。」· `import_cancelled`「已取消，未写入任何数据」· `import_total` / `import_expense` / `import_income` / `import_duplicate` / `import_pending`（「待分类（将归入其他）：%1$d 笔」）· `import_note` 全文。**不存在**拖拽上传 / 格式 chip / 「待导入」/ 导入中心语义 |

**统计口径核对（`ImportService.preview`，逐行确认）**：收支**笔数含重复行**（`expenseN++` / `incomeN++` 对所有行执行）；收支**金额不含重复行**（重复只累加 `duplicateSum`）；`total = records.size`；`duplicateN = duplicates.count { it }`；`pendingN = rows.count { it.pending }`，而 `classifyForPreview` 中收入恒为 `false`、仅支出未命中规则为 `true` → **待分类是支出的子集且含重复行**。

**金额格式核对（`ImportActivity.yuan()` + 对比）**：Import 预览用 `stripTrailingZeros().toPlainString()` → **无千位分隔**；Home `money()`（`HomeActivity.kt:476`）、Ledger `yuan()`（`LedgerListActivity.kt:272`）、我的（`ProfileActivity.kt:331`）均用 `DecimalFormat` + `#,##0`（千位分隔）→ **Android 内部存在格式不一致**，已作为事实登记（详见 §8）。

#### 2) P3-E Manual Entry 实际修改

- **新增 4 板**（`02 · Screens · Light + Dark`）：`记账 · 新增一笔 · Light · 390×784`（0,1800）· `记账 · 编辑一笔 · Light · 390×784`（440,1800）· 同名 Dark 两块（y=2700）。
- **删除旧板 2 块**：`记账 Manual Entry · Light` / `Dark`（`legacyRemain = []`）。
- 结构（页边距 20）：状态栏 → 左箭头 + 标题 → 金额卡 350×112（标签「金额」+ 字段 314×64）→ 明细卡 350×412（类型 / 日期 / 类目 / 支付方式 / 备注，字段 314×52、Spinner 行带下箭头）→ 自动分类 CheckBox（20×20，未勾选）→「保存」主按钮 350×48。
- 新增 vs 编辑差异：标题（新增一笔 / 编辑一笔）· 金额（hint / 回填 `28`）· 备注（hint「备注」/ 回填 `午餐`）· 类型（可选 / **置灰且无下箭头，不可改**）；日期 `2026-09-18`、类目 `餐饮·三餐`、支付方式 `现金` 两态一致。
- 状态行按 Android 初始态为空白 → **不建空文本对象**，不虚构「保存中…」；**不出现虚假金额 `¥0.00`**。
- **类目值修正（本轮）**：4 块 Manual 板的类目值由 `餐饮 / 食品餐饮` **修正为 `餐饮·三餐`** —— Android 真实类目树为 `core/category/CategorySeed.kt` 的 **16 一级 / 75 二级叶子**，Spinner 显示 `CategoryCatalog.pathOf()` 的「**一级·叶子**」（分隔符 `·`，`CategoryCatalog.kt:45`；`ManualEntryActivity.kt:80` 直接使用），依据 `assets/builtin_rules.json` 中餐饮类关键词 → `category_path = ["餐饮","三餐"]`。修正后 4 板重新导出复核（`out/gate6b/`）**通过**。

#### 3) P3-F Bill Import 实际修改

- **新增 8 板**：`账单导入 · 空态 / 预览 / 成功 / 失败 · Light · 390×784`（x=880 / 1320 / 1760 / 2200，y=1800）与同名 Dark 行（y=2700）。
- **删除旧板 2 块**：`账单导入 Import · Light` / `Dark`。
- 控件顺序严格对齐 Android：标题「账单导入」→「选择文件（微信 xlsx / 支付宝 csv）」主按钮 350×48 → 文件行 → 汇总卡 350×160（总行数 / 支出 / 收入 / 重复（将跳过）/ 待分类（将归入其他））→ **按钮行（「确认导入」与「取消」同行并排，各 171 + 间距 8）** → 状态行 → `import_note` 说明。
- 四状态：**空态**（无文件行 / 无汇总卡 / 无状态行，确认导入禁用灰）· **预览**（文件行 + 汇总卡 + 「解析完成，请核对后确认导入」，确认导入启用主色）· **成功**（文件行 + 「导入成功 35 笔，跳过重复 5 笔」；汇总按 Android `summaryView.text = ""` **清空**，确认导入禁用）· **失败**（仅选择文件 + 真实 `import_error` 文案，确认导入禁用）。
- 「解析中」「导入中」为瞬时状态，按 Owner 决策 **D3 / D6 不单独出板**；D5 示例文件名 `微信支付账单(20260901-20260930).xlsx` 已使用。

#### 4) Import Demo Snapshot 与统计关系（D4，本轮新构造）

> 总行数 **40** ｜ 支出 **26 笔，¥2,340** ｜ 收入 **14 笔，¥5,000** ｜ 重复（将跳过）**5 笔，¥260** ｜ 待分类（将归入其他）**3 笔** ｜ 成功后状态行「**导入成功 35 笔，跳过重复 5 笔**」

| # | 真实口径 | 本组数字的自洽关系 |
|---|---|---|
| ① | 收支**笔数含重复** | 26 + 14 = **40** = 总行数 |
| ② | 收支**金额不含重复** | 去重后支出 = 26 − 5 = **21 笔**、¥2,340 − ¥260 = **¥2,080** |
| ③ | 成功 / 跳过 = 总行数 − 重复 | **35 / 5** |
| ④ | 待分类为支出子集（含重复） | 3 笔 ⊂ 26 笔 |

**数据边界声明**：Import Demo Snapshot 是**独立的微信账单演示数据集**，与 Canonical 月度账本（`¥3,520` / `¥12,480` / `¥8,000`）**不混合计算**，**不改变 Canonical Demo Snapshot**，未引入冲突语义。

#### 5) 数据一致性与 Amount Spec

- Manual Entry 演示值沿用 Canonical 的 09-18 午餐 −¥28（金额 `28`、日期 `2026-09-18`、`餐饮 / 食品餐饮`、`现金`）。
- Import 四状态金额与 §4 Snapshot 完全一致，遵循 Amount Spec（整数无 `.00`、`¥` 后无空格、千位分隔）：`¥2,340` / `¥5,000` / `¥260`。
- 未新增 Token、未新增组件、未修改 Phase 2 已 CLOSED 的 Design System。

#### 6) Light / Dark

- 12 板由**同一构建器生成**（Light 行 y=1800 / Dark 行 y=2700），结构一一对应，未使用 `delete + clone` 整行重建。
- 每板 390×784、含状态栏实例；复用 Phase 2 的 14 个 Typography 角色样式与既有 Token 色值。

#### 7) 导出目视复核

12 板逐一导出 PNG（`D:\Learn\.drops\penpot-baseline\out\gate6\`：`m-new-l/d`、`m-edit-l/d`、`i-empty-l/d`、`i-prev-l/d`、`i-ok-l/d`、`i-err-l/d`）并集成为 **4×3 对照图 `g-p3ef.png`** —— **通过**：无越界 / 无重叠 / 无裁切；新增 / 编辑差异清晰（编辑态类型置灰且无下箭头）；Import 四状态的「确认导入」启用 / 禁用表现正确；Light / Dark 结构一致。

**复核后已重做**：独立复核发现的 2 项 P1 保真问题修正后，**12 板全部重新导出**（`out/gate6c/`，对照图 `g-p3ef-fixed.png`）并再次目视**通过**（详见 §11）。

复核补充：`编辑一笔` 板「保存」按钮下方**无残留文本**（此前观察为误报，已单独导出复核确认）。

#### 8) 程序化断言（只读实测）

`screensBoardCount = 32`（本轮前 24 板 + 新增 12 板 − 删除 4 块旧板），32 板**全部为 390×784**（`total390 = 32`）；`legacyRemain = []`。

Manual：`noGrid = true`（`gridHits = 0`）· `noSegment = true` · `noAccountField = true` · `noYuanZero = true` · `hasCash / hasAuto / hasAmountHint / hasDate / hasSave = true`。
Import：`noDrag / noChip / noPending / noCenter = true`；`hasFile / hasPick / hasConfirm / hasCancel / hasReady / hasDone / hasErr / hasTotal / hasExp / hasInc / hasDup / hasUncat = true`。

**两处早期「误报」的更正（重要）**：

1. `noSegment: false` —— 早期断言在全文本层面搜索「收入」，命中的是 Import 预览行「收入：14 笔，¥5,000」（真实 Android 文案）；Manual Entry 文本中只有「支出」。修正后 **`noSegment = true`**。
2. `noTime: false` —— 匹配 `\d{1,2}:\d{2}` 的 4 处文本**全部是状态栏时钟 `9:41`**（每板共有），「时间」/「时分」字样在 Manual 板中 **0 处** → 不构成 Manual 时间字段，**`noTimeField` 实质为 true**。

#### 9) 新发现问题 / 技术限制 / 未完成项 / Blocker

**新发现问题（3 项，均只登记事实，不自行改写实现或产品定义）**：

1. **Import 预览金额无千位分隔**：Android `ImportActivity.yuan()`（`ImportActivity.kt:193`）用 `stripTrailingZeros().toPlainString()`，而 Home `money()`（`HomeActivity.kt:476`）、Ledger `yuan()`（`LedgerListActivity.kt:272`）、我的（`ProfileActivity.kt:331`）均用 `DecimalFormat` + `#,##0` → **Android 内部不一致**。本轮 Penpot 统一按已确认的 **Amount Spec（千位分隔）**表达，**不改 Android**；标记 **NEED OWNER DECISION（不阻塞本轮验收）**。
2. **一级类目名「食品餐饮」不是 Android 类目**：真实一级为 餐饮 / 交通出行 / 购物消费 / 居住缴费 / 娱乐休闲 / 医疗健康 / 学习工作 / 人情往来 / 其他 / 工资薪酬…（`CategorySeed.kt`）。本轮已修正 4 块 Manual 板；**已 CLOSED 的 6 处未改**（流水 Ledger Light/Dark 副标题各 1 处、首页 Home 默认 / 部分关闭 × Light/Dark 共 4 处）→ 标记 **NEED OWNER DECISION**（是否回改 Ledger / Home 命名），按边界本轮不修改 P3-C/D 已关闭板。
3. **口径澄清（非缺陷）**：`ImportService.preview` 的收支笔数含重复行、金额排除重复行；若按「笔数去重」误读会出现 21 + 14 = 35 ≠ 40 的表面矛盾 —— 以真实实现为准。

**技术限制（沿用）**：`Path.content` 不可写；`createShapeFromSvg` 产物不可重挂载；跨页 `appendChild` 禁止；`File.name` 只读；`export_shape` 仅单画板；插件标签页会被浏览器冻结（须 Owner 切前台唤醒，单纯重试无效）；`delete + clone` 整行重建不可靠（改用就地构建）。本轮**未触发**插件冻结。

**未完成项**：无（本轮范围内）。P3 后续阶段与 Budget 改造未开始，按边界不执行。

**Blocker**：**无**。

#### 10) 独立复核与复核后修正（2026-09-22）

**独立复核方式**：由一个**独立复核 Agent** 仅凭 Android 源码 + Penpot 只读盘点进行核对（不转述本轮结论），并另做逐像素 Light/Dark 结构对比：6 对板**边缘差 0.00–0.10%**（仅 12–24px 抗锯齿）、ink 包围盒完全相同、边缘 3px 内 ink = 0 → 无越界 / 裁切，L/D 几何一致。

**复核发现且已修正（本轮范围内，3 项）**：

| # | 问题 | Android 依据 | 修正结果 |
|---|---|---|---|
| F1 | Import「确认导入」「取消」在 Penpot 中各占整行堆叠 | `layout/activity_import.xml`：两按钮同属一个 horizontal `LinearLayout`，各 `0dp + weight=1`，cancel `marginStart=8dp` → **并排各 171dp** | 8 板改为**同行并排**（x=20 / 199，各宽 171、间距 8），并收回因此空出的一行（其下元素上移 58） |
| F2 | Import「成功」态仍显示汇总卡 | `ImportActivity.confirmImport()` onSuccess：`summaryView.text = ""`（汇总清空、文件名保留） | 2 块「成功」板**移除汇总卡**并上移后续控件 172，保留文件行 + 状态行 |
| F5 | ① 未勾选 CheckBox 无描边（浅底几乎不可见）② 金额 hint 15/400 | Android CheckBox 未勾选为**描边方框**；金额 EditText `textSize=26sp / bold`（hint 同字号） | ① 加 1px `#6B7280` 描边；② hint 改 **20/700**（与金额值同字号；受 314dp 字段宽约束，避免溢出） |

**修正后断言（只读实测，8 + 4 板）**：Import 8 板 `sameRow = true` × 8、`widths = [171,171]`、`gap = 8`、`withinBoard = true`；`空态 / 失败` 无汇总卡、`预览` 有汇总卡、`成功` **无汇总卡且保留文件行 + 「导入成功 35 笔…」状态行**。Manual 4 板 `checkboxStroke = true`、`hasCatPath = true`（`餐饮·三餐`）、`oldCatGone = true`、hint 与金额值同为 20/700 级。

**复核后仍未修改（跨阶段，登记为 NEED OWNER DECISION）**：Ledger 2 板 + Home 6 板中的类目命名与 Android 真实一级类目不符（详见 §9-2）。按本轮边界**不修改 P3-C/D 已关闭板**。

**有意保留的处理差异（已写入 Notes）**：Import 汇总在 Android 为纯文本块（15sp、无卡片底色），Baseline「预览」态以 surface 卡片承载（与 Baseline 其他页面的卡片语言一致）；金额字号 Android 26sp 粗体 vs Baseline 20/700。

#### 11) 归档与最终验收

- `04 · Notes`：**唯一**新增章节「UI 2.0 · Phase 3-E/F · Manual Entry + Bill Import（2026-09-22）」（**47 个对象**，含 Android 核对 / Manual 结构 / Import 四状态 / Import Demo Snapshot 与统计关系 / 数据边界声明 / Light-Dark / 导出复核 / 断言 / 技术限制 / 金额格式补充记录 / 类目值修正记录 / **按钮排布与成功态修正记录**）。Notes 板高度 4327 → **6299**（实测），文本对象 **140** 个、越界 `overflow = []`；未创建重复章节。
- `PROGRESS.md`：本记录追加于既有唯一 `## UI 优化与润色（UI 2.0）` 下，**未修改任何历史记录**、未创建第二个 UI 2.0 标题。

| 验收项 | 结果 |
|---|---|
| 1 P3-E 新增/编辑 Light/Dark 结构一致 | ✅ |
| 2 P3-F 四状态 Light/Dark 结构一致 | ✅ |
| 3 无旧九宫格 / 分段胶囊 / 拖拽区 / 虚假搜索等违规语义 | ✅（断言 + 目视） |
| 4 Amount Spec 一致 | ✅ |
| 5 Light/Dark 对应 | ✅ |
| 6 文字均来自真实 Android 能力或已确认 fixture | ✅（逐字核对 + D5 文件名） |
| 7 导出目视检查全部新画板（12 板） | ✅ |
| 8 `04 · Notes` 新增唯一 P3-E/F 章节 | ✅ |
| 9 `PROGRESS.md` 追加、保留历史、无重复阶段标题 | ✅ |
| 10 无无法确认项 / Penpot 技术风险 | ✅（2 项差异均登记为 NEED OWNER DECISION，不自行改写实现或产品定义） |
| 11 独立复核发现的 F1 / F2 / F5 已修正并复验 | ✅（断言 + 12 板重导目视通过；跨阶段类目命名按边界只登记不改） |

> **Phase 3-E/F = PASS / CLOSED**

**当前状态**：P3-E Manual Entry（4 板）+ P3-F Bill Import（8 板）完成并关闭，画板总数 **32**。未修改 Android / 数据库 / 业务逻辑 / iOS / Web / Gold / BLIND / Baseline / 冻结资产；**未进入 P3 后续阶段与 Budget 改造**。