// 0.1.2 UI Sync · 只读扫描（分段运行以规避响应截断）：MODE = "amount" | "chevron" | "nav"
const MODE = "chevron";
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const enc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "<" + ch.charCodeAt(0).toString(16).padStart(4, "0") + ">");
const flags = [], chevrons = [], nav = [];
const NAVPREFIX = ["首页 Home", "月报 Month Report", "流水 Ledger", "我的 My", "AI 记账 · 输入", "预算 Budget · Light", "预算 Budget · Dark"];
const AMOUNT_BAD = [
  /\u00a5[\d,]+\.00/,      // ¥1,000.00（整数不应带 .00）
  /\u00a5-\d/,             // ¥-520
  /[+\-]\u00a5/,           // -¥28 / +¥800（缺空格）
  /\u00a5\d{4,}/,          // ¥3520（缺千分位）
  /\u00a5[\d,]+\.\d(?!\d)/,// ¥6.5（非两位小数）
];
function texts(shape, acc) {
  if (shape.type === "text") { acc.push(String(shape.characters || "")); }
  if (shape.children) { for (const c of shape.children) { texts(c, acc); } }
  return acc;
}
for (const b of P.children) {
  const bn = String(b.name || "");
  const list = texts(b, []);
  for (const t of list) {
    for (const re of AMOUNT_BAD) {
      if (re.test(t)) { flags.push(enc(bn) + " :: " + enc(t.slice(0, 48))); break; }
    }
  }
  (function walk(shape) {
    for (const c of (shape.children || [])) {
      const n = String(c.name || "");
      if (n.indexOf("右箭头") >= 0 || n.toLowerCase().indexOf("chevron") >= 0) {
        chevrons.push(enc(bn) + "|" + enc(n.slice(0, 18)) + "@" + Math.round(c.x - b.x) + "," + Math.round(c.y - b.y));
      }
      walk(c);
    }
  })(b);
  if (NAVPREFIX.some(p => bn.indexOf(p) === 0)) {
    const navObj = (b.children || []).find(c => String(c.name || "").indexOf("导航") === 0);
    nav.push(enc(bn) + "|nav=" + (navObj ? 1 : 0) + (navObj ? "|y=" + Math.round(navObj.y - b.y) + "|h=" + Math.round(navObj.height) : ""));
  }
}
if (MODE === "amount") {
  return { mode: MODE, flagCount: flags.length, flags: flags.slice(0, 30).join(" ;; ") };
}
if (MODE === "chevron") {
  const by = {};
  for (const c of chevrons) { const k = c.split("|")[0]; by[k] = (by[k] || 0) + 1; }
  const byBoard = Object.keys(by).sort().map(k => k + "|" + by[k]).join(" ;; ");
  return { mode: MODE, chevronCount: chevrons.length, byBoard: byBoard, chevrons: chevrons.slice(0, 12).join(" ;; ") };
}
return { mode: MODE, navCount: nav.length, nav: nav.join(" ;; ") };
