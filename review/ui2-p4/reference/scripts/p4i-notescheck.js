// 只读：确认 04 · Notes 已追加 P4 记录
const _pgs = penpotUtils.getPages();
const np = _pgs.find(p => p.name.indexOf("Notes") >= 0) || _pgs[3];
await penpot.openPage(penpotUtils.getPageById(np.id));
const P = penpot.currentPage.root;
const esc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "\\u" + ch.charCodeAt(0).toString(16).padStart(4, "0"));
const board = P.children[0];
const texts = [];
const w = s => { if (s.type === "text") { texts.push({ y: Math.round(s.y - board.y), x: Math.round(s.x - board.x), t: s.characters || "" }); } if (s.children) { for (const c of s.children) { w(c); } } };
for (const c of board.children) { w(c); }
texts.sort((a, b) => (a.y - b.y) || (a.x - b.x));
const last = texts.slice(-28);
return {
  notesBoard: esc(board.name), boardH: Math.round(board.height), textCount: texts.length,
  hasP4Heading: texts.some(t => (t.t || "").indexOf("P4 · Home + Budget + Month Report") >= 0),
  tail: last.map(t => Math.round(t.y) + " | " + esc(t.t).slice(0, 90)),
};
