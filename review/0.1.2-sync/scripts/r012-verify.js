// 0.1.2 整改 · 复核脚本（F8 基线补强）：全板尺寸 / clipContent / 负坐标 / 越界 / 两两重叠 / 文本指纹
// 分三段运行（避免单次响应过大被传输层截断）：A → y<2700；B → 2700<=y<5500；C → y>=5500
const PHASE = "C";
const RANGE = { A: [-1e9, 2700], B: [2700, 5500], C: [5500, 1e9] };
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const enc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "<" + ch.charCodeAt(0).toString(16).padStart(4, "0") + ">");
function fnv(str) {
  let h1 = 0x811c9dc5, h2 = 0x01000193;
  for (let i = 0; i < str.length; i++) {
    h1 = (h1 ^ str.charCodeAt(i)) * 16777619 >>> 0;
    h2 = (h2 + str.charCodeAt(i) * (i + 1)) >>> 0;
  }
  return ("00000000" + h1.toString(16)).slice(-8) + ("00000000" + h2.toString(16)).slice(-8);
}
function allTexts(shape, acc) {
  if (shape.type === "text") { acc.push(String(shape.characters || "")); }
  if (shape.children) { for (const c of shape.children) { allTexts(c, acc); } }
  return acc;
}
function countAll(shape) {
  let n = 1;
  if (shape.children) { for (const c of shape.children) { n += countAll(c); } }
  return n;
}
function inter(a, b) {
  const ox = Math.min(a.x + a.w, b.x + b.w) - Math.max(a.x, b.x);
  const oy = Math.min(a.y + a.h, b.y + b.h) - Math.max(a.y, b.y);
  return (ox > 1 && oy > 1) ? Math.round(ox) + "x" + Math.round(oy) : null;
}
const boards = P.children.slice();
const sel = boards.filter(b => b.y >= RANGE[PHASE][0] && b.y < RANGE[PHASE][1]);
const lines = [];
const overlaps = [];
for (const b of sel) {
  const w = Math.round(b.width), h = Math.round(b.height);
  const texts = allTexts(b, []);
  const fp = fnv(texts.join("\u0001"));
  let neg = 0, over = 0;
  (function scan(shape, px, py) {
    for (const c of (shape.children || [])) {
      const cx = c.x - b.x, cy = c.y - b.y;
      if (cx < 0 || cy < 0) { neg++; }
      if (cx + c.width > w + 0.5 || cy + c.height > h + 0.5) { over++; }
      scan(c, cx, cy);
    }
  })(b, 0, 0);
  lines.push(
    enc(b.name) + "|" + w + "x" + h + "|clip=" + (b.clipContent ? 1 : 0) +
    "|objs=" + countAll(b) + "|texts=" + texts.length + "|neg=" + neg + "|over=" + over + "|fp=" + fp
  );
}
for (let i = 0; i < boards.length; i++) {
  for (let j = i + 1; j < boards.length; j++) {
    const a = boards[i], b = boards[j];
    const hit = inter(
      { x: a.x, y: a.y, w: a.width, h: a.height },
      { x: b.x, y: b.y, w: b.width, h: b.height },
    );
    if (hit) { overlaps.push(enc(a.name) + " ∩ " + enc(b.name) + " =" + hit); }
  }
}
return {
  phase: PHASE,
  count: sel.length,
  totalBoards: boards.length,
  boardLines: lines.join(" ;; "),
  overlapCount: overlaps.length,
  overlaps: overlaps.slice(0, 8).join(" | "),
};
