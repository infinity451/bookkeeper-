// 0.1.2 整改 · K7：导出 `04 · Notes` 板第 5 节（y ∈ [700, 1100]）文本（只读，ASCII 转义）
// 非 ASCII → `<XXXX>`（纯 ASCII 编码，避免 JSON 反斜杠转义带来的解析歧义）
const esc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "<" + ch.charCodeAt(0).toString(16).padStart(4, "0") + ">");
const _pgs = penpotUtils.getPages();
const pg = _pgs.find(p => String(p.name).indexOf("Notes") >= 0);
await penpot.openPage(penpotUtils.getPageById(pg.id));
const P = penpot.currentPage.root;
const lines = [];
function walk(shape) {
  if (shape.type === "text") {
    const y = Math.round(shape.y);
    if (y >= 700 && y <= 1100) {
      lines.push("y" + y + " w" + Math.round(shape.width) + "|" + esc(shape.characters || ""));
    }
  }
  if (shape.children) { for (const c of shape.children) { walk(c); } }
}
for (const b of P.children) { walk(b); }
lines.sort((a, b) => parseInt(a.slice(1), 10) - parseInt(b.slice(1), 10));
return { n: lines.length, body: lines.join("\\n") };
