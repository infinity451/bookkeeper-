// P4-B · Budget 重建（Light / Dark 同构一次生成）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const out = { built: [], errors: [] };

const TH = {
  Light: { bg: "#F5F6F3", surface: "#FFFFFF", ink: "#1F2328", muted: "#6B7280", field: "#F1F3EF",
    primary: "#1F7A54", onPrimary: "#FFFFFF", sec: "#EDF1EE", catBg: "#DBEFE2", catInk: "#0F3320",
    tileGreen: "#E3F6EC", tilePurple: "#F1E9FD", outline: "#E3E7E3" },
  Dark: { bg: "#121417", surface: "#1A1D1B", ink: "#E8EAED", muted: "#A6ADB4", field: "#22261F",
    primary: "#8FD6AE", onPrimary: "#0B1F14", sec: "#262B28", catBg: "#1C3126", catInk: "#CFEBD9",
    tileGreen: "#1E3A2C", tilePurple: "#2C2140", outline: "#333A36" },
};

function ringSVG(size, r, w, ratio, color, track) {
  const C = 2 * Math.PI * r, len = C * ratio;
  return '<svg xmlns="http://www.w3.org/2000/svg" width="' + size + '" height="' + size + '" viewBox="0 0 ' + size + ' ' + size + '">' +
    '<g transform="rotate(-90 ' + size / 2 + ' ' + size / 2 + ')">' +
    '<circle cx="' + size / 2 + '" cy="' + size / 2 + '" r="' + r + '" fill="none" stroke="' + track + '" stroke-width="' + w + '"/>' +
    '<circle cx="' + size / 2 + '" cy="' + size / 2 + '" r="' + r + '" fill="none" stroke="' + color + '" stroke-width="' + w + '" stroke-linecap="round" stroke-dasharray="' + len.toFixed(2) + ' ' + (C - len).toFixed(2) + '"/>' +
    '</g></svg>';
}
function attachSVG(host, size, svg, lx, ly, name) {
  const wrap = penpot.createBoard();
  wrap.name = name;
  wrap.fills = [];
  wrap.clipContent = false;
  wrap.resize(size, size);
  const g = penpot.createShapeFromSvg(svg);
  wrap.appendChild(g);
  g.x = wrap.x; g.y = wrap.y;
  host.appendChild(wrap);
  wrap.x = host.x + lx; wrap.y = host.y + ly;
  return wrap;
}
function centerText(parent, str, lx, ly, size, weight, color, w, h, latin) {
  const t = mkText(parent, str, lx, ly, size, weight, color, latin);
  t.resize(w, h || 16); t.align = "center";
  return t;
}
function rightText(parent, str, lx, ly, size, weight, color, w, latin) {
  const t = mkText(parent, str, lx, ly, size, weight, color, latin);
  t.resize(w, 15); t.align = "right";
  return t;
}

function catRow(b, theme, T, y, cfg) {
  const c = mkBoard(b, 20, y, 350, 72, T.surface, 18, "cat-" + cfg.name);
  mkRect(c, 14, 16, 40, 40, cfg.tile, 12, "tile");
  mkInstance(cfg.icon, c, 23, 25, theme);
  const g = findDesc(c, cfg.icon.split("/")[1]);
  if (g) { setTreeColor(g, T.primary); }
  mkText(c, cfg.name, 66, 10, 13, 700, T.ink, false);
  mkText(c, cfg.amounts, 66, 30, 11, 400, T.muted, false);
  attachSVG(c, 40, ringSVG(40, 15, 6, cfg.ratio, T.primary, T.sec), 284, 16, "ring-" + cfg.pct);
  centerText(c, cfg.pct + "%", 284, 28, 9, 700, T.ink, 40, 14, false);
  mkRect(c, 66, 56, 256, 8, T.sec, 4, "bar-" + cfg.name + "-track");
  mkRect(c, 66, 56, Math.round(256 * cfg.ratio), 8, T.primary, 4, "bar-" + cfg.name + " " + cfg.pct + "%");
}
function setCard(b, theme, T, y) {
  // Android 真实结构为「通栏输入 + 通栏主按钮」；受 390×784 视口限制，本轮采用紧凑同行排布（已在 Notes 登记）
  const c = mkBoard(b, 20, y, 350, 120, T.surface, 18, "card-预算设置");
  mkRect(c, 18, 14, 206, 44, T.field, 12, "field-总预算");
  mkText(c, "总预算（元，最多两位小数）", 30, 28, 11, 400, T.muted, false);
  const bt = mkBoard(c, 232, 14, 100, 44, T.primary, 14, "btn-保存总预算");
  centerText(bt, "保存总预算", 0, 14, 13, 700, T.onPrimary, 100, 16, false);
  mkRect(c, 18, 62, 100, 44, T.field, 12, "field-类目");
  mkText(c, "餐饮", 30, 76, 13, 400, T.ink, false);
  mkInstance("Icon/下箭头", c, 76, 74, theme);
  mkRect(c, 126, 62, 98, 44, T.field, 12, "field-分类预算金额");
  mkText(c, "分类预算（元）", 136, 78, 11, 400, T.muted, false);
  const bc = mkBoard(c, 232, 62, 100, 44, T.primary, 14, "btn-保存分类预算");
  centerText(bc, "保存分类预算", 0, 14, 13, 700, T.onPrimary, 100, 16, false);
}
function adviceCard(b, theme, T, y) {
  const c = mkBoard(b, 20, y, 350, 124, T.catBg, 18, "card-AI预算建议");
  // Android UiSecondaryButton：match_parent × 48dp / surface_variant / radius 14 / ink / 15sp bold
  const btn = mkBoard(c, 18, 16, 314, 48, T.sec, 14, "btn-生成调整建议");
  centerText(btn, "生成调整建议", 0, 16, 15, 700, T.ink, 314, 16, false);
  // Android 初始态：budget_advice_text 为空 → 保留空文本位（不建对象），不做占位文案
  mkText(c, "建议只发送当月聚合预算摘要（不含单笔交易、备注、", 18, 76, 12, 400, T.muted, false);
  mkText(c, "商户与支付方式）；建议仅作参考，不自动修改任何数据。", 18, 93, 12, 400, T.muted, false);
}

