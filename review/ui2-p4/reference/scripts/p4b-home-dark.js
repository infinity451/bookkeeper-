// P4-A · Home 三态重建（Dark 侧：同一构建器 + Dark Token 映射）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const out = { built: [], errors: [] };
const THEME = 'Dark';

const T = {
  bg: "#121417", surface: "#1A1D1B", ink: "#E8EAED", muted: "#A6ADB4", field: "#22261F",
  primary: "#8FD6AE", onPrimary: "#0B1F14", sec: "#262B28", heroText: "#E8F5EE", heroMuted: "#9DBFAE",
  heroSoft: "#16241C", heroSoftEnd: "#1B2E23", div: "#33513F", catBg: "#1C3126", catInk: "#CFEBD9",
  track: "#2E4638", tileGreen: "#1E3A2C", tileBlue: "#1B2E45", tilePurple: "#2C2140",
  tileRed: "#3A2028", catFood: "#F2637B", catTransport: "#4A9BE8", catShopping: "#A96BE8",
  catDaily: "#34C759", catOther: "#8E9AA6",
};

const DONUT = [
  { name: "餐饮", pct: 34, amt: "¥1,197", color: T.catFood },
  { name: "交通", pct: 15, amt: "¥528", color: T.catTransport },
  { name: "购物", pct: 14, amt: "¥492", color: T.catShopping },
  { name: "日用", pct: 9, amt: "¥316", color: T.catDaily },
  { name: "其他", pct: 28, amt: "¥987", color: T.catOther },
];

const RECENT = [
  ["午餐", "餐饮", "- ¥28", T.tileGreen, "#1F7A54", "Icon/类别·餐饮"],
  ["地铁", "交通出行", "- ¥6", T.tileBlue, "#4A9BE8", "Icon/类别·交通出行"],
  ["京东购物", "购物消费", "- ¥159", T.tileRed, "#E0556E", "Icon/类别·购物消费"],
  ["Steam", "娱乐休闲", "- ¥68", T.tilePurple, "#A96BE8", "Icon/游戏手柄"],
  ["瑞幸咖啡", "餐饮", "- ¥16", T.tileGreen, "#1F7A54", "Icon/类别·餐饮"],
];

