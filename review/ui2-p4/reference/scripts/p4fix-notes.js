// P4 Review Fix 01 · 04 · Notes 追加登记（只追加，不改历史；不改任何设计板）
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
function L(t) { const s = mkText(board, "· " + t, 40, y, 12, 400, "#1F2328", false); out.added++; const lines = Math.max(1, Math.ceil(W("· " + t) / 1000)); s.resize(1000, lines * 17 + 2); s.verticalAlign = "top"; y += lines * 17 + 5; }

H("修正登记 · P4 Review Fix 01（2026-09-24）");
L("**范围**：本登记为**记录级修正**，只追加 Notes 文本；**未修改任何设计板、未改 Token / 组件、未改底部导航**；Penpot 设计（32 板）内容不变。");

H("① Home 本月支出分类环图 = P4 新增的「前向设计」（已登记）");
L("**性质**：Home 本月支出卡中的分类环图（¥3,520 + 34/15/14/9/28% + 5 行图例）是 **P4 新增的设计表达**，属**前向设计（forward design）**——**设计已确定 ≠ Android 已实现**。");
L("**Android 现状（事实）**：Android Home 的 `home_block_month_expense` 模块（`activity_home.xml:178-247`）**未实现该环图**；其现有内容为「本月支出合计 + 本月累计（1 日至今）」+（已设置总预算时）「预算使用 x% + 进度条 + 支出/预算」。");
L("**数据来源与统计逻辑已有 Android 依据**：一级类目支出合计与占比由 `core/report/ReportService.kt:61-69`（`categoryList` 输出 `CategoryTotal(name, amountCents, sharePct)`）与 `:168`（`expenseByCategory = categoryList(...)`）提供；月报已用同一数据渲染环图（`ReportActivity.kt:228-229` `report.expenseByCategory.take(PIE_SLICES)` → `pieView.setSlices(...)`），**取前 5 个一级类目**（`ReportActivity.kt:280` `PIE_SLICES = 5`），与本次 Home 环图的 5 类表达一致；`ReportModels.kt:3-8` 定义 `sharePct`（保留 1 位小数）。");
L("**处理决定（Owner 已确认）**：**不删除环图、不修改现有设计**；环图保留为已确定的前向设计。后续若要落地到 Android，属**产品/实现决策**，需单独立项（本登记不构成 Android 改造授权）。");

H("② Home 首屏流水可见性变化（P4 版式结果，已登记）");
L("**事实对比（首页 Home · 默认 · Light，390×784，底部导航 y=712…784）**：**P4 前**（Hero 152 + 本月支出卡 118 + 本月预算卡 96）首屏可见 **2 条**流水（午餐、地铁）；**P4 后**（Hero 96 + 本月支出卡 224 + 本月预算卡 204）「最近」标题位于 y=676、首条流水 y=728 → 首屏可见 **0 条**流水（5 条仍全部存在于设计中，y=728/788/868/928/988，行高 54 未压缩）。");
L("**Owner 决策（继续有效）**：**5 条流水「实际存在即可」，不要求首屏无需滚动即可全部可见**；**不得压缩 Hero / 卡片 / 流水行高，不得进行版式重排**。");
L("**处理决定**：该变化属 **P4 版式结果**（源于 Owner 指定的 Home 信息结构：Hero + 分类环图 + 专项预算 + 最近流水），**本轮不做额外布局修复**；如需首屏露出流水，属新的版式/信息层级决策，需 Owner 另行裁决。");

H("③ P4 Bundle 聚合哈希说明更正（指针）");
L("`review/ui2-p4/P4-FREEZE.md` 与 `P4-MANIFEST.json` 中的「聚合 SHA-256 生成规则」已于同日更正：原表述「相对路径 Ordinal 升序」**不准确**；实际生成顺序 = **manifest `files` 数组顺序**（生成时为 PowerShell `Sort-Object -Property path -CaseSensitive`，区域性排序，与严格 Ordinal 不同）。逐文件 SHA-256（72/72）完整性校验**不变**。完整说明见 `repo:review/ui2-p4/evidence/P4-REVIEW-FIX-01.md`。");
return out;
