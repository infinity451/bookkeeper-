// P5-A 批 2：AI 成功（规则命中，可直接记账）+ AI 错误（AI 暂不可用）
// 几何严格复用 P3 已批准版式（AI 记账 · 候选确认 / 输入），仅状态行文案与可见性按 Android 真实分支
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById(_pgs.find(p => p.name.indexOf("Screens") >= 0).id));
const P = penpot.currentPage.root;
const YL = 3600, YD = 4500;
const X_SUC = 1320, X_ERR = 1760;

function aiHeader(b, theme) {
  const T = P5TH[theme];
  mkInstance("Icon/左箭头", b, 20, 58, theme);
  mkText(b, "AI 记账", 52, 56, 20, 700, T.ink, false);
  mkText(b, "说一句，例如：午饭 30 元 / 昨天打车 18 元", 20, 96, 13, 400, T.muted, false);
}
function aiInputCard(b, theme) { // P3 版式：card-输入 350×230 @(20,124)
  const T = P5TH[theme];
  const c = p5Card(b, 20, 124, 350, 230, theme, "card-输入");
  mkRect(c, 18, 16, 314, 88, T.field, 12, "input-box");
  mkText(c, "午饭 30 元", 30, 30, 15, 400, T.ink, false);
  p5Btn(c, 18, 116, 314, theme, "解析", true, 48);
  p5Btn(c, 18, 172, 314, theme, "手动记账", false, 44);
  mkText(c, "不用 AI，自己填金额、类目与日期", 18, 218, 12, 400, T.muted, false);
}
function aiResultCard(b, theme, statusText, withDetail) {
  const T = P5TH[theme];
  const h = withDetail ? 268 : 74;
  const c = p5Card(b, 20, 372, 350, h, theme, "card-结果");
  mkText(c, statusText, 18, 16, 13, 400, T.muted, false);
  if (!withDetail) { return c; }
  mkText(c, "金额 ¥30 ｜ 日期 2026-09-18 ｜ 支出", 18, 36, 15, 700, T.ink, false);
  const bal = p5Card(c, 18, 84, 314, 44, theme, "card-余额");
  bal.fills = [{ fillColor: T.field, fillOpacity: 1 }];
  mkText(bal, "个人余额：¥12,480", 12, 13, 13, 400, T.ink, false);
  const adj = mkBoard(bal, 214, 8, 88, 28, T.sec, 14, "btn-调整余额");
  const at = mkText(adj, "调整余额", 0, 7, 11, 400, T.primary, false); at.resize(88, 14); at.align = "center";
  mkText(c, "选择类目（AI 只给候选，确认后才记账）", 18, 140, 12, 400, T.muted, false);
  const CAND = [["餐饮", 74], ["交通出行", 88], ["购物消费", 88], ["未分类", 64]];
  let cx = 18;
  for (const cd of CAND) {
    const chip = mkBoard(c, cx, 158, cd[1], 32, T.sec, 16, "cand-" + cd[0]);
    const t = mkText(chip, cd[0], 0, 8, 13, 400, T.ink, false); t.resize(cd[1], 15); t.align = "center";
    cx += cd[1] + 6;
  }
  mkText(c, "未分类为兜底选项；不确定时不猜类目", 18, 200, 12, 400, T.muted, false);
  return c;
}
function aiBottom(b, theme) {
  const T = P5TH[theme];
  mkText(b, "账本只存本机；仅在你点击解析时把当前输入文本发送到", 20, 600, 12, 400, T.muted, false);
  mkText(b, "AI 网关，不发送任何账本内容。", 20, 617, 12, 400, T.muted, false);
  const labels = [["流水", 20], ["手动选类目", 138], ["确认记账", 256]];
  for (const l of labels) {
    const btn = mkBoard(b, l[1], 660, 110, 48, T.sec, 14, "btn-" + l[0]);
    const t = mkText(btn, l[0], 0, 16, 13, 700, T.primary, false); t.resize(110, 16); t.align = "center";
  }
  p5Nav(b, theme);
}
function buildSuccess(theme, x) {
  const b = p5New(P, "AI 记账 · 规则命中 · " + theme + " · 390×784", x, theme === "Dark" ? YD : YL, theme);
  mkInstance("状态栏", b, 0, 0, theme);
  aiHeader(b, theme);
  aiInputCard(b, theme);
  aiResultCard(b, theme, "规则命中，可直接记账", true);
  aiBottom(b, theme);
}
function buildError(theme, x) {
  const b = p5New(P, "AI 记账 · 不可用 · " + theme + " · 390×784", x, theme === "Dark" ? YD : YL, theme);
  mkInstance("状态栏", b, 0, 0, theme);
  aiHeader(b, theme);
  aiInputCard(b, theme);
  // Android ERROR 分支：仅状态行「AI 暂不可用」；无候选、无摘要（未确认字段不添加）；
  // 金额已本地解析时仍保留「确认记账 / 手动选类目」入口
  aiResultCard(b, theme, "AI 暂不可用", false);
  aiBottom(b, theme);
}

try { buildSuccess("Light", X_SUC); buildError("Light", X_ERR); buildSuccess("Dark", X_SUC); buildError("Dark", X_ERR); }
catch (e) { P5.errors.push(String(e).slice(0, 300)); }
return { created: P5.created, errors: P5.errors, boards: P.children.length };
