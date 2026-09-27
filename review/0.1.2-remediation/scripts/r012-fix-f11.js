// 0.1.2 整改 · F11：Home 头部 1px 回位（6 板：3 态 × Light/Dark）
// 依据：P4 Reviewer F11「6 张 Home 板的头部区域墨迹包围盒由 fix-01 的 y=57 变为 P4 的 y=56」
// 动作：把 Home 头部 5 个对象整体下移 1px（保持内部相对关系不变）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const out = { fixed: [], errors: [], skipped: [] };
function esc(s) { return String(s == null ? "" : s); }
const HEADER = ["brand-bg", "🌿", "Bookkeeper", "记账，让生活更清晰", "chip-月份"];

const boards = P.children.filter(b => esc(b.name).indexOf("首页 Home · ") === 0);
for (const b of boards) {
  try {
    const moves = [];
    for (const k of (b.children || [])) {
      const nm = esc(k.name);
      if (HEADER.indexOf(nm) < 0) { continue; }
      const before = Math.round(k.y - b.y);
      k.y = k.y + 1;
      moves.push({ n: nm, before: before, after: Math.round(k.y - b.y) });
    }
    const chip = (b.children || []).find(k => esc(k.name) === "chip-月份");
    const chipKids = chip ? (chip.children || []).map(c => esc(c.name) + "@" + Math.round(c.x - b.x) + "," + Math.round(c.y - b.y)) : [];
    out.fixed.push({ board: esc(b.name), moves: moves, chipAbsoluteKids: chipKids });
  } catch (e) {
    out.errors.push(esc(b.name) + " :: " + String(e).slice(0, 200));
  }
}
out.boardCount = boards.length;
return out;
