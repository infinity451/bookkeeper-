// P5-A 批 1：余额调整弹窗（Home）+ Budget 未设置 + Budget 已超支（各 Light/Dark）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById(_pgs.find(p => p.name.indexOf("Screens") >= 0).id));
const P = penpot.currentPage.root;
const COLS = [0, 440, 880];
const YL = 3600, YD = 4500;

function homeHeader(b, theme) { // Home 顶栏（与 P4 板一致：品牌 + 月份胶囊）
  const T = P5TH[theme];
  mkRect(b, 20, 54, 34, 34, T.tileGreen, 17, "brand-bg");
  mkText(b, "🌿", 26, 61, 16, 400, T.primary, false);
  mkText(b, "Bookkeeper", 62, 52, 20, 700, T.ink, false);
  mkText(b, "记账，让生活更清晰", 62, 78, 11, 400, T.muted, false);
  const mc = mkBoard(b, 274, 54, 96, 34, T.sec, 17, "chip-月份");
  mkInstance("Icon/日历", mc, 12, 9, theme);
  mkText(mc, "9月", 34, 9, 13, 400, T.ink, false);
}
function budgetHeader(b, theme) {
  const T = P5TH[theme];
  mkText(b, "预算", 20, 56, 20, 700, T.ink, false);
  const mc = mkBoard(b, 264, 58, 106, 32, T.surface, 16, "month-chip");
  mkText(mc, "2026年9月", 12, 8, 13, 400, T.ink, false);
  mkInstance("Icon/下箭头", mc, 78, 6, theme);
}
function budgetSettingCard(b, theme, y) { // 与 P4 板一致：预算设置（真实保存语义）
  const T = P5TH[theme];
  const c = p5Card(b, 20, y, 350, 120, theme, "card-预算设置");
  p5Field(c, 18, 14, 206, theme, "总预算（元，最多两位小数）");
  p5Btn(c, 232, 14, 100, theme, "保存总预算", true, 44);
  p5Field(c, 18, 62, 100, theme, "餐饮");
  mkInstance("Icon/下箭头", c, 76, 74, theme);
  p5Field(c, 126, 62, 98, theme, "分类预算（元）");
  p5Btn(c, 232, 62, 100, theme, "保存分类预算", true, 44);
}
function budgetAiCard(b, theme, y) { // 与 P4 板一致：AI 真实初始态（通栏次级按钮 + 空文本位 + 隐私说明）
  const T = P5TH[theme];
  const c = p5Card(b, 20, y, 350, 124, theme, "card-AI预算建议");
  c.fills = [{ fillColor: T.catBg, fillOpacity: 1 }];
  p5Btn(c, 18, 16, 314, theme, "生成调整建议", false, 48);
  mkText(c, "建议只发送当月聚合预算摘要（不含单笔交易、备注、", 18, 76, 12, 400, T.catInk, false);
  mkText(c, "商户与支付方式）；建议仅作参考，不自动修改任何数据。", 18, 93, 12, 400, T.catInk, false);
}
function budgetCatRow(b, theme, y, name, amounts, pct, ratio) { // 与 P4 板一致
  const T = P5TH[theme];
  const tile = name === "餐饮" ? T.tileGreen : (theme === "Dark" ? "#2C2140" : "#F1E9FD");
  const icon = name === "餐饮" ? "Icon/类别·餐饮" : "Icon/游戏手柄";
  const c = p5Card(b, 20, y, 350, 72, theme, "cat-" + name);
  mkRect(c, 14, 16, 40, 40, tile, 12, "tile");
  mkInstance(icon, c, 23, 25, theme);
  const g = findDesc(c, icon.split("/")[1]);
  if (g) { setTreeColor(g, T.primary); }
  mkText(c, name, 66, 10, 13, 700, T.ink, false);
  mkText(c, amounts, 66, 30, 11, 400, T.muted, false);
  const C = 2 * Math.PI * 15, len = C * ratio;
  const svg = '<svg xmlns="http://www.w3.org/2000/svg" width="40" height="40" viewBox="0 0 40 40"><g transform="rotate(-90 20 20)">' +
    '<circle cx="20" cy="20" r="15" fill="none" stroke="' + T.sec + '" stroke-width="6"/>' +
    '<circle cx="20" cy="20" r="15" fill="none" stroke="' + T.primary + '" stroke-width="6" stroke-linecap="round" stroke-dasharray="' + len.toFixed(2) + ' ' + (C - len).toFixed(2) + '"/></g></svg>';
  const wrap = penpot.createBoard(); wrap.name = "ring-" + pct; wrap.fills = []; wrap.clipContent = false; wrap.resize(40, 40);
  const gl = penpot.createShapeFromSvg(svg); wrap.appendChild(gl); gl.x = wrap.x; gl.y = wrap.y;
  c.appendChild(wrap); wrap.x = c.x + 284; wrap.y = c.y + 16;
  const pt = mkText(c, pct + "%", 284, 28, 9, 700, T.ink, false); pt.resize(40, 14); pt.align = "center";
  mkRect(c, 66, 56, 256, 8, T.sec, 4, "bar-" + name + "-track");
  mkRect(c, 66, 56, Math.round(256 * ratio), 8, T.primary, 4, "bar-" + name + " " + pct + "%");
}

