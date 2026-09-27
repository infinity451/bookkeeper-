// 0.1.2 整改 · F11 复核（只读，紧凑输出；非 ASCII 转义，避免传输层截断）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
// 与 p5-export 同款：把非 ASCII 转义为 \\uXXXX，保证响应可被 regex 稳定解析
const esc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "\\u" + ch.charCodeAt(0).toString(16).padStart(4, "0"));
const HEADER = ["brand-bg", "🌿", "Bookkeeper", "记账，让生活更清晰", "chip-月份"];
const lines = [];
for (const b of P.children) {
  const nm = String(b.name || "");
  if (nm.indexOf("首页 Home · ") !== 0) { continue; }
  const parts = [];
  for (const k of (b.children || [])) {
    if (HEADER.indexOf(String(k.name || "")) < 0) { continue; }
    parts.push(esc(k.name).slice(0, 12) + "@" + Math.round(k.x - b.x) + "," + Math.round(k.y - b.y));
  }
  const chip = (b.children || []).find(k => String(k.name || "") === "chip-月份");
  const kids = chip ? (chip.children || []).map(c => esc(c.name).slice(0, 10) + "@" + Math.round(c.x - b.x) + "," + Math.round(c.y - b.y)).join(";") : "-";
  lines.push(esc(b.name).slice(0, 30) + " => " + parts.join(" | ") + " || chipKids=" + kids);
}
return { header: lines.join("  ###  "), count: lines.length, boards: P.children.length };
