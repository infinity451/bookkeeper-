// P4-C · Month Report 定点调整：去除预算管理语义（预算使用 / 进度条 / 支出-预算对），收紧版式
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const out = { boards: [], errors: [] };
const esc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "\\u" + ch.charCodeAt(0).toString(16).padStart(4, "0"));

for (const b of P.children.slice()) {
  if ((b.name || "").indexOf("月报 Month Report") !== 0) { continue; }
  const rec = { board: esc(b.name), removed: [], moved: [], resized: null };
  try {
    const card = b.children.find(c => c.name === "card-本月支出");
    if (card) {
      for (const c of card.children.slice()) {
        const n = c.name || "";
        const kill = n.indexOf("预算使用") === 0 || n.indexOf("¥ 3,520 / ¥ 8,000") === 0 || n === "progress-track" || n.indexOf("progress-fill") === 0;
        if (kill) { rec.removed.push(esc(n)); c.remove(); }
      }
      card.resize(350, 84);
      rec.resized = "card-本月支出 350x84";
    } else { rec.removed.push("card-本月支出 MISSING"); }
    const c2 = b.children.find(c => c.name === "card-支出分类");
    if (c2) { c2.y = b.y + 262; rec.moved.push("card-支出分类 y=262"); }
    const c3 = b.children.find(c => c.name === "card-近12个月趋势");
    if (c3) { c3.y = b.y + 564; rec.moved.push("card-近12个月趋势 y=564"); }
  } catch (e) { out.errors.push(esc(b.name) + " :: " + String(e).slice(0, 200)); }
  out.boards.push(rec);
}
return out;
