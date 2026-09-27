// P4 · 将 Home + Budget + Month Report 精修结果写入 04 · Notes（追加，不改历史）
const _pgs = penpotUtils.getPages();
const np = _pgs.find(p => p.name.indexOf("Notes") >= 0) || _pgs[3];
await penpot.openPage(penpotUtils.getPageById(np.id));
const P = penpot.currentPage.root;
const board = P.children[0];
let y = board.height + 60;
const out = { added: 0, board: board.name };
function W(t) { let w = 0; for (const ch of t) { w += ch.charCodeAt(0) > 0x2000 ? 12 : 6.5; } return w; }
function H(t) { mkText(board, t, 32, y, 17, 700, "#1F2328", false); out.added++; y += 32; }
function L(t) { const s = mkText(board, "· " + t, 40, y, 12, 400, "#1F2328", false); out.added++; const lines = Math.max(1, Math.ceil(W("· " + t) / 1000)); s.resize(1000, lines * 17 + 2); s.verticalAlign = "top"; y += lines * 17 + 5; }

mkText(board, "UI 2.0 · P4 · Home + Budget + Month Report 页面精修（2026-09-24）", 32, y, 20, 700, "#1F2328", false); out.added++; y += 34;

H("Owner 决策（P4 执行依据）");
L("Home Hero 删除重复的「本月支出 / 预算剩余」；本月支出改为分类环图（金额 + 主要类别，不加额外说明区）；本月预算保留总预算进度并展示已设置的专项预算，**未设置预算不显示**；最近流水保持 5 条规则与真实语义。");
L("Budget 作为真正的预算管理页；删除 `+ 添加预算`（Android 无对应控件，不得虚构）；改用 Android 真实的「保存总预算 / 保存分类预算」输入与保存语义；AI 建议区按 Android 真实初始态表达（按钮 + 空文本位 + 隐私说明，允许调整卡片高度）；「生成调整建议」按钮按 Android `UiSecondaryButton` 统一样式。");
L("Month Report 保持消费分析定位，不恢复「收入 / 总览」，不加入预算管理语义，与 Canonical Snapshot 一致。");
L("参考图（图 1 月报图表表达 / 图 2 预算结构）仅作信息层级与模块关系参考；Token 与已确认规则优先于图片配色与字号。");

H("Android 能力核对（只读，先于设计）");
L("Home（`activity_home.xml` + `HomeActivity.kt`）：`home_block_month_expense` **不可点击**（无监听器）→ 不绘制 chevron；`home_block_budget` `clickable=true` 且点击进 `BudgetActivity` → 保留 chevron 表达可进入；`home_budget_categories` 为真实分类预算明细（**最多 3 行**（`CATEGORY_ROWS`），无数据整块 `GONE` 不占位）；`home_recent_title`「最近」+ `home_recent_all`「查看全部」（点击进流水）；`home_month_expense_note`「本月累计（1 日至今）」；`home_budget_usage_label`「使用率」；`home_budget_over`「已超支」。");
L("Budget（`activity_budget.xml` + `BudgetActivity.kt` + `core/budget/BudgetService.kt`）：hero = 本月预算 + 已支出 + 剩余 + 超支标记 + 进度条；**总预算设置** = `budget_total_hint`「总预算（元，最多两位小数）」+ `budget_save_total`「保存总预算」；**分类预算设置** = 类目 Spinner `budget_category` + `budget_category_hint`「分类预算（元，最多两位小数）」+ `budget_save_category`「保存分类预算」；分类预算列表 `budget_categories_title`「分类预算：」**只列已设置项**（`BudgetService` 只返回已设置；被删类目的记录进 orphans），空态 `budget_no_categories`「（未设置分类预算）」；`budget_total_line`「总预算：%1$s ｜ 已支出 %2$s ｜ 剩余 %3$s ｜ 使用率 %4$s」→ 页面用「已用 / 剩余 / 使用率」三列为 Android 真实口径；**超额判定 `over = spent > budget`（严格大于）**，故 `¥60 / ¥60` = 100% **不是超支**（本轮据此改为 primary 色，替代旧板的 danger 色）；AI 卡初始态 = `budget_advice_button`「生成调整建议」+ `budget_advice_text` **空**（不建空文本对象，保留空文本位）+ `budget_privacy_note` 始终显示；`budget_advice_heading`「AI 建议（仅文字，不修改预算与账务）：」**仅成功写入后出现**，初始态不可见 → 本轮不绘制标题。");
L("核对结论：P4 三项均与 Android 真实能力一致；未新增任何 Android 不存在的能力。");

