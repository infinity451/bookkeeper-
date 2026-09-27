// 只读+调整：把 Notes 画板高度扩展到覆盖最新追加内容（内容不改）
const _pgs = penpotUtils.getPages();
const np = _pgs.find(p => p.name.indexOf("Notes") >= 0) || _pgs[3];
await penpot.openPage(penpotUtils.getPageById(np.id));
const board = penpot.currentPage.root.children[0];
const before = Math.round(board.height);
let maxBottom = 0;
const w = s => {
  if (s.type === "text") { maxBottom = Math.max(maxBottom, s.y + s.height); }
  if (s.children) { for (const c of s.children) { w(c); } }
};
for (const c of board.children) { w(c); }
const target = Math.ceil(maxBottom - board.y + 60);
if (target > before) { board.resize(Math.round(board.width), target); }
return { before: before, maxBottom: Math.round(maxBottom - board.y), after: Math.round(board.height), resized: target > before };
