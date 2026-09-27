// P4 Closure Fix · F2 + F3：仅改 Budget 板 3 个文本对象/板（专项预算→分类预算；已用→已支出；剩余→还能花）
// 严格保护：逐板逐项要求「恰好命中 1 个对象」，否则该板整体中止并把错误纳入结果；不触碰其它板。
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById(_pgs.find(p => p.name.indexOf("Screens") >= 0).id));
const P = penpot.currentPage.root;
const esc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "\\u" + ch.charCodeAt(0).toString(16).padStart(4, "0"));

const BOARDS = ["预算 Budget · Light · 390×784", "预算 Budget · Dark · 390×784"];
const RULES = [
  { find: "专项预算", repl: "分类预算", scope: "board" },
  { find: "已用", repl: "已支出", scope: "hero" },
  { find: "剩余", repl: "还能花", scope: "hero" },
];
const out = { boards: [], errors: [] };

for (const bn of BOARDS) {
  const b = P.children.find(c => c.name === bn);
  const rec = { board: esc(bn), ok: false, changes: [], precheck: {} };
  if (!b) { rec.error = "BOARD NOT FOUND"; out.boards.push(rec); continue; }
  // 注意：插件 API 每次访问 children 可能返回新的代理对象，不能用 === 比较，改用名称判定
  const heroNames = b.children.filter(c => (c.name || "").indexOf("hero-") === 0).map(c => c.name);
  rec.heroName = heroNames.length === 1 ? esc(heroNames[0]) : "UNEXPECTED(" + heroNames.length + ")";
  if (heroNames.length !== 1) { rec.error = "ABORT: hero board not uniquely identified"; out.boards.push(rec); continue; }
  const heroName = heroNames[0];
  const collect = (s, isHero, acc) => {
    if (s.type === "text") { acc.push({ s: s, isHero: isHero }); }
    if (s.children) { for (const c of s.children) { collect(c, isHero, acc); } }
  };
  const texts = [];
  for (const c of b.children) { collect(c, (c.name || "") === heroName, texts); }

  const plan = [];
  let dup = false;
  for (const r of RULES) {
    const hits = texts.filter(t => (t.s.characters || "") === r.find && (r.scope === "board" || t.isHero));
    rec.precheck[r.find + "→" + r.repl] = hits.length;
    if (hits.length !== 1) { dup = true; }
    else { plan.push({ shape: hits[0].s, from: r.find, to: r.repl }); }
  }
  if (dup) { rec.error = "ABORT: hit counts != 1 (see precheck)"; out.boards.push(rec); continue; }

  for (const p of plan) {
    const before = p.shape.characters;
    p.shape.characters = p.to;
    rec.changes.push({ from: esc(before), to: esc(p.shape.characters), x: Math.round(p.shape.x), y: Math.round(p.shape.y), w: Math.round(p.shape.width), h: Math.round(p.shape.height) });
  }

  // 回验：全板扫描 3 个旧串应为 0、3 个新串各 1
  const after = [];
  const collect2 = s => { if (s.type === "text") { after.push(s.characters || ""); } if (s.children) { for (const c of s.children) { collect2(c); } } };
  for (const c of b.children) { collect2(c); }
  rec.verify = {};
  for (const r of RULES) {
    rec.verify["old:" + r.find] = after.filter(t => t === r.find).length;
    rec.verify["new:" + r.repl] = after.filter(t => t === r.to || t === r.repl).length;
  }
  rec.textObjects = after.length;
  rec.ok = true;
  out.boards.push(rec);
}
return out;
