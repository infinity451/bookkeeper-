// P5 · 04 · Notes 追加章节（真实 Android 能力 / 状态范围 / 已知问题 / 未覆盖状态）
const _pgs = penpotUtils.getPages();
const np = _pgs.find(p => p.name.indexOf("Notes") >= 0) || _pgs[3];
await penpot.openPage(penpotUtils.getPageById(np.id));
const board = penpot.currentPage.root.children[0];
let maxBottom = 0;
const scan = s => { if (s.type === "text") { maxBottom = Math.max(maxBottom, s.y + s.height); } if (s.children) { for (const c of s.children) { scan(c); } } };
for (const c of board.children) { scan(c); }
let y = Math.max(maxBottom - board.y + 24, board.height + 20);
const out = { added: 0, startY: Math.round(y) };
function W(t) { let w = 0; for (const ch of t) { w += ch.charCodeAt(0) > 0x2000 ? 12 : 6.5; } return w; }
function H(t) { mkText(board, t, 32, y, 17, 700, "#1F2328", false); out.added++; y += 32; }
function L(t) { const s = mkText(board, "· " + t, 40, y, 12, 400, "#1F2328", false); out.added++; const n = Math.max(1, Math.ceil(W("· " + t) / 1000)); s.resize(1000, n * 17 + 2); s.verticalAlign = "top"; y += n * 17 + 5; }

H("UI 2.0 · P5 · 状态补齐 + 未覆盖真实页面（2026-09-25）");
L("**范围（Owner 指令）**：P5 = A（真实状态补齐）+ B（未进入 UI 2.0 基线的真实页面）。**不修改 Android**；**不重做 P3/P4 已 CLOSED 页面**；不纳入 BACKLOG #1/#2、F7/F8/F11、K2/K6/K7/K8、K10/K11、N4/N5。");
L("**新增 32 板（16 组 × Light/Dark，全部 390×784）**：A1 首页 Home · 调整余额弹窗｜A2 预算 Budget · 未设置｜A3 预算 Budget · 已超支｜A4 AI 记账 · 规则命中｜A5 AI 记账 · 不可用｜B1 查账 Ask｜B2 设置 · 首页显示内容｜B3 设置 Settings｜B4 导入 / 导出｜B5 隐私与安全 Security｜B6 账号 / 个人信息｜B7–B10 信息页 ·（权限管理 / 帮助与反馈 / 版本更新 / 关于）｜B11 安全锁 Lock。放置：A/B1–B3 在 y=3600（Dark 4500）；B4–B11 在 y=5500（Dark 6400）。**画板总数 32 → 64**。");

H("真实 Android 能力（逐页核对，只读）");
L("A1 余额调整弹窗：`HomeActivity.kt:441-460` AlertDialog（title `home_balance_title` / message `home_balance_note` / 输入回填 `BigDecimal(cents).movePointLeft(2).toPlainString()` / 按钮 `manual_save`「保存」+ 系统「取消」）。绘制为「页面顶栏 + 遮罩 + 对话框」；回填值按真实格式 `12480.00`（输入框为原始可编辑值，不套用展示口径）。");
L("A2 Budget 未设置：`BudgetActivity.kt:183-190`（`home_budget_unset`「未设置预算」、左侧置空、`heroTrack` INVISIBLE）+ `budget_no_total`「总预算：未设置」+ `budget_no_categories`「（未设置分类预算）」。板内**不绘制进度条**（真实 INVISIBLE）。");
L("A3 Budget 已超支：`BudgetActivity.kt:190-204`（`home_budget_over`「已超支」+ `budget_over_suffix`「（已超支）」）+ `:215-221`（`bg_progress_overflow` 超支色进度）+ `:265-270,300`（分类行超支色/加粗）。**状态演示数据**：总预算 ¥3,000 / 已支出 ¥3,520 / 剩余 `- ¥520` / 使用率 117.3%（Canonical 快照无法表达超支；与 P3-F Import 演示数据集同口径，**不改 Canonical**）。");
L("A4/A5 AI 状态：`AiEntryActivity.kt:218-224`（`ai_status_success`「规则命中，可直接记账」，confirm/manual VISIBLE）与 `:235-243`（`ai_status_error`「AI 暂不可用」，金额已本地解析时 confirm/manual 仍 VISIBLE）。两板几何复用 P3 已批准版式；错误态**不绘制摘要与候选**（真实分支不渲染）。");
L("B1 查账：`activity_ask.xml`（标题/副标题/输入框/「查一查」/状态行/说明）+ `strings.xml` 的 `ask_*`。仅绘制**初始态**；`ok / clarify / unsupported / error` 四态未出板，`loading` 属瞬时态（沿用 P3 决策）。");
L("B2 首页显示内容：`activity_home_modules.xml` + `HomeModulesActivity.kt:33-80`，4 个开关（当前余额 / 本月支出 / 预算进度 / 近期流水，默认全开）+ 顶部说明。");
L("B3 设置：`activity_settings.xml` + `SettingsActivity.kt:64-260`：外观（跟随系统 / 浅色 / 深色，默认跟随系统）/ 记账设置（默认支付方式 = 现金）/ AI 设置（模式 B：用户自带 DeepSeek API Key（临时测试）+ Key 输入 + 保存 Key / 删除 Key + 未配置状态）/ 首页显示内容（已显示 4/4）。");
L("B4 导入 / 导出：`ImportExportActivity.kt:49-68`：「导入账单」+「导出账本到文件」+「从文件恢复（合并）」+ 页脚说明（导出文件只含账本数据与门禁计数）。");
L("B5 隐私与安全：`activity_security.xml` + `SecurityActivity.kt:88-112`：隐私边界卡（`security_privacy_note`）/ 生物识别锁卡（按钮 `security_lock_enable` + `security_lock_note`）/ 模式 B 卡 + `security_ai_key_moved` / 门禁计数卡（`security_gate_counters_label` + 初始 0 值）+ `security_import_export_moved`。");
L("B6 账号 / 个人信息：`ProfileAccountActivity.kt:49-127`：头像（默认头像，不可自定义）/ 昵称（默认 `Bookkeeper`）/ 昵称输入（hint 留空按 Bookkeeper）+ 保存昵称 / 本机账本（交易 6 笔 ｜ 类目 10 个（叶子））/ 隐私说明。");
L("B7–B10 信息页：`InfoPageActivity.kt:70-162`：权限管理（4 条只读权限 + 生物识别锁「未启用」+ 解锁账本「本机可用」）/ 帮助与反馈（使用要点①–⑤ + 反馈渠道）/ 版本更新（0.1.1 / 2 / release ｜ 模式 B）/ 关于（品牌 + 关于正文 + 依赖与开源许可 + 隐私声明 / 版本信息入口）。");
L("B11 安全锁：`activity_lock.xml` + `LockScreenActivity.kt`：圆形底 + 锁图标 + 「账本已锁定」+「通过生物识别验证后才能进入」+「验证」；`关闭锁并进入` 初始 `gone` **未绘制**；状态行初始为空**未绘制**。");

