// 0.1.2 整改 · K7：`04 · Notes` 板第 5 节「仍未确定的设计项」7 条旧条目清理
// 依据：UI 2.0 P3 / P4 / P5 已定结论 + 本轮 0.1.2 整改（分类色 token 落地）
const enc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "<" + ch.charCodeAt(0).toString(16).padStart(4, "0") + ">");
const _pgs = penpotUtils.getPages();
const pg = _pgs.find(p => String(p.name).indexOf("Notes") >= 0);
await penpot.openPage(penpotUtils.getPageById(pg.id));
const P = penpot.currentPage.root;
const out = { done: [], missed: [], errors: [], boardW: 0 };

const NEW = {
  767: "5 · 旧「仍未确定的设计项」清理（2026-09-25 · 0.1.2 UI Sync 前置整改）",
  797: "· 余额调整弹窗：已确定并出板（P5 A1，按 HomeActivity 真实 AlertDialog）；「记账确认页」已失效（AI 记账页 P3 确定的候选确认版式，无独立确认页）。",
  819: "· 我的二级页：已确定并出板（P5 B1–B11：账号 / 个人信息、设置、导入 / 导出、隐私与安全、信息页、安全锁）。",
  841: "· 月报「收入」「总览」分段：已失效（P4 Owner 决策：月报只保留「支出」消费分析，不恢复收入 / 总览；Android 亦无这两个分段）。",
  863: "· 导入结果界面：已确定（P3 账单导入 · 成功 / 失败；Android `import_done` 汇总 + `import_error` 失败态）。",
  885: "· 「我的」页 ID 占位值：已失效（不再展示任何账号 ID）；昵称默认 Bookkeeper 由账号页真实提供并可修改。",
  907: "· 分类色：已确定（cat_food / cat_transport / cat_shopping / cat_daily / cat_other；0.1.2 整改已把这 5 个色值落为 Android 语义 token）。",
  929: "· 分类九宫格逐项核对：已失效（P3 记账页按 Android CategorySeed 真实一级类目出板，旧参考图口径作废）。",
};

function walk(shape) {
  if (shape.type === "text") {
    const y = Math.round(shape.y);
    const want = NEW[y];
    if (want != null) {
      const cur = String(shape.characters || "");
      if (cur.indexOf("已确定") >= 0 || cur.indexOf("已失效") >= 0) { return; }
      shape.characters = want;
      out.done.push("y" + y + "|" + enc(shape.name));
    }
  }
  if (shape.children) { for (const c of shape.children) { walk(c); } }
}
for (const b of P.children) {
  out.boardW = Math.round(b.width);
  try { walk(b); } catch (e) { out.errors.push(String(e).slice(0, 200)); }
}
// 复核：第 5 节文本是否已无「未确定」表述
const left = [];
function scan(shape) {
  if (shape.type === "text") {
    const y = Math.round(shape.y);
    if (y >= 740 && y <= 1000) {
      const t = String(shape.characters || "");
      if (t.indexOf("未确定") >= 0 || t.indexOf("未做") >= 0) { left.push("y" + y + "|" + enc(t.slice(0, 40))); }
    }
  }
  if (shape.children) { for (const c of shape.children) { scan(c); } }
}
for (const b of P.children) { scan(b); }
out.staleLeft = left.length;
out.staleSample = left.join(" ~ ");
return out;
