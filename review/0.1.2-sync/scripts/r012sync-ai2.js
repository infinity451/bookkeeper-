// 0.1.2 UI Sync · AI 记账 板底部三入口 + 按钮对象（只读）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const enc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "<" + ch.charCodeAt(0).toString(16).padStart(4, "0") + ">");
const WANT = ["AI \u8bb0\u8d26 \u00b7 \u8f93\u5165", "AI \u8bb0\u8d26 \u00b7 \u89c4\u5219\u547d\u4e2d"];
const out = [];
for (const b of P.children) {
  const bn = String(b.name || "");
  if (!WANT.some(w => bn.indexOf(w) === 0)) { continue; }
  const parts = [];
  for (const c of (b.children || [])) {
    if (c.type === "text") { continue; }
    const kids = (c.children || []).filter(k => k.type === "text").map(k => enc(String(k.characters || "")).slice(0, 16)).join("/");
    parts.push(enc(String(c.name || "")).slice(0, 22) + "@" + Math.round(c.x - b.x) + "," + Math.round(c.y - b.y) + "|" + Math.round(c.width) + "x" + Math.round(c.height) + "|" + c.type + (kids ? "|txt=" + kids : ""));
  }
  out.push(enc(bn).slice(0, 24) + " :: " + parts.join(" ;; "));
}
return { boards: out.length, body: out.join("  ###  ") };
