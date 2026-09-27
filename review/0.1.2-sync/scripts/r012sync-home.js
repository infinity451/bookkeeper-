// 0.1.2 UI Sync · Home 默认 板：本月支出 / 本月预算 卡内文本（只读，Light/Dark 对照）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const enc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "<" + ch.charCodeAt(0).toString(16).padStart(4, "0") + ">");
const out = [];
for (const b of P.children) {
  const bn = String(b.name || "");
  if (bn.indexOf("\u9996\u9875 Home \u00b7 \u9ed8\u8ba4") !== 0) { continue; }
  const parts = [];
  for (const card of (b.children || [])) {
    const cn = String(card.name || "");
    if (cn.indexOf("card-\u672c\u6708\u652f\u51fa") !== 0 && cn.indexOf("card-\u672c\u6708\u9884\u7b97") !== 0) { continue; }
    const txts = [];
    (function walk(s2) {
      for (const c of (s2.children || [])) {
        if (c.type === "text") { txts.push(enc(String(c.characters || "")).slice(0, 34)); }
        walk(c);
      }
    })(card);
    parts.push(enc(cn).slice(0, 16) + "{ " + txts.sort().join(" | ") + " }");
  }
  out.push(enc(bn).slice(0, 24) + " :: " + parts.join(" ;; "));
}
return { boards: out.length, body: out.join("  ###  ") };
