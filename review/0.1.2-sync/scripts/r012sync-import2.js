// 0.1.2 UI Sync · 账单导入 · 预览（Light/Dark）非文本对象结构（只读）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const enc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "<" + ch.charCodeAt(0).toString(16).padStart(4, "0") + ">");
const out = [];
for (const b of P.children) {
  const bn = String(b.name || "");
  if (bn.indexOf("账单导入 \u00b7 \u9884\u89c8") !== 0) { continue; }
  const parts = [];
  (function walk(shape, depth) {
    for (const c of (shape.children || [])) {
      if (c.type !== "text") {
        parts.push(enc(String(c.name || "")).slice(0, 20) + "@" + Math.round(c.x - b.x) + "," + Math.round(c.y - b.y) + "|" + Math.round(c.width) + "x" + Math.round(c.height) + "|" + c.type + "|d" + depth + "|in=" + enc(String(shape.name || "")).slice(0, 16));
      }
      walk(c, depth + 1);
    }
  })(b, 0);
  out.push(enc(bn).slice(0, 26) + " :: " + parts.join(" ;; "));
}
return { boards: out.length, body: out.join("  ###  ") };
