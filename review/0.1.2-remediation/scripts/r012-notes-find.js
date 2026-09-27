// 0.1.2 整改 · K7：定位 `04 · Notes` 中「仍未确定的设计项」相关文本（只读，紧凑 + ASCII 转义）
const esc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "\\u" + ch.charCodeAt(0).toString(16).padStart(4, "0"));
const _pgs = penpotUtils.getPages();
const pg = _pgs.find(p => String(p.name).indexOf("Notes") >= 0);
await penpot.openPage(penpotUtils.getPageById(pg.id));
const P = penpot.currentPage.root;
const out = { page: esc(pg.name), hits: [], total: 0, errors: [] };
function walk(shape, depth) {
  if (shape.type === "text") {
    const t = String(shape.characters || "");
    out.total++;
    if (t.indexOf("未确定") >= 0 || t.indexOf("仍未确定") >= 0) {
      out.hits.push({ id: shape.id, y: Math.round(shape.y), name: esc(shape.name), len: t.length, text: esc(t) });
    }
  }
  if (shape.children) { for (const c of shape.children) { walk(c, depth + 1); } }
}
for (const b of P.children) { walk(b, 0); }
return out;