function buildDialog(theme, x) {
  const T = P5TH[theme];
  const b = p5New(P, "首页 Home · 调整余额弹窗 · " + theme + " · 390×784", x, theme === "Dark" ? YD : YL, theme);
  mkInstance("状态栏", b, 0, 0, theme);
  homeHeader(b, theme);
  p5Scrim(b, theme, 0.45);
  const d = p5Card(b, 35, 250, 320, 230, theme, "dialog-调整余额");
  mkText(d, "个人余额（你自己维护的", 20, 20, 15, 700, T.ink, false);
  mkText(d, "当前可用金额）", 20, 40, 15, 700, T.ink, false);
  mkText(d, "记一笔收入会自动加上、支出会自动扣除；与真实", 20, 72, 12, 400, T.muted, false);
  mkText(d, "资金不一致时可在这里直接改成实际值。", 20, 89, 12, 400, T.muted, false);
  p5Field(d, 20, 116, 280, theme, "", 44);
  mkText(d, "12480.00", 32, 130, 14, 400, T.ink, true);
  // 说明：真实 AlertDialog 在已有回填值时不再显示 hint（hint 仅在输入框为空时可见）→ 此处不画 hint 文本
  const neg = mkText(d, "取消", 190, 190, 15, 400, T.primary, false); neg.resize(50, 16); neg.align = "center";
  const pos = mkText(d, "保存", 255, 190, 15, 700, T.primary, false); pos.resize(50, 16); pos.align = "center";
}
function buildUnset(theme, x) {
  const T = P5TH[theme];
  const b = p5New(P, "预算 Budget · 未设置 · " + theme + " · 390×784", x, theme === "Dark" ? YD : YL, theme);
  mkInstance("状态栏", b, 0, 0, theme);
  budgetHeader(b, theme);
  const hero = p5Card(b, 20, 110, 350, 120, theme, "hero-本月预算-未设置");
  mkText(hero, "本月预算", 18, 14, 13, 400, T.muted, false);
  mkText(hero, "未设置预算", 18, 36, 20, 700, T.ink, false);
  mkText(hero, "总预算：未设置", 18, 74, 13, 400, T.muted, false);
  const y1 = p5SecTitle(b, 246, theme, "分类预算");
  const empty = p5Card(b, 20, y1, 350, 56, theme, "card-分类预算空态");
  mkText(empty, "（未设置分类预算）", 18, 20, 12, 400, T.muted, false);
  budgetSettingCard(b, theme, y1 + 72);
  budgetAiCard(b, theme, y1 + 208);
  p5Nav(b, theme);
}
function buildOver(theme, x) {
  const T = P5TH[theme];
  const b = p5New(P, "预算 Budget · 已超支 · " + theme + " · 390×784", x, theme === "Dark" ? YD : YL, theme);
  mkInstance("状态栏", b, 0, 0, theme);
  budgetHeader(b, theme);
  const hero = p5Card(b, 20, 110, 350, 120, theme, "hero-本月预算-已超支");
  mkText(hero, "本月预算", 18, 14, 13, 400, T.muted, false);
  const ov = mkText(hero, "已超支", 272, 14, 13, 700, T.danger, false); ov.resize(60, 16); ov.align = "right";
  mkText(hero, "¥3,000", 18, 34, 28, 700, T.ink, true);
  mkText(hero, "已支出", 18, 68, 10, 400, T.muted, false);
  mkText(hero, "¥3,520", 18, 84, 15, 700, T.ink, true);
  mkText(hero, "还能花", 122, 68, 10, 400, T.muted, false);
  mkText(hero, "- ¥520", 122, 84, 15, 700, T.danger, true);
  mkText(hero, "使用率", 226, 68, 10, 400, T.muted, false);
  mkText(hero, "117.3%", 226, 84, 15, 700, T.danger, true);
  mkRect(hero, 18, 102, 314, 8, T.sec, 4, "progress-track");
  mkRect(hero, 18, 102, 314, 8, T.danger, 4, "progress-fill 超支");
  const y1 = p5SecTitle(b, 246, theme, "分类预算");
  budgetCatRow(b, theme, y1, "餐饮", "¥420 / ¥800", 53, 0.53);
  budgetCatRow(b, theme, y1 + 78, "游戏", "¥60 / ¥60", 100, 1);
  budgetSettingCard(b, theme, y1 + 172);
  budgetAiCard(b, theme, y1 + 308);
  p5Nav(b, theme);
}

try {
  for (const th of ["Light", "Dark"]) {
    const y = th === "Dark" ? YD : YL;
    const dy = 0;
    buildDialog(th, COLS[0]);
    buildUnset(th, COLS[1]);
    buildOver(th, COLS[2]);
  }
} catch (e) { P5.errors.push(String(e).slice(0, 300)); }
return { created: P5.created, errors: P5.errors, boards: P.children.length };
