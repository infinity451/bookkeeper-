// 0.1.2 整改 · N-P5-5 补板（批 2）：安全锁「验证中 / 验证未通过」+ 门禁计数非零 × Light/Dark
// 位置：Screens 页 y=7300(Light) / 8200(Dark)，x = 1760 / 2200 / 2640
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const YL = 7300, YD = 8200;

function para(parent, x, y, w, theme, text, size, weight, color, maxChars) {
  const T = P5TH[theme];
  let rest = text, lines = [], guard = 0;
  while (rest.length > 0 && guard++ < 12) { lines.push(rest.slice(0, maxChars)); rest = rest.slice(maxChars); }
  let yy = y;
  for (const ln of lines) { mkText(parent, ln, x, yy, size, weight, color, false); yy += size + 5; }
  return yy;
}
function centerText(b, text, y, size, weight, color) {
  const t = mkText(b, text, 0, y, size, weight, color, false);
  t.resize(390, size + 8);
  t.align = "center";
  return t;
}
function disabledBtn(parent, x, y, w, theme, label, h) {
  const T = P5TH[theme];
  const bx = mkBoard(parent, x, y, w, h, T.sec, 14, "btn-" + label + "（禁用）");
  const t = mkText(bx, label, 0, (h - 18) / 2, 15, 700, T.muted, false);
  t.resize(w, 18);
  t.align = "center";
}

function buildLock(theme, x, y, st) {
  const T = P5TH[theme];
  const b = p5New(P, "安全锁 Lock · " + st.key + " · " + theme + " · 390×784", x, y, theme);
  mkInstance("状态栏", b, 0, 0, theme);
  mkEllipse(b, 163, 200, 64, T.sec, "lock-circle");
  p5LockGlyph(b, 180, 217, 30, theme);
  centerText(b, "账本已锁定", 288, 22, 700, T.ink);
  centerText(b, "通过生物识别验证后才能进入", 320, 12, 400, T.muted);
  centerText(b, st.status, 362, 13, 400, T.muted);
  if (st.disabled) {
    disabledBtn(b, 24, 420, 342, theme, "验证", 48);
  } else {
    p5Btn(b, 24, 420, 342, theme, "验证", true, 48);
  }
}

function buildSecurity(theme, x, y) {
  const T = P5TH[theme];
  const b = p5New(P, "隐私与安全 Security · 门禁计数非零 · " + theme + " · 390×784", x, y, theme);
  mkInstance("状态栏", b, 0, 0, theme);
  p5Header(b, theme, "数据与安全");
  const c1 = p5Card(b, 16, 64, 358, 150, theme, "card-隐私边界");
  mkText(c1, "隐私边界", 18, 18, 16, 700, T.ink, false);
  para(c1, 18, 48, 322, theme, "账本只存本机：不参与系统云备份、不做云同步、无账号、无埋点；除你主动点击 AI 记账 / 预算建议 / 查账时发送的输入文本外，不会有任何账务数据离开设备。导出文件只在你点击「导出」时产生，存到你选择的位置。", 12, 400, T.muted, 26);
  const c2 = p5Card(b, 16, 226, 358, 148, theme, "card-生物识别锁");
  p5Btn(c2, 18, 18, 322, theme, "启用生物识别锁", true, 48);
  para(c2, 18, 78, 322, theme, "启用后每次进入 App 都需要通过系统生物识别验证；验证不通过无法进入账本页面。锁只作用于本机 App 入口，不引入任何账号。", 12, 400, T.muted, 26);
  const c3 = p5Card(b, 16, 386, 358, 124, theme, "card-数据发送");
  para(c3, 18, 18, 322, theme, "模式 B：用户自带 DeepSeek API Key（临时测试）", 15, 400, T.ink, 21);
  para(c3, 18, 62, 322, theme, "API Key 的唯一入口是「我的 → 设置 → AI 设置 → API Key」：本页只说明隐私边界与数据发送范围。", 12, 400, T.muted, 26);
  const c4 = p5Card(b, 16, 522, 358, 150, theme, "card-门禁计数");
  mkText(c4, "门禁计数（只存在本机，不含任何账务内容）", 18, 18, 15, 400, T.ink, false);
  // 状态演示数据（非零态；与 P5 A3 同口径，未改任何初始值定义）
  mkText(c4, "AI 确认卡展示 2 ｜ 保存 1 ｜ 放弃 1 ｜ AI 不可用 1", 18, 42, 15, 400, T.ink, false);
  para(c4, 18, 78, 322, theme, "导入 / 导出已统一到「我的 → 导入 / 导出」：本页不再提供导出与从文件恢复入口。", 12, 400, T.muted, 26);
}

function guard(label, fn) {
  try { fn(); } catch (e) { P5.errors.push(label + " :: " + String(e).slice(0, 240)); }
}
guard("Light-验证中", () => buildLock("Light", 1760, YL, { key: "验证中", status: "验证中…", disabled: true }));
guard("Light-验证未通过", () => buildLock("Light", 2200, YL, { key: "验证未通过", status: "未通过验证，请重试", disabled: false }));
guard("Light-门禁非零", () => buildSecurity("Light", 2640, YL));
guard("Dark-验证中", () => buildLock("Dark", 1760, YD, { key: "验证中", status: "验证中…", disabled: true }));
guard("Dark-验证未通过", () => buildLock("Dark", 2200, YD, { key: "验证未通过", status: "未通过验证，请重试", disabled: false }));
guard("Dark-门禁非零", () => buildSecurity("Dark", 2640, YD));
return { created: P5.created.length, boards: P.children.length, errors: P5.errors };
