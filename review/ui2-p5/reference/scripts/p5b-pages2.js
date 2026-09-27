// P5-B 批 2：导入 / 导出 · 隐私与安全 · 账号 / 个人信息（各 Light/Dark）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById(_pgs.find(p => p.name.indexOf("Screens") >= 0).id));
const P = penpot.currentPage.root;
const YL2 = 5500, YD2 = 6400;
function shell(name, x, y, theme, title) {
  const b = p5New(P, name, x, y, theme);
  mkInstance("状态栏", b, 0, 0, theme);
  p5Header(b, theme, title);
  return b;
}
function para(parent, x, y, w, theme, text, size, color, maxChars) {
  let rest = text, guard = 0, yy = y;
  while (rest.length > 0 && guard++ < 14) { mkText(parent, rest.slice(0, maxChars), x, yy, size, 400, color, false); rest = rest.slice(maxChars); yy += size + 5; }
  return yy;
}

function buildImportExport(theme, x, y) {
  const T = P5TH[theme];
  const b = shell("导入 / 导出 · " + theme + " · 390×784", x, y, theme, "导入 / 导出");
  let cy = p5SecTitle(b, 60, theme, "导入");
  const c1 = p5Card(b, 20, cy, 350, 76, theme, "card-导入");
  p5Row(c1, 0, 8, 350, 60, theme, { title: "导入账单", sub: "微信 xlsx / 支付宝 csv（App 内唯一导入入口）" });
  cy += 76 + 4;
  cy = p5SecTitle(b, cy, theme, "导出 / 恢复");
  const c2 = p5Card(b, 20, cy, 350, 124, theme, "card-导出恢复");
  p5Row(c2, 0, 8, 350, 52, theme, { title: "导出账本到文件" });
  p5Divider(c2, 0, 60, 350, theme);
  p5Row(c2, 0, 61, 350, 52, theme, { title: "从文件恢复（合并）" });
  cy += 124 + 16;
  para(b, 20, cy, 350, theme, "导出只在你点击后产生本机文件，存到你选择的位置；恢复只做合并，失败不改动原账本。导出文件只含账本数据与门禁计数，不含本机偏好（外观 / 昵称 / 首页模块 / 默认支付方式）。", 12, T.muted, 30);
}
function buildSecurity(theme, x, y) {
  const T = P5TH[theme];
  const b = shell("隐私与安全 Security · " + theme + " · 390×784", x, y, theme, "数据与安全");
  const c1 = p5Card(b, 16, 64, 358, 150, theme, "card-隐私边界");
  mkText(c1, "隐私边界", 18, 18, 16, 700, T.ink, false);
  para(c1, 18, 48, 322, theme, "账本只存本机：不参与系统云备份、不做云同步、无账号、无埋点；除你主动点击 AI 记账 / 预算建议 / 查账时发送的输入文本外，不会有任何账务数据离开设备。导出文件只在你点击「导出」时产生，存到你选择的位置。", 12, T.muted, 26);
  const c2 = p5Card(b, 16, 226, 358, 148, theme, "card-生物识别锁");
  p5Btn(c2, 18, 18, 322, theme, "启用生物识别锁", true, 48);
  para(c2, 18, 78, 322, theme, "启用后每次进入 App 都需要通过系统生物识别验证；验证不通过无法进入账本页面。锁只作用于本机 App 入口，不引入任何账号。", 12, T.muted, 26);
  const c3 = p5Card(b, 16, 386, 358, 124, theme, "card-数据发送");
  para(c3, 18, 18, 322, theme, "模式 B：用户自带 DeepSeek API Key（临时测试）", 15, T.ink, 21);
  para(c3, 18, 62, 322, theme, "API Key 的唯一入口是「我的 → 设置 → AI 设置 → API Key」：本页只说明隐私边界与数据发送范围。", 12, T.muted, 26);
  const c4 = p5Card(b, 16, 522, 358, 150, theme, "card-门禁计数");
  mkText(c4, "门禁计数（只存在本机，不含任何账务内容）", 18, 18, 15, 400, T.ink, false);
  mkText(c4, "AI 确认卡展示 0 ｜ 保存 0 ｜ 放弃 0 ｜ AI 不可用 0", 18, 42, 15, 400, T.ink, false);
  para(c4, 18, 78, 322, theme, "导入 / 导出已统一到「我的 → 导入 / 导出」：本页不再提供导出与从文件恢复入口。", 12, T.muted, 26);
}
function buildAccount(theme, x, y) {
  const T = P5TH[theme];
  const b = shell("账号 / 个人信息 · " + theme + " · 390×784", x, y, theme, "账号 / 个人信息");
  const c1 = p5Card(b, 20, 64, 350, 124, theme, "card-身份");
  p5Row(c1, 0, 8, 350, 52, theme, { title: "头像", value: "默认头像（不可自定义）", chev: false });
  p5Divider(c1, 0, 60, 350, theme);
  p5Row(c1, 0, 61, 350, 52, theme, { title: "昵称", value: "Bookkeeper", chev: false });
  const c2 = p5Card(b, 20, 204, 350, 126, theme, "card-昵称");
  p5Field(c2, 18, 14, 314, theme, "输入昵称（留空按 Bookkeeper 处理）");
  p5Btn(c2, 18, 68, 314, theme, "保存昵称", true, 44);
  const c3 = p5Card(b, 20, 346, 350, 76, theme, "card-本机账本");
  p5Row(c3, 0, 8, 350, 60, theme, { title: "本机账本", sub: "交易 6 笔 ｜ 类目 10 个（叶子）", chev: false });
  para(b, 20, 438, 350, theme, "昵称只保存在这台设备：不进账本、不进导出文件、不上传，也不参与任何业务计算。本 App 没有登录 / 注册 / 服务器账号体系；头像为默认头像，不可自定义。", 12, T.muted, 30);
}
try {
  buildImportExport("Light", 0, YL2); buildSecurity("Light", 440, YL2); buildAccount("Light", 880, YL2);
  buildImportExport("Dark", 0, YD2); buildSecurity("Dark", 440, YD2); buildAccount("Dark", 880, YD2);
  for (const _n of P5.created) { const _b = P.children.find(c => c.name === _n); if (_b && _n.indexOf("安全锁") < 0) { p5ShiftBelowStatusBar(_b); } }
} catch (e) { P5.errors.push(String(e).slice(0, 300)); }
return { created: P5.created, errors: P5.errors, boards: P.children.length };
