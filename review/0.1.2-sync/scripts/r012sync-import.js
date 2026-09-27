// 0.1.2 UI Sync · 账单导入板文本导出（只读）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const enc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "<" + ch.charCodeAt(0).toString(16).padStart(4, "0") + ">");
const WANT = ["账单导入 \u00b7 \u9884\u89c8", "账单导入 \u00b7 \u6210\u529f"];
const out = [];
for (const b of P.children) {
  const bn = String(b.name || "");
  if (!WANT.some(w => bn.indexOf(w) === 0)) { continue; }
  const parts = [];
  (function walk(shape) {
    for (const c of (shape.children || [])) {
      if (c.type === "text") {
        parts.push(enc(String(c.characters || "")).slice(0, 200) + "@" + Math.round(c.x - b.x) + "," + Math.round(c.y - b.y) + "|" + Math.round(c.width) + "x" + Math.round(c.height));
      }
      walk(c);
    }
  })(b);
  out.push(enc(bn).slice(0, 26) + " :: " + parts.join(" ;; "));
}
return { boards: out.length, body: out.join("  ###  ") };