H("设计系统与绘制口径");
L("复用既有 Typography / Color / Dimension / Component（卡片 `surface` 18 圆角、行 15/12/13sp、字段 44dp `field`、主/次按钮 48dp、开关、单选、分隔线 `outline`、`Icon/右箭头`、`Icon/左箭头`、`Icon/日历`、`Icon/下箭头`、`Icon/类别·餐饮`、`Icon/游戏手柄`、状态栏、底部导航（设计稿））；**未新增 Token / 组件**。");
L("**页头与状态栏**：B 页页头（返回 + 标题）与内容整体下移 44px，避开 0–44 状态栏区域（修正记录见下）。**二级页不绘制底部导航**（Android 二级页无 tab 栏）。");
L("**箭头绘制规则（N-P5-2）**：仅对「代码中带 onClick 的行」绘制箭头；静态展示行（权限条目、锁状态、本机账本、头像、昵称）不绘制。`SettingRows.row` 默认值本身为 `withChevron=true`，静态行是否显式传 `false` 未逐行核对（登记）。");

H("验收结果（程序化 + 导出）");
L("`p5-verify.js` 实测：P5 = **32 板**、P3/P4 = **32 板**（未改动）；**16 组 Light/Dark 逐对象（type/name/坐标/尺寸/文本）差异 = 0**；**负坐标对象 = 0**；页头与状态栏重叠 = 0（仅「调整余额弹窗」的遮罩按真实 AlertDialog 语义覆盖全屏）。");
L("唯一保留的「越界」：`设置 Settings` 的 AI 设置卡延伸至画板下边界之外（y=516+300=816 > 784）→ 由 `clipContent` 裁切，与真实 Android `ScrollView` 页面一致（同 Home 最近流水口径）。");
L("导出：本轮已导出 **16 板**（A 组 10 + B1–B3 6）并目视通过（页头/坐标修复后复核）；**其余 16 板（B4–B11）导出未完成** —— 单次运行约 10 分钟后中断（工具侧时长与 Penpot 会话 K9 抖动），脚本已备待补跑。");

H("已知问题与未覆盖状态（登记）");
L("N-P5-1：**Android Budget 页金额为两位小数、无千分位**（`BudgetService.yuan` = `BigDecimal.toPlainString`，真机渲染 `¥3520.00`），与 Home / Ledger / 我的（`#,##0`）及 Amount Spec 不一致 → 设计侧按 Amount Spec；属 Android 侧问题，建议与 K3（Import 金额格式）合并治理。");
L("N-P5-2：箭头绘制规则（见上）。N-P5-3：A3 状态演示数据（总预算 ¥3,000 / 已支出 ¥3,520）——Canonical 无法表达超支，未改 Canonical。N-P5-4：B5 门禁计数按初始 0 值、B9 版本信息取冻结值（0.1.1 / 2 / release ｜ 模式 B）。");
L("未覆盖状态：B1 查账的 `ok / clarify / unsupported / error` 四态（+ `loading` 瞬时态按 P3 决策不出板）；安全锁的验证中 / 未通过 / 已取消 / 不可用状态文案；门禁计数的非零态；`我的` 二级页其余入口（本轮未在范围）。");
L("技术限制（沿用）：`Path.content` 不可写；`createShapeFromSvg` 产物不可重挂载（环图/锁图标用容器板包裹方案）；跨页 `appendChild` 禁止；`File.name` 只读；`export_shape` 仅单画板；插件标签页会被浏览器冻结（本轮多次 `not ready`，经等待+重试完成）；**Penpot 不接受空字符串文本**（工具已按此规避）。");
return out;
