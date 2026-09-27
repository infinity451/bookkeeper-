// P4 只读：32 板文本指纹（算法与 review/ui2-p3/evidence/PENPOT-BOARD-TEXT-FINGERPRINTS.json 一致）
const _pgs = penpotUtils.getPages();
await penpot.openPage(penpotUtils.getPageById(_pgs.find(p => p.name.indexOf("Screens") >= 0).id));
const P = penpot.currentPage.root;
const esc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "\\u" + ch.charCodeAt(0).toString(16).padStart(4, "0"));
function textsOf(s) { const a = []; const w = x => { if (x.type === "text") { a.push(x.characters || ""); } if (x.children) { for (const c of x.children) { w(c); } } }; w(s); return a; }
function sha(s) { let h1 = 0x811c9dc5, h2 = 0x01000193; for (let i = 0; i < s.length; i++) { h1 = (h1 ^ s.charCodeAt(i)) * 16777619 >>> 0; h2 = (h2 + s.charCodeAt(i) * (i + 1)) >>> 0; } return ("00000000" + h1.toString(16)).slice(-8) + ("00000000" + h2.toString(16)).slice(-8); }
const out = { boardCount: P.children.length, boards: [] };
for (const b of P.children) {
  const t = textsOf(b);
  out.boards.push({ key: b.id, name: esc(b.name), w: Math.round(b.width), h: Math.round(b.height), textObjects: t.length, textFnv: sha(t.join("\u0001")) });
}
return out;
