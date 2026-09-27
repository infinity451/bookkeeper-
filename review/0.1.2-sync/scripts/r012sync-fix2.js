// 0.1.2 UI Sync · F-SYNC-1 修复：`AI 记账 · 输入`（idle）Light/Dark
//  依据（Android 事实基准）：AiEntryActivity.renderIdle() → confirmButton.GONE / manualButton.GONE，
//  底部三入口行仅「流水」可见（row 为 weight 布局 → 可见按钮占满整行 350×48）；
//  卡内次级入口 `ai_manual_entry`（「手动记账」+ 说明）保留。
//  动作：删除底部 `btn-手动记账` 入口；把 `btn-流水` 由 170×44 调整为 350×48 并居中其标签。
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const enc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "<" + ch.charCodeAt(0).toString(16).padStart(4, "0") + ">");
const out = { fixed: [], errors: [] };
const KEY = "AI \u8bb0\u8d26 \u00b7 \u8f93\u5165";
for (const b of P.children) {
  const bn = String(b.name || "");
  if (bn.indexOf(KEY) !== 0) { continue; }
  try {
    const rec = { board: enc(bn).slice(0, 24), removed: [], resized: [] };
    // 1) 删除底部「手动记账」入口（btn-手动记账*，仅页级子对象）
    for (const c of b.children.slice()) {
      const n = String(c.name || "");
      if (n.indexOf("btn-\u624b\u52a8\u8bb0") === 0) {
        rec.removed.push(enc(n).slice(0, 18) + "@" + Math.round(c.x - b.x) + "," + Math.round(c.y - b.y));
        c.remove();
      }
    }
    // 2) 「流水」入口铺满整行（与 Android weight 布局在另两项 GONE 时的实测宽度一致）
    const led = (b.children || []).find(c => String(c.name || "").indexOf("btn-\u6d41\u6c34") === 0);
    if (led) {
      const before = Math.round(led.width) + "x" + Math.round(led.height);
      led.resize(350, 48);
      const label = (led.children || []).find(c => c.type === "text");
      if (label) {
        label.resize(350, 18);
        label.align = "center";
        label.x = led.x;
        label.y = led.y + 15; // (48 - 18) / 2，垂直居中
      }
      rec.resized.push(enc(String(led.name || "")).slice(0, 14) + "|" + before + "->" + Math.round(led.width) + "x" + Math.round(led.height));
    }
    out.fixed.push(rec);
  } catch (e) {
    out.errors.push(enc(bn).slice(0, 22) + " :: " + String(e).slice(0, 180));
  }
}
out.fixedCount = out.fixed.length;
return out;
