// P4 最后文档清理 · 仅修正 04 · Notes 中 1 处计数文本（77/77 → 78/78）
// 严格保护：仅当「目标子串恰好出现 1 次」时才写入；不触碰任何其它对象、组件、Token、设计板。
const _pgs = penpotUtils.getPages();
const np = _pgs.find(p => p.name.indexOf("Notes") >= 0) || _pgs[3];
await penpot.openPage(penpotUtils.getPageById(np.id));
const board = penpot.currentPage.root.children[0];
const OLD = "修正前 72/72 → 修正后 77/77";
const NEW = "修正前 72/72 → 修正后 78/78";
const out = { boardName: board.name, beforeBoardHeight: Math.round(board.height), hits: 0, changed: 0, oks: [], errors: [] };
const targets = [];
const walk = s => {
  if (s.type === "text" && (s.characters || "").indexOf(OLD) >= 0) {
    let n = 0, i = 0;
    while (true) { const k = s.characters.indexOf(OLD, i); if (k < 0) { break; } n++; i = k + OLD.length; }
    targets.push({ shape: s, occurrences: n, before: s.characters });
    out.hits += n;
  }
  if (s.children) { for (const c of s.children) { walk(c); } }
};
for (const c of board.children) { walk(c); }

if (targets.length !== 1 || out.hits !== 1) {
  out.errors.push("ABORT: expected exactly 1 target object / 1 occurrence, got objects=" + targets.length + " hits=" + out.hits);
  return out;
}

const t = targets[0];
out.before = t.before;
t.shape.characters = t.before.replace(OLD, NEW);
out.after = t.shape.characters;
out.changed = 1;
out.shapeName = t.shape.name || "(unnamed)";
out.afterBoardHeight = Math.round(board.height);

// 只读回验：全板扫描，确认旧串已归零、新串出现 1 次
let oldLeft = 0, newCount = 0, total = 0;
const recount = s => {
  if (s.type === "text") {
    total++;
    const c = s.characters || "";
    if (c.indexOf(OLD) >= 0) { oldLeft++; }
    if (c.indexOf(NEW) >= 0) { newCount++; }
  }
  if (s.children) { for (const x of s.children) { recount(x); } }
};
for (const c of board.children) { recount(c); }
out.verify = { textObjectsTotal: total, oldRemaining: oldLeft, newPresent: newCount };
out.oks.push("replaced 1 occurrence");
return out;
