// 只读：导出 04 · Notes 中「P4 Review Fix 01」追加段的全文（用于留证）
const _pgs = penpotUtils.getPages();
const np = _pgs.find(p => p.name.indexOf("Notes") >= 0) || _pgs[3];
await penpot.openPage(penpotUtils.getPageById(np.id));
const board = penpot.currentPage.root.children[0];
const rows = [];
const w = s => { if (s.type === "text") { rows.push({ y: Math.round(s.y - board.y), x: Math.round(s.x - board.x), txt: s.characters || "" }); } if (s.children) { for (const c of s.children) { w(c); } } };
for (const c of board.children) { w(c); }
rows.sort((a, b) => (a.y - b.y) || (a.x - b.x));
const tail = rows.filter(r => r.y >= 7700);
return {
  notesBoard: board.name,
  boardHeight: Math.round(board.height),
  totalTextObjects: rows.length,
  tailStartY: tail.length ? tail[0].y : null,
  tailCount: tail.length,
  texts: tail.map(r => r.txt),
};
