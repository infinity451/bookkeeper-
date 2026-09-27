import os, re, sys, io
sys.stdout.reconfigure(encoding='utf-8')
UI = r"D:\Learn\bookkeeper\android\app\src\main\java\com\bookkeeper\app\ui"
TEST = r"D:\Learn\bookkeeper\android\app\src\test\java\com\bookkeeper\app\ui"
OUT = r"D:\Learn\bookkeeper\review\0.1.2-remediation\closure-01\SETTINGROWS-CALLSITE-AUDIT.md"
os.makedirs(os.path.dirname(OUT), exist_ok=True)

def extract_calls(path, src, start=0):
    """return list of (lineno, argtext) for SettingRows.row( occurrences"""
    res = []
    for m in re.finditer(r'SettingRows\.row\(', src):
        i = m.end(); depth = 1
        while i < len(src) and depth:
            if src[i] == '(': depth += 1
            elif src[i] == ')': depth -= 1
            i += 1
        lineno = src[:m.start()].count('\n') + 1
        res.append((lineno, src[m.end():i-1]))
    return res

rows = []
for d in (UI, TEST):
    for fn in sorted(os.listdir(d)):
        if not fn.endswith('.kt'): continue
        src = io.open(os.path.join(d, fn), encoding='utf-8').read()
        for lineno, args in extract_calls(os.path.join(d, fn), src):
            has_onclick = bool(re.search(r'\bonClick\s*=', args))
            onnull = bool(re.search(r'\bonClick\s*=\s*null', args))
            wc = re.search(r'\bwithChevron\s*=\s*(\w+)', args)
            explicit = wc.group(1) if wc else None
            # resolve auto rule: withChevron ?: (onClick != null)
            eff = explicit if explicit in ('true', 'false') else ('true' if (has_onclick and not onnull) else 'false')
            rows.append(dict(file=fn, line=lineno, explicit=explicit,
                             onclick=('none' if not has_onclick else ('null' if onnull else 'lambda')),
                             effective=eff))

print(f"call sites found: {len(rows)}")
bad = [r for r in rows if r['effective'] == 'true' and r['onclick'] != 'lambda']
print("rows drawing chevron without onClick:", bad if bad else "none")

lines = []
lines.append("# SettingRows.row 调用点 Chevron 审计（F-012-4 · 0.1.2 UI Sync 前置整改 Closure 01）\n")
lines.append("> 规则：`withChevron == null`（默认）时为**自动**——仅当 `onClick != null` 才绘制箭头。")
lines.append("> 生效值 = `withChevron ?: (onClick != null)`（`SettingRows.kt:153`）。\n")
lines.append(f"- 调用点总数：**{len(rows)}**（主代码 {sum(1 for r in rows if r['file'] != 'P4ProfilePagesUiTest.kt')} + 测试 1）")
lines.append(f"- 未显式传 `withChevron` 的调用点：**{sum(1 for r in rows if r['explicit'] is None)}**（全部走自动规则）")
lines.append(f"- **绘制箭头但无 `onClick` 的调用点：{len(bad)}**（期望 0）\n")
lines.append("| # | 文件 | 行 | withChevron 显式 | onClick | 生效箭头 |")
lines.append("|---|---|---|---|---|---|")
for i, r in enumerate(rows, 1):
    lines.append(f"| {i} | `{r['file']}` | {r['line']} | {r['explicit'] or '（未传→自动）'} | {r['onclick']} | "
                 f"{'✅ 有' if r['effective']=='true' else '— 无'} |")
lines.append("")
lines.append("## 结论\n")
if bad:
    lines.append("❌ 存在「绘制箭头但不可点击」的例外，见上表。")
else:
    lines.append("✅ **全部调用点均满足**：凡绘制箭头的行都传入了 `onClick`（真实可点击）；")
    lines.append("凡静态展示行（权限条目 / 锁状态 / 本机账本 / 头像 / 昵称等）均未绘制箭头。")
    lines.append("`res/layout/` 中唯一手写箭头为 `activity_home.xml` 的「本月预算」卡（整卡 `clickable=true`），语义一致。")
io.open(OUT, 'w', encoding='utf-8', newline='\n').write("\n".join(lines))
print("wrote", OUT)
