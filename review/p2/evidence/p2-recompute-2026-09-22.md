# P2 取证复核记录（生成于 2026-09-22 19:39:13，只读）

> 记录**本次回溯重新执行的校验**，用于区分「P2 当时记录」「Reviewer 第三方记录」与「当前可复算事实」。

## 1. P2 提交（b2ea857）范围与关键事实

```
b2ea857ffbb10f44e5d9f911101298e89fcda01f|2026-09-18 14:20:49 +0800|Bookkeeper Dev|Android 0.1.1 P2 入口收敛：流水页删导入并加右上角查账、AI 记账页删 5 个跳转
10 files changed, 237 insertions(+), 79 deletions(-)
版本号（P2 提交内）：// 当前版本 0.1.1（0.1.1 任务书 v4.1 §5-18：versionCode 1 → 2、versionName 0.1.0 → 0.1.1）。 ; versionCode = 2 ; versionName = "0.1.1"
```

P2 提交的完整文件清单与增删行数：
```
46	0	PROGRESS.md
3	15	android/app/src/main/java/com/bookkeeper/app/ui/AiEntryActivity.kt
4	2	android/app/src/main/java/com/bookkeeper/app/ui/LedgerListActivity.kt
1	46	android/app/src/main/res/layout/activity_ai_entry.xml
31	13	android/app/src/main/res/layout/activity_ledger_list.xml
0	3	android/app/src/main/res/values/strings.xml
45	0	android/app/src/test/java/com/bookkeeper/app/ai/AiEntryActivityTest.kt
37	0	android/app/src/test/java/com/bookkeeper/app/ui/LedgerUiTest.kt
2	0	android/app/src/test/java/com/bookkeeper/app/ui/SecurityUiTest.kt
68	0	evidence/android-0.1.1/tests-0.1.1-p2.log
```

## 2. 任务书在 P2 期间是否变化（3fc08b4..b2ea857）
```
(空：P2 未改任务书；执行基线 = v4.2 @3fc08b4)
```

## 3. P2 是否触碰禁改区域
```
(空：未触碰 core/**、data/**、assets、build.gradle.kts、AndroidManifest、Web(app/ tests/)、iOS(ios/))
```

SecurityActivity 及其布局是否在 P2 diff 中：
```
(不在 diff：P2 未改动 SecurityActivity 与其布局 —— 与 P2 记录「未做任何改动」一致)
```

## 4. P2 归档测试日志（repo:evidence/android-0.1.1/tests-0.1.1-p2.log）

- 大小：4633 bytes ｜ 修改时间：2026-09-18 14:06:21
- 工作区 SHA-256：`A7BD5F5D6F932EF7AD6B24C4A2E6E7E255BEA6BE2442B3968D5BAFC578BDEB85`
- blob 一致性：工作区 `ddb66c3ddc9ab696fff8e240827fc1583ccca748` ／ b2ea857 `ddb66c3ddc9ab696fff8e240827fc1583ccca748`
- P2 之后的修改提交：`[]`（空 = 未改动）

日志末行：
```
> Task :app:testDebugUnitTest

BUILD SUCCESSFUL in 2m 27s
29 actionable tasks: 29 executed
```

> ⚠️ 该日志为 Gradle 控制台输出，**不含**「48 / 223 / 0 / 0 / 4」计数行；计数依赖 per-test XML（未归档）或 Reviewer 的 XML 统计（见 eviewer-p2-excerpt.md）。

## 5. 测试方法计数（`@Test` 注解）与 XML 报告的差值

```markdown
# P1 / P2 测试方法计数（从 git 独立复算）

| commit | 阶段 | 测试文件数 | `@Test` 注解数 |
|---|---|---|---|
| `4b2de9f` | P0 收口 | 47 | **197** |
| `aab54f5` | P1 | 53 | **220** |
| `b2ea857` | P2 | 53 | **222** |

## 与归档/Reviewer 记录的关系（事实，不下结论）

- P0：PROGRESS 记录 42 类 / 198 tests；`@Test` 注解数见上表。
- P1：PROGRESS 记录 48 类 / 221 tests；`@Test` 注解数见上表。
```

## 6. P0 / P1 Bundle 完整性复核（本任务要求：不得变化）

