// 0.1.2 整改 · F11：各画板页头对象坐标横向对比（只读，紧凑输出）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const out = { lines: [], errors: [] };
function esc(s) { return String(s == null ? "" : s); }
const bs = P.children.slice().sort((a, b) => a.y - b.y || a.x - b.x);
for (const b of bs) {
  const nm0 = esc(b.name);
  const wanted = nm0.indexOf("首页 Home") >= 0 ||
    nm0.indexOf("月报 Month Report") >= 0 ||
    nm0.indexOf("流水 Ledger") >= 0 ||
    nm0.indexOf("我的 My") >= 0 ||
    nm0.indexOf("AI 记账 · 输入") >= 0 ||
    nm0.indexOf("预算 Budget · Light") >= 0;
  if (!wanted) { continue; }
  const parts = [];
  for (const k of (b.children || [])) {
    const ly = Math.round(k.y - b.y);
    if (ly < 0 || ly > 130) { continue; }
    if (esc(k.name).indexOf("状态栏") >= 0) { continue; }
    parts.push(esc(k.name).slice(0, 22) + "@" + Math.round(k.x - b.x) + "," + ly + "," + Math.round(k.width) + "x" + Math.round(k.height));
  }
  out.lines.push(esc(b.name) + " || " + parts.join(" | "));
}
return out;