function build(theme) {
  const T = TH[theme];
  const name = "预算 Budget · " + theme + " · 390×784";
  const b = mkBoard(P, theme === "Dark" ? 440 : 0, theme === "Dark" ? 900 : 0, 390, 784, T.bg, 0, name);
  b.clipContent = true;
  mkInstance("状态栏", b, 0, 0, theme);
  mkText(b, "预算", 20, 56, 20, 700, T.ink, false);
  const mc = mkBoard(b, 264, 58, 106, 32, T.surface, 16, "month-chip");
  mkText(mc, "2026年9月", 12, 8, 13, 400, T.ink, false);
  mkInstance("Icon/下箭头", mc, 78, 6, theme);
  // 顶部总预算
  const hero = mkBoard(b, 20, 110, 350, 112, T.surface, 18, "hero-本月总预算");
  mkText(hero, "本月预算", 18, 12, 13, 400, T.muted, false);
  mkText(hero, "¥8,000", 18, 28, 28, 700, T.ink, true);
  mkText(hero, "已用", 18, 68, 10, 400, T.muted, false);
  mkText(hero, "¥3,520", 18, 84, 15, 700, T.ink, true);
  mkText(hero, "剩余", 122, 68, 10, 400, T.muted, false);
  mkText(hero, "¥4,480", 122, 84, 15, 700, T.ink, true);
  mkText(hero, "使用率", 226, 68, 10, 400, T.muted, false);
  mkText(hero, "44%", 226, 84, 15, 700, T.primary, true);
  mkRect(hero, 18, 102, 314, 8, T.sec, 4, "progress-track");
  mkRect(hero, 18, 102, 138, 8, T.primary, 4, "progress-fill 44%");
  // 专项预算
  mkText(b, "专项预算", 20, 236, 15, 700, T.ink, false);
  catRow(b, theme, T, 258, { name: "餐饮", icon: "Icon/类别·餐饮", tile: T.tileGreen, amounts: "¥420 / ¥800", pct: 53, ratio: 0.53 });
  catRow(b, theme, T, 336, { name: "游戏", icon: "Icon/游戏手柄", tile: T.tilePurple, amounts: "¥60 / ¥60", pct: 100, ratio: 1 });
  // 预算设置（Android 真实保存语义）
  mkText(b, "预算设置", 20, 420, 15, 700, T.ink, false);
  setCard(b, theme, T, 442);
  // AI 建议（Android 真实初始态）
  adviceCard(b, theme, T, 578);
  mkInstance("导航/底部导航栏（设计稿）", b, 0, 712, theme);
  out.built.push(name + " objects-ok");
}

try {
  for (const o of P.children.slice()) { if ((o.name || "").indexOf("预算 Budget ·") === 0) { o.remove(); } }
  build("Light");
  build("Dark");
} catch (e) { out.errors.push(String(e).slice(0, 300)); }
out.count = P.children.length;
return out;
