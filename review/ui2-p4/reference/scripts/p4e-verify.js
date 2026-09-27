// P4 验收扫描（只读）：结构 / 几何 / Light-Dark 对应 / Canonical / F1-F2 落实
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const esc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "\\u" + ch.charCodeAt(0).toString(16).padStart(4, "0"));
const out = { boards: [], pairs: [], scan: {}, budgetStyle: {}, homeChecks: {}, reportChecks: {} };

const NAMES = {
  home: ["首页 Home · 默认", "首页 Home · 部分关闭", "首页 Home · 全部关闭"],
  budget: ["预算 Budget"],
  report: ["月报 Month Report"],
};
function find(n) { return P.children.find(c => c.name === n); }
function flat(b) {
  const acc = [];
  const w = (s, d) => {
    acc.push({ d: d, t: s.type, n: s.name || "", x: Math.round(s.x - b.x), y: Math.round(s.y - b.y), w: Math.round(s.width), h: Math.round(s.height), txt: s.type === "text" ? (s.characters || "") : "" });
    if (s.children) { for (const c of s.children) { w(c, d + 1); } }
  };
  for (const c of b.children) { w(c, 1); }
  acc.sort((a, z) => (a.y - z.y) || (a.x - z.x) || (a.d - z.d));
  return acc;
}
// 1) 板级：尺寸 + 文本汇总 + 越界（Home 默认 允许最近流水低于视口）
const allText = { budget: [], report: [], home: [] };
for (const grp of Object.keys(NAMES)) {
  for (const base of NAMES[grp]) {
    for (const th of ["Light", "Dark"]) {
      const name = base + " · " + th + " · 390×784";
      const b = find(name);
      if (!b) { out.boards.push({ board: esc(name), missing: true }); continue; }
      const rows = flat(b);
      const texts = rows.filter(r => r.t).map(r => r.txt);
      allText[grp] = allText[grp].concat(texts);
      const overflow = rows.filter(r => r.x < 0 || r.y < 0 || r.x + r.w > 391 || r.y + r.h > 785);
      const overflowAboveFold = overflow.filter(r => r.y < 712);
      // 同级重叠（仅顶层子对象之间）
      const top = b.children.map(c => ({ n: c.name || "", x: Math.round(c.x - b.x), y: Math.round(c.y - b.y), w: Math.round(c.width), h: Math.round(c.height) }));
      const overlaps = [];
      for (let i = 0; i < top.length; i++) {
        for (let j = i + 1; j < top.length; j++) {
          const a = top[i], c = top[j];
          const ix = Math.max(0, Math.min(a.x + a.w, c.x + c.w) - Math.max(a.x, c.x));
          const iy = Math.max(0, Math.min(a.y + a.h, c.y + c.h) - Math.max(a.y, c.y));
          if (ix > 0 && iy > 0) {
            const nav = (a.n.indexOf("导航") >= 0 || c.n.indexOf("导航") >= 0);
            if (!nav) { overlaps.push(esc(a.n) + " ∩ " + esc(c.n)); }
          }
        }
      }
      out.boards.push({ board: esc(name), size: Math.round(b.width) + "x" + Math.round(b.height), clip: b.clipContent, objects: rows.length, overflow: overflow.length, overflowAboveFold: overflowAboveFold.map(r => esc(r.n) + "@" + r.y), overlaps: overlaps.slice(0, 6) });
    }
  }
}
// 2) Light / Dark 结构一致性
for (const grp of Object.keys(NAMES)) {
  for (const base of NAMES[grp]) {
    const L = find(base + " · Light · 390×784"), D = find(base + " · Dark · 390×784");
    if (!L || !D) { out.pairs.push({ pair: esc(base), skip: true }); continue; }
    const a = flat(L), b = flat(D);
    const diffs = [];
    if (a.length !== b.length) { diffs.push("count " + a.length + " vs " + b.length); }
    for (let i = 0; i < Math.min(a.length, b.length); i++) {
      const x = a[i], y = b[i];
      if (x.t !== y.t) { diffs.push("[" + i + "] type"); continue; }
      if (x.n !== y.n) { diffs.push("[" + i + "] name " + esc(x.n) + " vs " + esc(y.n)); }
      if (x.x !== y.x || x.y !== y.y || x.w !== y.w || x.h !== y.h) { diffs.push("[" + i + "] geom " + x.x + "," + x.y + "," + x.w + "," + x.h + " vs " + y.x + "," + y.y + "," + y.w + "," + y.h); }
      if (x.txt !== y.txt) { diffs.push("[" + i + "] text " + esc(x.txt) + " vs " + esc(y.txt)); }
    }
    out.pairs.push({ pair: esc(base), light: a.length, dark: b.length, diffCount: diffs.length, diffs: diffs.slice(0, 10) });
  }
}
// 3) 关键文本扫描
function countAll(grp, needle) { return allText[grp].filter(t => (t || "").indexOf(needle) >= 0).length; }
out.scan = {
  budget: {
    has8000: countAll("budget", "8,000"), has3520: countAll("budget", "3,520"), has4480: countAll("budget", "4,480"),
    has44: countAll("budget", "44%"), has53: countAll("budget", "53%"), has100: countAll("budget", "100%"),
    unset: countAll("budget", "未设置"), addBudget: countAll("budget", "添加预算"),
    adviceBtn: countAll("budget", "生成调整建议"), privacy: countAll("budget", "建议只发送当月聚合预算摘要"),
    saveTotal: countAll("budget", "保存总预算"), saveCat: countAll("budget", "保存分类预算"),
    oldFakeAdvice: countAll("budget", "较上月增加"),
  },
  home: {
    has12480: countAll("home", "12,480"), has3520: countAll("home", "3,520"), has8000: countAll("home", "8,000"), has4480: countAll("home", "4,480"),
    has44: countAll("home", "44%"), dupHeroExpense: countAll("home", "预算剩余"), adjust: countAll("home", "调整余额"),
    cats1197: countAll("home", "1,197"), cats528: countAll("home", "528"), cats492: countAll("home", "492"), cats316: countAll("home", "316"), cats987: countAll("home", "987"),
    recentRows: Math.max(...["首页 Home · 默认", "首页 Home · 部分关闭"].map(() => 0)) + countAll("home", "瑞幸咖啡"),
    search: countAll("home", "搜索"),
  },
  report: {
    has3520: countAll("report", "3,520"), has1197: countAll("report", "1,197"), has987: countAll("report", "987"),
    budgetWord: countAll("report", "预算"), incomeTab: countAll("report", "收入"), overview: countAll("report", "总览"),
    trend: countAll("report", "近12个月趋势"), donutCenter: countAll("report", "总支出"),
  },
};
// 4) Budget F1：按钮样式实测
const bl = find("预算 Budget · Light · 390×784"), bd = find("预算 Budget · Dark · 390×784");
function btnInfo(b, label) {
  if (!b) { return { err: "no board" }; }
  const card = b.children.find(c => c.name === "card-AI预算建议");
  if (!card) { return { err: "no card" }; }
  const btn = card.children.find(c => (c.name || "").indexOf("btn-生成调整建议") === 0);
  const t = btn ? btn.children.find(c => c.type === "text") : null;
  const fills = btn && btn.fills && btn.fills.length ? btn.fills[0].fillColor : null;
  return {
    label: label, cardFill: card.fills && card.fills.length ? card.fills[0].fillColor : null,
    btnFill: fills, btnRadius: btn ? btn.borderRadius : null, btnXYWH: btn ? [Math.round(btn.x - card.x), Math.round(btn.y - card.y), Math.round(btn.width), Math.round(btn.height)] : null,
    btnText: t ? t.characters : null, btnFontSize: t ? t.fontSize : null, btnFontWeight: t ? t.fontWeight : null, btnTextFill: t && t.fills && t.fills.length ? t.fills[0].fillColor : null,
    cardChildren: card.children.map(c => esc(c.name)).join(" | "),
  };
}
out.budgetStyle = { light: btnInfo(bl, "Light"), dark: btnInfo(bd, "Dark") };
// 5) 几何抽查：Home 区块与 Budget 进度条
function geomOf(b, path) { let cur = b; for (const p of path.split("/")) { cur = cur && cur.children ? cur.children.find(c => (c.name || "") === p) : null; } return cur ? { name: esc(cur.name), xywh: [Math.round(cur.x), Math.round(cur.y), Math.round(cur.width), Math.round(cur.height)] } : null; }
const hl = find("首页 Home · 默认 · Light");
out.homeChecks = {
  donut: hl ? (function () { const c = hl.children.find(x => x.name === "card-本月支出"); const d = c ? c.children.find(x => (x.name || "").indexOf("donut") === 0) : null; return d ? [Math.round(d.x - c.x), Math.round(d.y - c.y), Math.round(d.width), Math.round(d.height)] : null; })() : null,
  heroHeight: hl ? (function () { const h = hl.children.find(x => x.name === "hero-余额"); return h ? Math.round(h.height) : null; })() : null,
  budgetCard: hl ? (function () { const c = hl.children.find(x => x.name === "card-本月预算"); if (!c) { return null; } const bars = c.children.filter(x => (x.name || "").indexOf("bar-") === 0).map(x => esc(x.name) + ":" + Math.round(x.width)); return { h: Math.round(c.height), bars: bars }; })() : null,
};
const bgl = find("预算 Budget · Light · 390×784");
out.budgetGeom = bgl ? (function () {
  const hero = bgl.children.find(c => c.name === "hero-本月总预算");
  const rows = bgl.children.filter(c => (c.name || "").indexOf("cat-") === 0).map(c => ({ n: esc(c.name), xywh: [Math.round(c.x), Math.round(c.y), Math.round(c.width), Math.round(c.height)], bars: c.children.filter(x => (x.name || "").indexOf("bar-") === 0).map(x => esc(x.name) + ":" + Math.round(x.width)) }));
  return { hero: hero ? [Math.round(hero.x), Math.round(hero.y), Math.round(hero.width), Math.round(hero.height)] : null, rows: rows };
})() : null;
return out;
