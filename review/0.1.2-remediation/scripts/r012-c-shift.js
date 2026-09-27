// 0.1.2 整改 · C 组补板修正：页头/内容整体下移 44px（避开 0–44 状态栏区域，与 P5 修正口径一致）
// 只作用于本轮新增的 C 组板（查账 Ask 四态 / 隐私与安全 Security · 门禁计数非零）；安全锁板无页头，不参与
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById((_pgs.find(p => p.name.indexOf("Screens") >= 0) || _pgs[2]).id));
const P = penpot.currentPage.root;
const done = [];
for (const b of P.children) {
  const nm = String(b.name || "");
  const isC = nm.indexOf("查账 Ask · 结果") === 0 || nm.indexOf("查账 Ask · 需澄清") === 0 ||
    nm.indexOf("查账 Ask · 暂不支持") === 0 || nm.indexOf("查账 Ask · 查询失败") === 0 ||
    nm.indexOf("隐私与安全 Security · 门禁计数非零") === 0;
  if (!isC || b.y < 7000) { continue; }
  const before = (b.children || [])[0] ? Math.round((b.children || [])[0].y - b.y) : null;
  p5ShiftBelowStatusBar(b, 44);
  const after = (b.children || [])[0] ? Math.round((b.children || [])[0].y - b.y) : null;
  done.push(nm + "|firstChildY " + before + "->" + after);
}
return { shifted: done.length, detail: done.join(" ;; ") };
