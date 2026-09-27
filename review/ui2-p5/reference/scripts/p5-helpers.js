// P5 共享构建工具（与 Android PNG 基线同源的样式契约：SettingRows / themes.xml 的 UI 2.0 样式）
const P5TH = {
  Light: { bg: "#F5F6F3", surface: "#FFFFFF", ink: "#1F2328", muted: "#6B7280", field: "#F1F3EF",
    primary: "#1F7A54", onPrimary: "#FFFFFF", sec: "#EDF1EE", outline: "#E3E7E3",
    catBg: "#DBEFE2", catInk: "#0F3320", danger: "#C0392B", gradEnd: "#2E9E6E", tileGreen: "#E3F6EC" },
  Dark: { bg: "#121417", surface: "#1A1D1B", ink: "#E8EAED", muted: "#A6ADB4", field: "#22261F",
    primary: "#8FD6AE", onPrimary: "#0B1F14", sec: "#262B28", outline: "#333A36",
    catBg: "#1C3126", catInk: "#CFEBD9", danger: "#F08A7E", gradEnd: "#2F8F68", tileGreen: "#1E3A2C" }
};
const P5 = { created: [], errors: [] };

function p5New(P, name, x, y, theme) {
  for (const o of P.children.slice()) { if (o.name === name) { o.remove(); } }
  const T = P5TH[theme];
  const b = mkBoard(P, x, y, 390, 784, T.bg, 0, name);
  b.clipContent = true;
  P5.created.push(name);
  return b;
}
function p5Header(b, theme, title) {
  const T = P5TH[theme];
  mkText(b, "返回", 16, 20, 14, 400, T.primary, false);
  mkText(b, title, 58, 16, 20, 700, T.ink, false);
}
function p5SecTitle(b, y, theme, text) { // SettingRows.sectionTitle：13sp muted，padding 4/18/6
  const T = P5TH[theme];
  mkText(b, text, 24, y + 18, 13, 400, T.muted, false);
  return y + 40;
}
function p5Card(b, x, y, w, h, theme, name) {
  const T = P5TH[theme];
  return mkBoard(b, x, y, w, h, T.surface, 18, name || "card");
}
function p5Divider(parent, x, y, w, theme) {
  mkRect(parent, x + 12, y, w - 12, 1, P5TH[theme].outline, 0, "divider");
}
function p5Row(parent, x, y, w, h, theme, o) {
  const T = P5TH[theme];
  const twoLine = !!o.sub;
  const ty = twoLine ? y + 12 : y + (h - 20) / 2;
  mkText(parent, o.title, x + 12, ty, 15, 400, T.ink, false);
  if (o.sub) { mkText(parent, o.sub, x + 12, ty + 20, 12, 400, T.muted, false); }
  if (o.value) { const t = mkText(parent, o.value, x + w - (o.chev === false ? 12 : 34) - 120, ty + 1, 13, 400, T.muted, false); t.resize(120, 16); t.align = "right"; }
  if (o.chev !== false) {
    const inst = mkInstance("Icon/右箭头", parent, x + w - 28, y + (h - 16) / 2, theme);
    inst.resize(16, 16);
    const g = findDesc(inst, "右侧") || inst;
    try { setTreeColor(g, T.muted); } catch (e) { P5.errors.push("chev recolor: " + e); }
  }
}
function p5Note(parent, x, y, w, theme, lines) { // 12sp muted，行高 17，上下各 10
  const T = P5TH[theme];
  let yy = y + 10;
  for (const ln of lines) { mkText(parent, ln, x + 4, yy, 12, 400, T.muted, false); yy += 17; }
  return yy + 10;
}
function p5Field(parent, x, y, w, theme, hint, h) {
  const T = P5TH[theme];
  const hh = h || 44;
  mkRect(parent, x, y, w, hh, T.field, 12, "field");
  // 注意：Penpot 不接受空字符串文本（P3 已记录「不建空文本对象」），故 hint 为空时只画底框
  if (hint) { mkText(parent, hint, x + 12, y + (hh - 16) / 2, 14, 400, T.muted, false); }
}
function p5Btn(parent, x, y, w, theme, label, primary, h) {
  const T = P5TH[theme];
  const hh = h || 48;
  const c = mkBoard(parent, x, y, w, hh, primary ? T.primary : T.sec, 14, "btn-" + label);
  const t = mkText(c, label, 0, (hh - 16) / 2, 15, 700, primary ? T.onPrimary : T.ink, false);
  t.resize(w, 16); t.align = "center";
}
function p5Switch(parent, x, y, theme, checked) { // SwitchCompat 真实控件（本主题 token 映射）
  const T = P5TH[theme];
  mkRect(parent, x, y, 44, 24, checked ? T.primary : T.outline, 12, "switch-track" + (checked ? "-on" : "-off"));
  mkEllipse(parent, checked ? x + 22 : x + 2, y + 2, 20, checked ? T.onPrimary : T.surface, "switch-thumb");
}
function p5Radio(parent, x, y, theme, label, checked) { // 单选行（外观三选一）
  const T = P5TH[theme];
  const c = penpot.createEllipse();
  c.resize(20, 20); c.fills = checked ? [{ fillColor: T.surface, fillOpacity: 1 }] : [{ fillColor: T.surface, fillOpacity: 1 }];
  c.strokes = [{ strokeColor: checked ? T.primary : T.muted, strokeOpacity: 1, strokeWidth: 2, strokeAlignment: "center" }];
  c.name = "radio" + (checked ? "-on" : "-off");
  parent.appendChild(c); c.x = parent.x + x; c.y = parent.y + y;
  if (checked) { mkEllipse(parent, x + 5, y + 5, 10, T.primary, "radio-dot"); }
  mkText(parent, label, x + 28, y + 2, 15, 400, T.ink, false);
}
function p5Nav(b, theme) { mkInstance("导航/底部导航栏（设计稿）", b, 0, 712, theme); }
// B 页页头修正：状态栏占 0–44，页头与内容整体下移 44px（避开状态栏区域）
function p5ShiftBelowStatusBar(b, dy) {
  const d = dy == null ? 44 : dy;
  for (const c of b.children.slice()) {
    if ((c.name || "").indexOf("页面 / 状态栏") === 0) { continue; }
    c.y = c.y + d;
  }
}
function p5Scrim(b, theme, opacity) {
  const r = penpot.createRectangle();
  r.resize(390, 784);
  r.fills = [{ fillColor: "#000000", fillOpacity: opacity == null ? 0.45 : opacity }];
  r.name = "scrim";
  b.appendChild(r); r.x = b.x; r.y = b.y;
  return r;
}
function p5X(parent, lx) { return Math.round(parent.x + lx); }
function p5LockGlyph(parent, x, y, size, theme) { // 安全锁图标（Android ic_p4_lock 的近似矢量，登记为近似资产）
  const T = P5TH[theme];
  const s = size, svg = '<svg xmlns="http://www.w3.org/2000/svg" width="' + s + '" height="' + s + '" viewBox="0 0 24 24">' +
    '<path d="M8 10V7a4 4 0 0 1 8 0v3" fill="none" stroke="' + T.primary + '" stroke-width="2" stroke-linecap="round"/>' +
    '<rect x="5" y="10" width="14" height="10" rx="2.5" fill="' + T.primary + '"/></svg>';
  const wrap = penpot.createBoard();
  wrap.name = "icon-lock";
  wrap.fills = []; wrap.clipContent = false;
  wrap.resize(s, s);
  const g = penpot.createShapeFromSvg(svg);
  wrap.appendChild(g); g.x = wrap.x; g.y = wrap.y;
  parent.appendChild(wrap); wrap.x = parent.x + x; wrap.y = parent.y + y;
  return wrap;
}
