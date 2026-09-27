// 0.1.2 UI Sync · 修复批 1：
//  (a) 设置 Settings Light/Dark：删除「记账设置 · 默认支付方式」行上的多余右箭头
//      （Android：SettingRows.row(..., withChevron = false)，该行无 onClick → 不应绘制箭头）
//  (b) 账单导入 · 预览 Light/Dark：汇总卡改为 Android 0.1.2 结构（标题「导入汇总」+ 5 行「标签 / 值」）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const enc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "<" + ch.charCodeAt(0).toString(16).padStart(4, "0") + ">");
const out = { chevronRemoved: [], importCard: [], errors: [] };

// ---------- (a) 设置 Settings：删除 card-记账设置 内的右箭头 ----------
for (const b of P.children) {
  const bn = String(b.name || "");
  if (bn.indexOf("设置 Settings \u00b7 ") !== 0) { continue; }
  try {
    let removed = 0;
    const card = (b.children || []).find(c => String(c.name || "").indexOf("card-\u8bb0\u8d26\u8bbe\u7f6e") === 0);
    if (card) {
      for (const c of card.children.slice()) {
        if (String(c.name || "").indexOf("\u53f3\u7bad\u5934") >= 0) { c.remove(); removed++; }
      }
    }
    out.chevronRemoved.push(enc(bn).slice(0, 24) + "|removed=" + removed);
  } catch (e) { out.errors.push("settings " + enc(bn).slice(0, 20) + " :: " + String(e).slice(0, 160)); }
}

// ---------- (b) 账单导入 · 预览：汇总卡重构 ----------
const ROWS = [
  ["\u603b\u884c\u6570", "40"],
  ["\u652f\u51fa", "26 \u7b14\uff0c\u00a52,340"],
  ["\u6536\u5165", "14 \u7b14\uff0c\u00a55,000"],
  ["\u91cd\u590d\uff08\u5c06\u8df3\u8fc7\uff09", "5 \u7b14\uff0c\u00a5260"],
  ["\u5f85\u5206\u7c7b\uff08\u5c06\u5f52\u5165\u5176\u4ed6\uff09", "3 \u7b14"],
];
const CARD_H_BEFORE = 160, CARD_H_AFTER = 192, SHIFT = CARD_H_AFTER - CARD_H_BEFORE;
for (const b of P.children) {
  const bn = String(b.name || "");
  if (bn.indexOf("\u8d26\u5355\u5bfc\u5165 \u00b7 \u9884\u89c8") !== 0) { continue; }
  const theme = bn.indexOf("Dark") >= 0 ? "Dark" : "Light";
  const T = P5TH[theme];
  try {
    const card = (b.children || []).find(c => String(c.name || "").indexOf("card-\u9884\u89c8") === 0);
    if (!card) { out.errors.push("import " + enc(bn).slice(0, 20) + " :: card not found"); continue; }
    // 1) 删除旧的 5 行句子
    let removed = 0;
    for (const c of card.children.slice()) {
      if (c.type === "text") { c.remove(); removed++; }
    }
    // 2) 标题（16sp bold，与 UiSectionTitle 口径一致）
    mkText(card, "\u5bfc\u5165\u6c47\u603b", 18, 16, 16, 700, T.ink, false);
    // 3) 5 行「标签 12sp muted / 值 15sp bold ink 右对齐」
    let y = 48;
    for (const [label, value] of ROWS) {
      mkText(card, label, 18, y, 12, 400, T.muted, false);
      const v = mkText(card, value, 18, y - 2, 15, 700, T.ink, true);
      v.resize(314, 18);
      v.align = "right";
      y += 26;
    }
    // 4) 卡片高度 + 后续元素下移
    card.resize(350, CARD_H_AFTER);
    let moved = 0;
    for (const c of b.children.slice()) {
      if (c === card) { continue; }
      const ly = Math.round(c.y - b.y);
      if (ly >= 340) { c.y = c.y + SHIFT; moved++; }
    }
    out.importCard.push(enc(bn).slice(0, 24) + "|removed=" + removed + "|cardH=" + CARD_H_AFTER + "|moved=" + moved);
  } catch (e) { out.errors.push("import " + enc(bn).slice(0, 20) + " :: " + String(e).slice(0, 160)); }
}
return out;
