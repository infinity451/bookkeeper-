// P4 定点复核（只读）：月报残留「预算」文本定位 + Home/Budget 几何抽查
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const esc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "\\u" + ch.charCodeAt(0).toString(16).padStart(4, "0"));
const out = { reportBudgetHits: [], homeGeom: {}, budgetGeom: {}, homeRows: [] };

function walk(b, cb) {
  const rec = (s, path) => {
    cb(s, path);
    if (s.children) { for (const c of s.children) { rec(c, path + "/" + (s.name || "")); } }
  };
  for (const c of b.children) { rec(c, ""); }
}

const rl = P.children.find(c => (c.name || "").indexOf("月报 Month Report · Light") === 0);
if (rl) {
  walk(rl, (s, path) => {
    if (s.type === "text" && (s.characters || "").indexOf("预算") >= 0) {
      out.reportBudgetHits.push({ path: esc(path), name: esc(s.name || ""), txt: esc(s.characters || ""), xywh: [Math.round(s.x - rl.x), Math.round(s.y - rl.y), Math.round(s.width), Math.round(s.height)] });
    }
  });
  out.reportCards = rl.children.map(c => esc(c.name) + "@" + Math.round(c.y - rl.y) + " h=" + Math.round(c.height));
}
const hl = P.children.find(c => (c.name || "").indexOf("首页 Home · 默认 · Light") === 0);
if (hl) {
  out.homeBoardName = esc(hl.name);
  const hero = hl.children.find(c => (c.name || "").indexOf("hero-") === 0);
  const exp = hl.children.find(c => (c.name || "").indexOf("card-本月支出") === 0);
  const bud = hl.children.find(c => (c.name || "").indexOf("card-本月预算") === 0);
  const donut = exp ? exp.children.find(c => (c.name || "").indexOf("donut") === 0) : null;
  out.homeGeom = {
    hero: hero ? [Math.round(hero.x - hl.x), Math.round(hero.y - hl.y), Math.round(hero.width), Math.round(hero.height)] : null,
    heroTexts: hero ? hero.children.filter(c => c.type === "text").map(c => esc(c.characters)) : null,
    expenseCard: exp ? [Math.round(exp.width), Math.round(exp.height)] : null,
    donut: donut ? [Math.round(donut.x - exp.x), Math.round(donut.y - exp.y), Math.round(donut.width), Math.round(donut.height)] : null,
    budgetCard: bud ? [Math.round(bud.width), Math.round(bud.height)] : null,
    budgetBars: bud ? bud.children.filter(c => (c.name || "").indexOf("bar-") === 0).map(c => esc(c.name) + ":" + Math.round(c.width)) : null,
    topLevel: hl.children.map(c => esc(c.name) + "@" + Math.round(c.y - hl.y)),
  };
}
const bl = P.children.find(c => (c.name || "").indexOf("预算 Budget · Light") === 0);
if (bl) {
  out.budgetGeom = {
    hero: (function () { const h = bl.children.find(c => (c.name || "").indexOf("hero-") === 0); return h ? [Math.round(h.x - bl.x), Math.round(h.y - bl.y), Math.round(h.width), Math.round(h.height)] : null; })(),
    rows: bl.children.filter(c => (c.name || "").indexOf("cat-") === 0).map(c => ({ n: esc(c.name), xywh: [Math.round(c.x - bl.x), Math.round(c.y - bl.y), Math.round(c.width), Math.round(c.height)], bars: c.children.filter(x => (x.name || "").indexOf("bar-") === 0).map(x => esc(x.name) + ":" + Math.round(x.width)), ring: c.children.filter(x => (x.name || "").indexOf("ring-") === 0).map(x => esc(x.name) + ":" + Math.round(x.width)) })),
    bottom: bl.children.map(c => esc(c.name) + "@" + Math.round(c.y - bl.y) + " h=" + Math.round(c.height)),
  };
}
return out;
