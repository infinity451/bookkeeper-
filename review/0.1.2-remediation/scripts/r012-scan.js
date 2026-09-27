// 0.1.2 整改 · K6（画板坐标重叠）+ F11（Home 头部 1px）只读扫描
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const out = { page: penpot.currentPage.name, boards: [], overlaps: [], homeHeaders: [], errors: [] };

function esc(s) { return String(s == null ? "" : s); }
function snap(b) {
  return {
    id: b.id,
    name: esc(b.name),
    x: Math.round(b.x),
    y: Math.round(b.y),
    w: Math.round(b.width),
    h: Math.round(b.height),
  };
}
function inter(a, b) {
  const x = Math.min(a.x + a.w, b.x + b.w) - Math.max(a.x, b.x);
  const y = Math.min(a.y + a.h, b.y + b.h) - Math.max(a.y, b.y);
  return x > 0 && y > 0 ? { ox: Math.round(x), oy: Math.round(y) } : null;
}

const bs = P.children.map(snap).sort((a, b) => a.y - b.y || a.x - b.x);
out.boards = bs;
out.count = bs.length;
for (let i = 0; i < bs.length; i++) {
  for (let j = i + 1; j < bs.length; j++) {
    const ov = inter(bs[i], bs[j]);
    if (ov) {
      out.overlaps.push({ a: bs[i].name, ax: bs[i].x, ay: bs[i].y, b: bs[j].name, bx: bs[j].x, by: bs[j].y, ox: ov.ox, oy: ov.oy });
    }
  }
}
out.overlapCount = out.overlaps.length;

for (const b of P.children) {
  const nm = esc(b.name);
  if (nm.indexOf("首页 Home") < 0) { continue; }
  const kids = (b.children || [])
    .map(k => ({ n: esc(k.name), t: k.type, x: Math.round(k.x - b.x), y: Math.round(k.y - b.y), w: Math.round(k.width), h: Math.round(k.height) }))
    .sort((a, c) => a.y - c.y || a.x - c.x)
    .slice(0, 10);
  out.homeHeaders.push({ board: nm, x: Math.round(b.x), y: Math.round(b.y), top: kids });
}
return out;
