// 0.1.2 整改 · 探针：定位 Security 补板构建失败的具体调用（构建后立即移除临时板）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const out = { steps: [], errors: [] };
const H = {};
function step(label, fn) { try { fn(); out.steps.push("OK " + label); } catch (e) { out.errors.push(label + " :: " + String(e).slice(0, 160)); } }
const theme = "Light";
const T = P5TH[theme];
const b = p5New(P, "PROBE-临时板 · 请忽略", 4400, 7300, theme);
step("状态栏", () => mkInstance("状态栏", b, 0, 0, theme));
step("p5Header", () => p5Header(b, theme, "数据与安全"));
step("p5Card c1", () => { H.c1 = p5Card(b, 16, 64, 358, 150, theme, "card-隐私边界"); });
step("mkText c1 title", () => mkText(H.c1, "隐私边界", 18, 18, 16, 700, T.ink, false));
step("para c1 body", () => paraProbe(H.c1, 18, 48, 322, theme, "账本只存本机：不参与系统云备份、不做云同步、无账号、无埋点。", 12, 400, T.muted, 26));
step("p5Card c2", () => { H.c2 = p5Card(b, 16, 226, 358, 148, theme, "card-生物识别锁"); });
step("p5Btn c2", () => p5Btn(H.c2, 18, 18, 322, theme, "启用生物识别锁", true, 48));
step("p5Card c4", () => { H.c4 = p5Card(b, 16, 522, 358, 150, theme, "card-门禁计数"); });
step("mkText c4 line1", () => mkText(H.c4, "门禁计数（只存在本机，不含任何账务内容）", 18, 18, 15, 400, T.ink, false));
function paraProbe(parent, x, y, w, theme, text, size, weight, color, maxChars) {
  mkText(parent, text, x, y, size, weight, color, false);
}
function paraReal(parent, x, y, w, theme, text, size, weight, color, maxChars) {
  let rest = text, lines = [], guard = 0;
  while (rest.length > 0 && guard++ < 12) { lines.push(rest.slice(0, maxChars)); rest = rest.slice(maxChars); }
  let yy = y;
  for (const ln of lines) { mkText(parent, ln, x, yy, size, weight, color, false); yy += size + 5; }
  return yy;
}
step("para long c1", () => paraReal(H.c1, 18, 48, 322, theme, "账本只存本机：不参与系统云备份、不做云同步、无账号、无埋点；除你主动点击 AI 记账 / 预算建议 / 查账时发送的输入文本外，不会有任何账务数据离开设备。导出文件只在你点击「导出」时产生，存到你选择的位置。", 12, 400, T.muted, 26));
step("para c3 title", () => paraReal(b, 18, 386, 322, theme, "模式 B：用户自带 DeepSeek API Key（临时测试）", 15, 400, T.ink, 21));
step("para long c4", () => paraReal(H.c4, 18, 78, 322, theme, "导入 / 导出已统一到「我的 → 导入 / 导出」：本页不再提供导出与从文件恢复入口。", 12, 400, T.muted, 26));
for (const o of P.children.slice()) { if (String(o.name).indexOf("PROBE-临时板") === 0) { o.remove(); } }
return out;
