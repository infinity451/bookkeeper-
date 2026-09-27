// 0.1.2 整改 · N-P5-5 补板（批 1）：查账 Ask 四态（ok / clarify / unsupported / error）× Light/Dark
// 位置：Screens 页 y=7300(Light) / 8200(Dark)，x 槽位沿用 0/440/880/1320
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const YL = 7300, YD = 8200;
const XS = [0, 440, 880, 1320];

function shell(name, x, y, theme, title) {
  const b = p5New(P, name, x, y, theme);
  mkInstance("状态栏", b, 0, 0, theme);
  p5Header(b, theme, title);
  return b;
}
function para(parent, x, y, w, theme, text, size, weight, color, maxChars) {
  const T = P5TH[theme];
  let rest = text, lines = [], guard = 0;
  while (rest.length > 0 && guard++ < 12) { lines.push(rest.slice(0, maxChars)); rest = rest.slice(maxChars); }
  let yy = y;
  for (const ln of lines) { mkText(parent, ln, x, yy, size, weight, color, false); yy += size + 5; }
  return yy;
}
const ASK_SUB = "用一句话问账本，例如：这个月餐饮花了多少 / 近 7 天支出多少";
const ASK_NOTE = "说明：大模型只负责理解「问什么 / 时间类型」，日期、类目、金额与笔数全部由本地确定性解析与查询产生；不确定时会先请你澄清，绝不猜数字。";

const STATES = [
  { key: "结果", x: 0, status: "查证结果", lines: ["支出合计 ¥1,197", "期间：2026-09-01 ~ 2026-09-05", "类目：餐饮"], size: 15 },
  { key: "需澄清", x: 1, status: "需要补充信息", lines: ["没能确定查询的时间范围，请说明（如：本月 / 上月 / 近 7 天 / 2026-03）"], size: 15 },
  { key: "暂不支持", x: 2, status: "暂不支持", lines: ["预算/预测/建议类问题暂不支持（预算属后续阶段），仅支持查账事实"], size: 15 },
  { key: "查询失败", x: 3, status: "查询失败", lines: ["失败：AI 响应超时（timeout）"], size: 15 },
];

function build(theme, y) {
  const T = P5TH[theme];
  for (const st of STATES) {
    const x = XS[st.x];
    const b = shell("查账 Ask · " + st.key + " · " + theme + " · 390×784", x, y, theme, "查账");
    para(b, 20, 68, 350, theme, ASK_SUB, 13, 400, T.muted, 26);
    p5Field(b, 20, 112, 350, theme, "输入你的问题…");
    p5Btn(b, 20, 168, 350, theme, "查一查", true, 48);
    mkText(b, st.status, 20, 230, 13, 400, T.muted, false);
    let ny = 256;
    for (const line of st.lines) { ny = para(b, 20, ny, 350, theme, line, st.size, 400, T.ink, 26); }
    para(b, 20, ny + 14, 350, theme, ASK_NOTE, 12, 400, T.muted, 27);
  }
}

try {
  build("Light", YL);
  build("Dark", YD);
} catch (e) { P5.errors.push(String(e).slice(0, 300)); }
return { created: P5.created.length, boards: P.children.length, errors: P5.errors };
