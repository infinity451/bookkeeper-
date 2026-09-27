// P5-B 批 1：查账 Ask / 首页显示内容 HomeModules / 设置 Settings（各 Light/Dark；二级页无底部导航）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById(_pgs.find(p => p.name.indexOf("Screens") >= 0).id));
const P = penpot.currentPage.root;
const YL = 3600, YD = 4500, YL2 = 5500, YD2 = 6400;

function shell(name, x, y, theme, title) {
  const b = p5New(P, name, x, y, theme);
  mkInstance("状态栏", b, 0, 0, theme);
  p5Header(b, theme, title);
  return b;
}
function para(parent, x, y, w, theme, text, size, weight, color, maxChars) { // 手动折行（Penpot 无自动换行）
  const T = P5TH[theme];
  let rest = text, lines = [], guard = 0;
  while (rest.length > 0 && guard++ < 12) { lines.push(rest.slice(0, maxChars)); rest = rest.slice(maxChars); }
  let yy = y;
  for (const ln of lines) { mkText(parent, ln, x, yy, size, weight, color, false); yy += size + 5; }
  return yy;
}

function buildAsk(theme, x, y) {
  const T = P5TH[theme];
  const b = shell("查账 Ask · " + theme + " · 390×784", x, y, theme, "查账");
  para(b, 20, 68, 350, theme, "用一句话问账本，例如：这个月餐饮花了多少 / 近 7 天支出多少", 13, 400, T.muted, 26);
  p5Field(b, 20, 112, 350, theme, "输入你的问题…");
  p5Btn(b, 20, 168, 350, theme, "查一查", true, 48);
  mkText(b, "输入问题开始（金额与笔数由本地查询计算）", 20, 230, 13, 400, T.muted, false);
  para(b, 20, 262, 350, theme, "说明：大模型只负责理解「问什么 / 时间类型」，日期、类目、金额与笔数全部由本地确定性解析与查询产生；不确定时会先请你澄清，绝不猜数字。", 12, 400, T.muted, 27);
}
function buildModules(theme, x, y) {
  const T = P5TH[theme];
  const b = shell("设置 · 首页显示内容 · " + theme + " · 390×784", x, y, theme, "首页显示内容");
  para(b, 20, 64, 350, theme, "只做显隐：开关只影响首页渲染，不改变任何账本数据、查询与计算；改动进入首页立即生效，无需重启。", 12, 400, T.muted, 28);
  const ROWS = [["当前余额", "你自己维护的当前可用金额"], ["本月支出", "本月支出合计（独立于预算进度）"],
    ["预算进度", "本月预算与使用率"], ["近期流水", "最近 5 笔流水"]];
  const card = p5Card(b, 20, 118, 350, 256, theme, "card-模块开关");
  let ry = 8;
  for (const r of ROWS) {
    p5Row(card, 0, ry, 350, 60, theme, { title: r[0], sub: r[1], chev: false });
    p5Switch(card, 294, ry + 18, theme, true);
    ry += 60;
  }
}
function buildSettings(theme, x, y) {
  const T = P5TH[theme];
  const b = shell("设置 Settings · " + theme + " · 390×784", x, y, theme, "设置");
  let cy = p5SecTitle(b, 60, theme, "外观");           // → 100
  const c1 = p5Card(b, 20, cy, 350, 168, theme, "card-外观");
  p5Radio(c1, 18, 12, theme, "跟随系统", true);
  p5Radio(c1, 18, 54, theme, "浅色", false);
  p5Radio(c1, 18, 96, theme, "深色", false);
  p5Note(c1, 14, 132, 314, theme, ["外观只影响本机 UI 呈现，不进账本、不进导出文件。"]);
  cy += 168 + 4;
  cy = p5SecTitle(b, cy, theme, "记账设置");           // +40
  const c2 = p5Card(b, 20, cy, 350, 116, theme, "card-记账设置");
  p5Row(c2, 0, 8, 350, 52, theme, { title: "默认支付方式", value: "现金" });
  p5Note(c2, 14, 60, 314, theme, ["只影响手动记账「新建」时下拉的初始选项：收入固定「其他」，", "导入仍为「其他」，编辑既有流水按原值回填。"]);
  cy += 116 + 4;
  cy = p5SecTitle(b, cy, theme, "AI 设置");
  const c3 = p5Card(b, 20, cy, 350, 300, theme, "card-AI设置");
  mkText(c3, "AI 接入模式（构建期固定，普通用户", 18, 12, 15, 400, T.ink, false);
  mkText(c3, "无需选择）", 18, 32, 15, 400, T.ink, false);
  mkText(c3, "模式 B：用户自带 DeepSeek API Key（临时测试）", 18, 56, 13, 400, T.muted, false);
  mkText(c3, "DeepSeek API Key（只存本机）", 18, 86, 13, 400, T.ink, false);
  p5Field(c3, 18, 108, 314, theme, "粘贴你的 DeepSeek API Key（sk-…）");
  p5Btn(c3, 18, 164, 152, theme, "保存 Key", true, 44);
  p5Btn(c3, 180, 164, 152, theme, "删除 Key", false, 44);
  mkText(c3, "未配置：AI 功能暂不可用（手动记账不受影响）", 18, 220, 12, 400, T.muted, false);
  p5Note(c3, 14, 240, 314, theme, ["Key 只保存在这台设备的应用私有存储里：不上传、不经过网关、", "不写入账本、也不进导出文件。"]);
  cy += 300 + 4;
  cy = p5SecTitle(b, cy, theme, "首页显示内容");
  const c4 = p5Card(b, 20, cy, 350, 116, theme, "card-首页显示内容");
  p5Row(c4, 0, 8, 350, 52, theme, { title: "首页显示内容", value: "已显示 4/4" });
  p5Note(c4, 14, 60, 314, theme, ["只做模块显隐：不改变任何账本数据、查询与计算。"]);
}

try {
  buildAsk("Light", 2200, YL); buildModules("Light", 2640, YL); buildSettings("Light", 3080, YL);
  buildAsk("Dark", 2200, YD); buildModules("Dark", 2640, YD); buildSettings("Dark", 3080, YD);
  for (const _n of P5.created) { const _b = P.children.find(c => c.name === _n); if (_b && _n.indexOf("安全锁") < 0) { p5ShiftBelowStatusBar(_b); } }
} catch (e) { P5.errors.push(String(e).slice(0, 300)); }
return { created: P5.created, errors: P5.errors, boards: P.children.length };
