// P4 · Notes 追加「修正记录」（F1 保真度修正 + 版式取舍登记）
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

H("修正记录 · P4 Budget 保真度（2026-09-24）");
L("`btn-生成调整建议` 由 150×40 修正为 **314×48 通栏**：对齐 Android `UiSecondaryButton` 的 `match_parent` + 48dp 高度（`themes.xml:199-207` / `bg_button_secondary.xml`）；文字 15/700 = Android 15sp bold + `@color/ink`；底色 `surface_variant`。");
L("隐私说明由 10/400 修正为 **12/400 两行**：对齐 Android `budget_privacy_note` 12sp + `@color/muted` + `marginTop 10dp`；按钮与说明之间的 12px 空档即 Android `budget_advice_text`（初始为空、`marginTop 12dp`）的空文本位。");
L("分类专项预算行由 76 修正为 **72** 高（腾出空间给 48 高按钮）；`¥60 / ¥60` 100% 判定为非超支（Android `over = spentCents > budgetCents`），环形与横向进度均使用 `primary`。");
L("**版式取舍登记（需 Owner 裁决）**：Android 预算设置区为两张卡、每张「通栏输入 52dp + 通栏主按钮 48dp」；受 390×784 视口限制（hero + 专项预算 + AI 卡已占满可视区），Penpot 采用**紧凑同行排布**（输入 44 高 / 主按钮 100×44）。控件语义与文案一致，**版式与 Android 有差异**，与 K2（Import 汇总块）同类登记。");
return out;
