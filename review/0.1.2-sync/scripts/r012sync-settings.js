// 0.1.2 UI Sync · 设置 Settings 板结构（行 + Chevron）只读导出
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const enc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "<" + ch.charCodeAt(0).toString(16).padStart(4, "0") + ">");
const rows = [];
for (const b of P.children) {
  const bn = String(b.name || "");
  if (bn.indexOf("设置 Settings · ") !== 0) { continue; }
  (function walk(shape, path) {
    for (const c of (shape.children || [])) {
      const n = String(c.name || "");
      const isRow = n.indexOf("row") === 0 || n.indexOf("Row") >= 0 || n.indexOf("设置") >= 0;
      const isChev = n.indexOf("右箭头") >= 0;
      if (isChev || (isRow && Math.round(c.y - b.y) < 480)) {
        rows.push(enc(bn).slice(0, 22) + "|" + enc(n).slice(0, 26) + "@" + Math.round(c.x - b.x) + "," + Math.round(c.y - b.y) + "|" + c.type + "|pid=" + enc(String(shape.name || "")).slice(0, 14));
      }
      walk(c, path + "/" + n);
    }
  })(b, "");
}
return { n: rows.length, rows: rows.join(" ;; ") };