function ringSVG(size, r, w, ratio, color, track) {
  const C = 2 * Math.PI * r, len = C * ratio;
  return '<svg xmlns="http://www.w3.org/2000/svg" width="' + size + '" height="' + size + '" viewBox="0 0 ' + size + ' ' + size + '">' +
    '<g transform="rotate(-90 ' + size / 2 + ' ' + size / 2 + ')">' +
    '<circle cx="' + size / 2 + '" cy="' + size / 2 + '" r="' + r + '" fill="none" stroke="' + track + '" stroke-width="' + w + '"/>' +
    '<circle cx="' + size / 2 + '" cy="' + size / 2 + '" r="' + r + '" fill="none" stroke="' + color + '" stroke-width="' + w + '" stroke-linecap="round" stroke-dasharray="' + len.toFixed(2) + ' ' + (C - len).toFixed(2) + '"/>' +
    '</g></svg>';
}
function donutSVG(size, r, w, segs, track) {
  const C = 2 * Math.PI * r;
  let body = '<circle cx="' + size / 2 + '" cy="' + size / 2 + '" r="' + r + '" fill="none" stroke="' + track + '" stroke-width="' + w + '"/>';
  let off = 0;
  for (const s of segs) {
    const len = C * s.pct / 100;
    body += '<circle cx="' + size / 2 + '" cy="' + size / 2 + '" r="' + r + '" fill="none" stroke="' + s.color + '" stroke-width="' + w + '" stroke-dasharray="' + len.toFixed(2) + ' ' + (C - len).toFixed(2) + '" stroke-dashoffset="' + (-off).toFixed(2) + '"/>';
    off += len;
  }
  return '<svg xmlns="http://www.w3.org/2000/svg" width="' + size + '" height="' + size + '" viewBox="0 0 ' + size + ' ' + size + '"><g transform="rotate(-90 ' + size / 2 + ' ' + size / 2 + ')">' + body + '</g></svg>';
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
function rightText(parent, str, lx, ly, size, weight, color, w, latin) {
  const t = mkText(parent, str, lx, ly, size, weight, color, latin);
  t.resize(w, 15); t.align = "right";
  return t;
}
function centerText(parent, str, lx, ly, size, weight, color, w, latin) {
  const t = mkText(parent, str, lx, ly, size, weight, color, latin);
  t.resize(w, 16); t.align = "center";
  return t;
}

function header(b) {
  mkRect(b, 20, 54, 34, 34, T.tileGreen, 17, "brand-bg");
  mkText(b, "🌿", 26, 61, 16, 400, T.primary, false);
  mkText(b, "Bookkeeper", 62, 52, 20, 700, T.ink, false);
  mkText(b, "记账，让生活更清晰", 62, 78, 11, 400, T.muted, false);
  const mc = mkBoard(b, 274, 54, 96, 34, T.sec, 17, "chip-月份");
  mkInstance("Icon/日历", mc, 12, 9, THEME);
  mkText(mc, "9月", 34, 9, 13, 400, T.ink, false);
}
function heroBalance(b) {
  const hero = mkBoard(b, 20, 104, 350, 96, null, 22, "hero-余额");
  hero.fills = [{ fillOpacity: 1, fillColorGradient: { type: "linear", startX: 0, startY: 0, endX: 350, endY: 0, width: 350, stops: [{ color: T.heroSoft, opacity: 1, offset: 0 }, { color: T.heroSoftEnd, opacity: 1, offset: 1 }] } }];
  mkText(hero, "当前余额", 18, 14, 12, 400, T.heroMuted, false);
  mkText(hero, "¥12,480", 18, 30, 28, 700, T.heroText, true);
  const ab = mkBoard(hero, 206, 32, 126, 32, T.sec, 14, "btn-调整余额");
  centerText(ab, "调整余额", 0, 9, 11, 700, T.primary, 126, false);
}
function cardExpense(b) {
  const c = mkBoard(b, 20, 216, 350, 224, T.surface, 18, "card-本月支出");
  mkText(c, "本月支出", 18, 16, 13, 400, T.muted, false);
  mkText(c, "¥3,520", 18, 34, 28, 700, T.ink, true);
  mkText(c, "本月累计（1 日至今）", 112, 50, 10, 400, T.muted, false);
  attachSVG(c, 120, donutSVG(120, 45, 26, DONUT, T.sec), 22, 88, "donut-支出分类");
  centerText(c, "¥3,520", 22, 128, 15, 700, T.ink, 120, true);
  centerText(c, "总支出", 22, 150, 10, 400, T.muted, 120, false);
  let y = 90;
  for (const d of DONUT) {
    mkEllipse(c, 170, y + 3, 9, d.color, "dot-" + d.name);
    mkText(c, d.name + " " + d.pct + "%", 184, y - 1, 11, 400, T.ink, false);
    rightText(c, d.amt, 214, y - 1, 11, 700, T.ink, 118, true);
    y += 26;
  }
}
function cardBudget(b) {
  const c = mkBoard(b, 20, 456, 350, 204, T.catBg, 18, "card-本月预算");
  mkText(c, "本月预算", 18, 16, 13, 700, T.primary, false);
  rightText(c, "预算 ¥8,000", 170, 17, 11, 400, T.catInk, 140, false);
  mkInstance("Icon/右箭头", c, 316, 14, THEME);
  mkText(c, "已花", 18, 42, 10, 400, T.catInk, false);
  mkText(c, "¥3,520", 18, 56, 20, 700, T.catInk, true);
  mkText(c, "剩余", 178, 42, 10, 400, T.catInk, false);
  mkText(c, "¥4,480", 178, 56, 20, 700, T.catInk, true);
  mkText(c, "使用率 44%", 18, 86, 10, 400, T.catInk, false);
  mkRect(c, 18, 102, 314, 8, T.sec, 4, "progress-track");
  mkRect(c, 18, 102, 138, 8, T.primary, 4, "progress-fill 44%");
  mkText(c, "分类预算", 18, 120, 10, 400, T.catInk, false);
  mkText(c, "餐饮", 18, 138, 11, 400, T.catInk, false);
  rightText(c, "¥420 / ¥800", 178, 138, 10, 400, T.catInk, 154, false);
  mkRect(c, 18, 156, 314, 5, T.track, 3, "bar-餐饮-track");
  mkRect(c, 18, 156, 166, 5, T.primary, 3, "bar-餐饮 53%");
  mkText(c, "游戏", 18, 170, 11, 400, T.catInk, false);
  rightText(c, "¥60 / ¥60", 178, 170, 10, 400, T.catInk, 154, false);
  mkRect(c, 18, 188, 314, 5, T.track, 3, "bar-游戏-track");
  mkRect(c, 18, 188, 314, 5, T.primary, 3, "bar-游戏 100%");
}
function recentSection(b, y) {
  const sec = mkBoard(b, 20, y, 350, 24, null, 0, "区块-最近");
  mkText(sec, "最近", 0, 3, 15, 700, T.ink, false);
  rightText(sec, "查看全部 >", 200, 5, 11, 400, T.muted, 150, false);
  let ry = y + 32;
  const GROUPS = [["今天", 0, 2], ["昨天", 2, 5]];
  for (const [gl, from, to] of GROUPS) {
    mkText(b, gl, 20, ry, 10, 400, T.muted, false);
    ry += 20;
    for (let i = from; i < to; i++) {
      const [t, sub, amt, bg, fg, icon] = RECENT[i];
      const card = mkBoard(b, 20, ry, 350, 54, null, 0, "row-" + t);
      mkEllipse(card, 0, 8, 38, bg, "icon-bg");
      mkInstance(icon, card, 8, 16, THEME);
      const g = findDesc(card, icon.split("/")[1]);
      if (g) { setTreeColor(g, fg); }
      mkText(card, t, 50, 10, 13, 700, T.ink, false);
      mkText(card, sub, 50, 30, 11, 400, T.muted, false);
      rightText(card, amt, 220, 18, 13, 700, T.ink, 130, true);
      ry += 60;
    }
  }
}
function build(state, x) {
  const name = "首页 Home · " + state + " · Dark · 390×784";
  const b = mkBoard(P, x, 900, 390, 784, T.bg, 0, name);
  b.clipContent = true;
  mkInstance("状态栏", b, 0, 0, THEME);
  header(b);
  heroBalance(b);
  if (state === "默认") {
    cardExpense(b);
    cardBudget(b);
    recentSection(b, 676);
  } else if (state === "部分关闭") {
    recentSection(b, 220);
  } else {
    const c = mkBoard(b, 20, 220, 350, 96, T.surface, 18, "card-全关空态");
    mkText(c, "首页模块已全部关闭", 18, 20, 13, 700, T.ink, false);
    const t2 = mkText(c, "可在「我的 → 设置 → 首页显示内容」重新打开。", 18, 48, 11, 400, T.muted, false);
    t2.resize(314, 16);
  }
  mkInstance("导航/底部导航栏（设计稿）", b, 0, 712, THEME);
  out.built.push(name + " @" + x);
}

try {
  for (const o of P.children.slice()) { if ((o.name || "").indexOf("首页 Home · ") === 0 && (o.name || "").indexOf("· Dark ·") > 0) { o.remove(); } }
  build("默认", 0);
  build("部分关闭", 440);
  build("全部关闭", 880);
} catch (e) { out.errors.push(String(e).slice(0, 300)); }
out.count = P.children.length;
return out;
