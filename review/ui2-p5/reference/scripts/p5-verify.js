// P5 验收（只读）：32 板尺寸/裁切/对象数/越界/顶层重叠 + Light-Dark 逐对象对应 + P4 板未变检查
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById(_pgs.find(p => p.name.indexOf("Screens") >= 0).id));
const P = penpot.currentPage.root;
const esc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "\\u" + ch.charCodeAt(0).toString(16).padStart(4, "0"));
const out = { p5: [], pairs: [], p4Changed: [], totals: {} };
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
const p5Bs = P.children.filter(c => c.type === "board" && c.y >= 3000);
out.totals.p5Boards = p5Bs.length;
for (const b of p5Bs) {
  const rows = flat(b);
  const overflow = rows.filter(r => r.x < 0 || r.y < 0 || r.x + r.w > 391 || r.y + r.h > 785);
  const above = overflow.filter(r => r.y < 712);
  const top = b.children.map(c => ({ n: c.name || "", x: Math.round(c.x - b.x), y: Math.round(c.y - b.y), w: Math.round(c.width), h: Math.round(c.height) }));
  const ov = [];
  for (let i = 0; i < top.length; i++) for (let j = i + 1; j < top.length; j++) {
    const a = top[i], c = top[j];
    const ix = Math.max(0, Math.min(a.x + a.w, c.x + c.w) - Math.max(a.x, c.x));
    const iy = Math.max(0, Math.min(a.y + a.h, c.y + c.h) - Math.max(a.y, c.y));
    if (ix > 0 && iy > 0) { ov.push(esc(a.n) + " ∩ " + esc(c.n)); }
  }
  out.p5.push({ b: esc(b.name), wh: Math.round(b.width) + "x" + Math.round(b.height), clip: b.clipContent, objs: rows.length, overflow: overflow.length, overflowAbove: above.map(r => esc(r.n) + "@" + r.y), overlaps: ov.slice(0, 5) });
}
// Light / Dark 对应（按基名去掉 · Light/Dark ·）
const baseOf = n => n.replace(" · Light · 390×784", "||L").replace(" · Dark · 390×784", "||D");
const bases = {};
for (const b of p5Bs) { const k = baseOf(b.name).split("||")[0]; bases[k] = bases[k] || {}; bases[k][b.name.indexOf(" · Dark ·") > 0 ? "D" : "L"] = b; }
for (const k of Object.keys(bases)) {
  const L = bases[k].L, D = bases[k].D;
  if (!L || !D) { out.pairs.push({ pair: esc(k), skip: true }); continue; }
  const a = flat(L), b2 = flat(D), diffs = [];
  if (a.length !== b2.length) { diffs.push("count " + a.length + " vs " + b2.length); }
  for (let i = 0; i < Math.min(a.length, b2.length); i++) {
    const x = a[i], y = b2[i];
    if (x.t !== y.t) { diffs.push("[" + i + "] type"); continue; }
    if (x.n !== y.n) { diffs.push("[" + i + "] name " + esc(x.n) + " vs " + esc(y.n)); }
    if (x.x !== y.x || x.y !== y.y || x.w !== y.w || x.h !== y.h) { diffs.push("[" + i + "] geom"); }
    if (x.txt !== y.txt) { diffs.push("[" + i + "] text " + esc(x.txt) + " vs " + esc(y.txt)); }
  }
  out.pairs.push({ pair: esc(k), L: a.length, D: b2.length, diffCount: diffs.length, diffs: diffs.slice(0, 6) });
}
// P4 板（y<3000）数量与指纹，确认未被本轮改动
const p4 = P.children.filter(c => c.type === "board" && c.y < 3000);
out.totals.p4Boards = p4.length;
function fnv(arr) { let h = 0x811c9dc5; const s = arr.join("\u0001"); for (let i = 0; i < s.length; i++) { h = (h ^ s.charCodeAt(i)) * 16777619 >>> 0; } return ("00000000" + h.toString(16)).slice(-8); }
out.p4 = p4.map(c => esc(c.name) + " :: " + fnv(flat(c).filter(r => r.t).map(r => r.txt)));
return out;