- P0 Bundle：清单 19 文件 ／ 缺失 0 ／ SHA-256 变化 0
- P1 Bundle：清单 33 文件 ／ 缺失 0 ／ SHA-256 变化 0
- 结论：**P0 / P1 Bundle 内容均未发生变化**（逐文件 SHA-256 全部一致）。

## 7. P2 → 当前：P2 涉及文件的后续变化（提示「当前 ≠ P2」）

### android/app/src/main/java/com/bookkeeper/app/ui/AiEntryActivity.kt
```
3b9fab5|2026-09-18 23:54:15 +0800|Android 0.1.1 P4 其余页面 UI 2.0：共享视觉基座 + 首页/月报/流水/预算/记/我的完成重构（含自绘图表）+ 修复手动记账入口回归
```
### android/app/src/main/java/com/bookkeeper/app/ui/LedgerListActivity.kt
```
3b9fab5|2026-09-18 23:54:15 +0800|Android 0.1.1 P4 其余页面 UI 2.0：共享视觉基座 + 首页/月报/流水/预算/记/我的完成重构（含自绘图表）+ 修复手动记账入口回归
```
### android/app/src/main/res/layout/activity_ai_entry.xml
```
3b9fab5|2026-09-18 23:54:15 +0800|Android 0.1.1 P4 其余页面 UI 2.0：共享视觉基座 + 首页/月报/流水/预算/记/我的完成重构（含自绘图表）+ 修复手动记账入口回归
```
### android/app/src/main/res/layout/activity_ledger_list.xml
```
3b9fab5|2026-09-18 23:54:15 +0800|Android 0.1.1 P4 其余页面 UI 2.0：共享视觉基座 + 首页/月报/流水/预算/记/我的完成重构（含自绘图表）+ 修复手动记账入口回归
```
### android/app/src/main/res/values/strings.xml
```
3b9fab5|2026-09-18 23:54:15 +0800|Android 0.1.1 P4 其余页面 UI 2.0：共享视觉基座 + 首页/月报/流水/预算/记/我的完成重构（含自绘图表）+ 修复手动记账入口回归
7683034|2026-09-18 18:43:10 +0800|Android 0.1.1 P3 首页完整 UI 重构：4 个可独立显隐模块（余额/本月支出/预算/近期流水）+ 移除 AI 卡片
```
### evidence/android-0.1.1/tests-0.1.1-p2.log
```
(P2 之后无提交改动)
```

## 8. 当前工作区状态与活文档状态
```
M BLOCKED.md
 M PROGRESS.md
 M Reviewer.md
?? "Bookkeeper App Icon \350\256\276\350\256\241\357\274\210\346\265\243\347\206\212\350\236\215\345\220\210\357\274\211.png"
?? "Bookkeeper App Icon \350\256\276\350\256\241\357\274\210\346\265\243\347\206\212\350\236\215\345\220\210\357\274\2112.png"
?? "Bookkeeper App Icon \350\256\276\350\256\241\357\274\210\346\265\243\347\206\212\350\236\215\345\220\210\357\274\2113.png"
?? "Bookkeeper App Icon \350\256\276\350\256\241\357\274\210\346\265\243\347\206\212\350\236\215\345\220\210\357\274\2114.png"
?? "ChatGPT Image 2026\345\271\2649\346\234\21017\346\227\245 19_52_05.png"
?? "ChatGPT Image 2026\345\271\2649\346\234\21017\346\227\245 20_11_56.png"
?? "ChatGPT Image 2026\345\271\2649\346\234\21018\346\227\245 16_16_40.png"
?? "ChatGPT Image 2026\345\271\2649\346\234\21018\346\227\245 21_14_20.png"
?? IOS-DEV-WITHOUT-MAC-RESEARCH.md
?? UI-2.0-TASKBOOK.md
?? UI-FIX-TASKBOOK.md
?? review/
```
- `repo:Reviewer.md`（活文档）：mtime 2026-09-22 18:57:14 ｜ size 307738 ｜ SHA-256 1B5B32F153A7B0B83BA62B81F4F9C798B89DF34B7A65A2F5B1C067FBB868CD14
- 该文件由**外部 Reviewer 进程**持续写入；本 Bundle 只冻结其 P2 条目的**时间点快照**。