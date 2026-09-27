// P5-B 批 3：信息页 ×4（权限管理 / 帮助与反馈 / 版本更新 / 关于）+ 安全锁（各 Light/Dark）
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
  while (rest.length > 0 && guard++ < 16) { mkText(parent, rest.slice(0, maxChars), x, yy, size, 400, color, false); rest = rest.slice(maxChars); yy += size + 5; }
  return yy;
}
function buildPermissions(theme, x, y) {
  const T = P5TH[theme];
  const b = shell("信息页 · 权限管理 · " + theme + " · 390×784", x, y, theme, "权限管理");
  para(b, 20, 64, 350, theme, "本页只读展示本机实际权限与状态：不申请、不修改任何权限。App 未申请通知读取权限，也不做通知监听。", 12, T.muted, 28);
  const c1 = p5Card(b, 20, 126, 350, 252, theme, "card-权限清单");
  const LINES = [
    ["INTERNET", "：仅用于你主动触发的三处 AI 调用（AI 记账理解 /"],
    ["USE_FINGERPRINT", "：Android 8/9 的指纹验证（普通权限）"],
    ["USE_BIOMETRIC", "：Android 10+ 的生物识别验证（普通权限）"],
    ["文件访问", "：不申请存储权限，导入 / 导出走系统文件选择器"],
  ];
  let ry = 8;
  LINES.forEach((l, i) => {
    if (i > 0) { p5Divider(c1, 0, ry, 350, theme); }
    const two = (l[0] + l[1]).length > 24;
    const h = (l[0] === "INTERNET") ? 76 : (two ? 60 : 52);
    p5Row(c1, 0, ry, 350, h, theme, two ? { title: l[0], sub: l[1], chev: false } : { title: l[0] + l[1], chev: false });
    if (l[0] === "INTERNET") { mkText(c1, "预算建议 / 查账意图）", 12, ry + 46, 12, 400, T.muted, false); }
    ry += h + (i > 0 ? 1 : 0);
  });
  const c2 = p5Card(b, 20, 394, 350, 124, theme, "card-锁状态");
  p5Row(c2, 0, 8, 350, 52, theme, { title: "生物识别锁", value: "未启用", chev: false });
  p5Divider(c2, 0, 60, 350, theme);
  p5Row(c2, 0, 61, 350, 52, theme, { title: "解锁账本", value: "本机可用", chev: false });
}
function buildHelp(theme, x, y) {
  const T = P5TH[theme];
  const b = shell("信息页 · 帮助与反馈 · " + theme + " · 390×784", x, y, theme, "帮助与反馈");
  let cy = p5SecTitle(b, 60, theme, "使用要点");
  const c1 = p5Card(b, 20, cy, 350, 214, theme, "card-使用要点");
  para(c1, 18, 8, 314, theme, "① 记：底部中央「记」进入 AI 记账，说一句话即可解析，确认后才落库；也可以手动选类目。", 12, T.muted, 26);
  para(c1, 18, 42, 314, theme, "② 流水：查看 / 筛选 / 编辑 / 删除；右上角「查账」用一句话问账本（金额与笔数全部本地计算）。", 12, T.muted, 26);
  para(c1, 18, 76, 314, theme, "③ 月报 / 预算：查看当月收支、分类占比、12 个月趋势与预算进度。", 12, T.muted, 26);
  para(c1, 18, 110, 314, theme, "④ 导入 / 导出：账单导入与账本导出 / 恢复都在「我的 → 导入 / 导出」。", 12, T.muted, 26);
  para(c1, 18, 144, 314, theme, "⑤ 数据只存本机：账本不进系统云备份、无账号、无埋点。", 12, T.muted, 26);
  cy += 214 + 4;
  cy = p5SecTitle(b, cy, theme, "反馈渠道");
  const c2 = p5Card(b, 20, cy, 350, 84, theme, "card-反馈渠道");
  para(c2, 18, 8, 314, theme, "内测反馈渠道（占位常量，渠道确定后替换）：本轮不接后端、不收集任何数据、不上传任何账本内容。", 12, T.muted, 28);
}
function buildVersion(theme, x, y) {
  const T = P5TH[theme];
  const b = shell("信息页 · 版本更新 · " + theme + " · 390×784", x, y, theme, "版本更新");
  const c1 = p5Card(b, 20, 64, 350, 184, theme, "card-版本");
  p5Row(c1, 0, 8, 350, 52, theme, { title: "版本号（versionName）：0.1.1", chev: false });
  p5Divider(c1, 0, 60, 350, theme);
  p5Row(c1, 0, 61, 350, 52, theme, { title: "构建号（versionCode）：2", chev: false });
  p5Divider(c1, 0, 113, 350, theme);
  p5Row(c1, 0, 114, 350, 60, theme, { title: "构建变体：release", sub: "AI 模式：模式 B（用户自带 DeepSeek API Key）", chev: false });
  para(b, 20, 266, 350, theme, "本版本不联网检查更新，也不做应用内下载安装，因此不显示「已是最新」。", 12, T.muted, 30);
}
function buildAbout(theme, x, y) {
  const T = P5TH[theme];
  const b = shell("信息页 · 关于 · " + theme + " · 390×784", x, y, theme, "关于");
  const c1 = p5Card(b, 20, 64, 350, 144, theme, "card-品牌");
  mkText(c1, "Bookkeeper", 18, 14, 15, 400, T.ink, false);
  para(c1, 18, 44, 314, theme, "纯本地账本：账本只存本机、不参与系统云备份、无账号、无埋点；除你主动点击 AI 记账 / 预算建议 / 查账时发送的输入文本外，不会有任何账务数据离开设备。", 12, T.muted, 26);
  let cy = p5SecTitle(b, 224, theme, "依赖与开源许可");
  const c2 = p5Card(b, 20, cy, 350, 100, theme, "card-开源许可");
  para(c2, 18, 8, 314, theme, "AndroidX（core-ktx / appcompat / activity-ktx，Apache-2.0）；JUnit 与 Robolectric 仅测试期使用，不进入运行时。未引入 Material Components、Compose、图表库或图片库。", 12, T.muted, 30);
  const c3 = p5Card(b, 20, cy + 116, 350, 112, theme, "card-链接");
  p5Row(c3, 0, 8, 350, 52, theme, { title: "隐私声明（隐私与安全）" });
  p5Divider(c3, 0, 60, 350, theme);
  p5Row(c3, 0, 61, 350, 52, theme, { title: "版本信息" });
}
function buildLock(theme, x, y) {
  const T = P5TH[theme];
  const b = p5New(P, "安全锁 Lock · " + theme + " · 390×784", x, y, theme);
  mkInstance("状态栏", b, 0, 0, theme);
  mkEllipse(b, 163, 200, 64, T.sec, "lock-circle");
  p5LockGlyph(b, 180, 217, 30, theme);
  const t = mkText(b, "账本已锁定", 0, 288, 22, 700, T.ink, false); t.resize(390, 26); t.align = "center";
  const s = mkText(b, "通过生物识别验证后才能进入", 0, 320, 12, 400, T.muted, false); s.resize(390, 16); s.align = "center";
  p5Btn(b, 24, 420, 342, theme, "验证", true, 48);
}
try {
  const XS = [1320, 1760, 2200, 2640];
  buildPermissions("Light", XS[0], YL2); buildHelp("Light", XS[1], YL2); buildVersion("Light", XS[2], YL2); buildAbout("Light", XS[3], YL2);
  buildLock("Light", 3080, YL2);
  buildPermissions("Dark", XS[0], YD2); buildHelp("Dark", XS[1], YD2); buildVersion("Dark", XS[2], YD2); buildAbout("Dark", XS[3], YD2);
  buildLock("Dark", 3080, YD2);
  for (const _n of P5.created) { const _b = P.children.find(c => c.name === _n); if (_b && _n.indexOf("安全锁") < 0) { p5ShiftBelowStatusBar(_b); } }
} catch (e) { P5.errors.push(String(e).slice(0, 300)); }
return { created: P5.created, errors: P5.errors, boards: P.children.length };
