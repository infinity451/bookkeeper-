// 0.1.2 UI Sync · AI 记账 · 输入 板文本（只读，用于与 Android 结构比对）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const enc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "<" + ch.charCodeAt(0).toString(16).padStart(4, "0") + ">");
const out = [];
for (const b of P.children) {
  const bn = String(b.name || "");
  if (bn.indexOf("AI \u8bb0\u8d26 \u00b7 \u8f93\u5165") !== 0) { continue; }
  const parts = [];
  (function walk(shape) {
    for (const c of (shape.children || [])) {
      if (c.type === "text") {
        parts.push(enc(String(c.characters || "")).slice(0, 70) + "@" + Math.round(c.x - b.x) + "," + Math.round(c.y - b.y));
      } else if (String(c.name || "").indexOf("\u5bfc\u822a") === 0) {
        parts.push("[NAV@" + Math.round(c.x - b.x) + "," + Math.round(c.y - b.y) + " " + Math.round(c.width) + "x" + Math.round(c.height) + "]");
      }
      walk(c);
    }
  })(b);
  out.push(enc(bn).slice(0, 24) + " :: " + parts.sort((a, c2) => parseInt(a.split("@")[1]) - parseInt(c2.split("@")[1])).join(" ;; "));
}
return { boards: out.length, body: out.join("  ###  ") };
