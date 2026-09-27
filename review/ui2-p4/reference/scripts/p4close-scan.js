// P4 Closure Fix · 只读侦察：Budget 板目标文本 + Notes 计数现状
const _pgs = penpotUtils.getPages();
const esc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "\\u" + ch.charCodeAt(0).toString(16).padStart(4, "0"));

// 1) Screens 页：Budget 板的目标文本
await penpot.openPage(penpotUtils.getPageById(_pgs.find(p => p.name.indexOf("Screens") >= 0).id));
const P = penpot.currentPage.root;
const out = { budget: [], notes: {} };
for (const bn of ["预算 Budget · Light · 390×784", "预算 Budget · Dark · 390×784"]) {
  const b = P.children.find(c => c.name === bn);
  if (!b) { out.budget.push({ board: esc(bn), missing: true }); continue; }
  const hits = [];
  const walk = (s, path) => {
    if (s.type === "text") {
      const t = s.characters || "";
      if (t === "专项预算" || t === "已用" || t === "剩余" || t === "使用率" || t.indexOf("专项") >= 0 || /^(已用|已支出|剩余|还能花)$/.test(t)) {
        hits.push({ path: esc(path), name: esc(s.name || ""), text: esc(t), xywh: [Math.round(s.x - b.x), Math.round(s.y - b.y), Math.round(s.width), Math.round(s.height)], fontSize: s.fontSize, weight: s.fontWeight });
      }
    }
    if (s.children) { for (const c of s.children) { walk(c, path + "/" + (s.name || "")); } }
  };
  for (const c of b.children) { walk(c, ""); }
  out.budget.push({ board: esc(bn), hits: hits });
}

// 2) Notes 页：77/77 与 78/78 计数
const np = _pgs.find(p => p.name.indexOf("Notes") >= 0) || _pgs[3];
await penpot.openPage(penpotUtils.getPageById(np.id));
const nb = penpot.currentPage.root.children[0];
let old77 = 0, new78 = 0, total = 0, samples = [];
const nw = s => {
  if (s.type === "text") {
    total++;
    const c = s.characters || "";
    if (c.indexOf("修正后 77/77") >= 0) { old77++; samples.push("OLD77: " + esc(c).slice(0, 120)); }
    if (c.indexOf("修正后 78/78") >= 0) { new78++; }
  }
  if (s.children) { for (const x of s.children) { nw(x); } }
};
for (const c of nb.children) { nw(c); }
out.notes = { board: esc(nb.name), height: Math.round(nb.height), textObjects: total, old77: old77, new78: new78, samples: samples };
return out;
