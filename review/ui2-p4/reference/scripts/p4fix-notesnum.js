// P4 Review Fix 01 · 修正 Notes 追加段中的完整性校验计数表述（仅改动 1 个文本对象，不动设计板）
const _pgs = penpotUtils.getPages();
const np = _pgs.find(p => p.name.indexOf("Notes") >= 0) || _pgs[3];
await penpot.openPage(penpotUtils.getPageById(np.id));
const board = penpot.currentPage.root.children[0];
const out = { replaced: null, before: null, after: null, errors: [] };
const OLD = "逐文件 SHA-256（72/72）完整性校验**不变**";
const NEW = "逐文件 SHA-256 完整性校验（修正前 72/72 → 修正后 77/77）继续成立";
const walk = s => {
  if (s.type === "text" && (s.characters || "").indexOf(OLD) >= 0) {
    out.before = s.characters;
    s.characters = s.characters.replace(OLD, NEW);
    out.after = s.characters;
    out.replaced = s.name || "text";
  }
  if (s.children) { for (const c of s.children) { walk(c); } }
};
for (const c of board.children) { walk(c); }
return out;