H("结构变化");
L("Home · 默认（Light/Dark）：Hero 350×96（当前余额 `¥12,480` + 调整余额入口，**已删除重复的本月支出 / 预算剩余两行**）→ 本月支出卡 350×224（`¥3,520` + 「本月累计（1 日至今）」+ 支出分类环图 120px（34/15/14/9/28%）+ 5 行图例：餐饮 `¥1,197` / 交通 `¥528` / 购物 `¥492` / 日用 `¥316` / 其他 `¥987`）→ 本月预算卡 350×204（`预算 ¥8,000` + chevron｜已花 `¥3,520`、剩余 `¥4,480`、使用率 `44%` + 总进度条 138/314｜分类预算：餐饮 `¥420 / ¥800` 53%、游戏 `¥60 / ¥60` 100%）→ 「最近」区（查看全部 + 今天 2 条 / 昨天 3 条 = 5 条，行高 54 未压缩）。");
L("Home · 部分关闭 = Hero + 最近流水（5 条）；Home · 全部关闭 = Hero + 空态卡（文案不变）。三态仍为 6 块板。");
L("Budget（Light/Dark）：标题「预算」+ 月份胶囊 → 顶部总预算卡 350×112（本月预算 `¥8,000`｜已用 `¥3,520` / 剩余 `¥4,480` / 使用率 `44%` + 总进度条 138/314）→ 「专项预算」：餐饮（`¥420 / ¥800`、环形进度 53%、横向进度 136/256）、游戏（`¥60 / ¥60`、环形 100%、横向 256/256）→ 「预算设置」卡 350×116（总预算输入 + 保存总预算｜类目 餐饮⌄ + 分类预算（元）输入 + 保存分类预算）→ AI 建议卡 350×124（`btn-生成调整建议` 150×40 + 空文本位 + 两行隐私说明）。**已删除「+ 添加预算」与「生活用品 未设置」**；分类列表只显示已设置类别。");
L("Month Report（Light/Dark）：**移除预算管理语义**（删除「预算使用 44%」文本、进度条与 `¥3,520 / ¥8,000` 支出-预算对），本月支出卡由 126 → 84；支出分类卡 y=262、近 12 个月趋势卡 y=564；仅保留「支出」分段与消费分析内容。");

H("Design System 与对应关系");
L("复用既有 Token（`primary` / `primary_container` / `surface_variant` / `home_progress_track` / `tile_*` / `cat_*` / `hero_*` 等）与既有组件（状态栏 / 底部导航栏（设计稿）/ 各类图标）；**未新增 Token、未新增组件、未修改 Phase 2 的 Typography 体系**；环图与环形进度继续使用已验证的「SVG + 容器画板」方案。");
L("本次几何与文本级复核：10 块板 Light/Dark **逐项结构一致（Home ×3 与 Budget 差异 0；月报仅 2 处中文字形自动宽度 ±1px）**；越界 0、同级重叠 0（Home 默认板最近流水位于 390×784 视口之下，`clipContent=true` 裁切，与 Android ScrollView 语义一致，沿用 Owner 裁决）。");
L("按钮样式（F1 已落实）：`btn-生成调整建议` = 背景 `surface_variant`（Light `#EDF1EE` / Dark `#262B28`）、圆角 14、文字 `ink`（`#1F2328` / `#E8EAED`）、**15px + bold**；卡片底色改用 `primary_container`（Light `#DBEFE2` / Dark `#1C3126`，即 Android `bg_budget_card`）。");

H("登记差异与未处理项");
L("① Home 预算卡标签用「剩余」（Owner P4 指定 + Android `budget_total_line` 亦用「剩余」），Home 模块自身字符串为 `home_budget_left_label`「还能花」——两处口径差异已登记，未改 Android。");
L("② 分类预算金额输入框 hint 采用缩短版「分类预算（元）」（Android 原文为「分类预算（元，最多两位小数）」，受 110px 字段宽度限制）；字段宽度受限属版式取舍，已登记。");
L("③ 月报「预算使用」语义整体移除（原为 K5 修复对象）→ 该项由 P4 的职责去重取代；Canonical 数值校验在 Home / Budget 两处继续成立。");
L("④ 未处理（沿用登记）：Home 最近流水位于首屏视口之下；K3 Android Import 金额格式；emoji 品牌图形 / deprecated 标记 / 闪光图标 / 近似图标 / 环图 SVG 绕行等 K8 项；K6 画布坐标重叠 4 组；UI 2.0 记录未纳入 git。");
L("⑤ 技术限制（沿用）：`Path.content` 不可写；`createShapeFromSvg` 产物不可重挂载；跨页 `appendChild` 禁止；`File.name` 只读；`export_shape` 仅单画板；插件标签页会被浏览器冻结；`delete + clone` 整体重建不可靠（本轮采用「同前缀先删后建 + 就地调整」）。");
return out;
