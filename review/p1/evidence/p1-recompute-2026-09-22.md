# P1 取证复核记录（生成于 2026-09-22 18:50:52，只读）

> 本文件记录**本次回溯时重新执行/独立复算的校验**，用于区分「P1 当时记录」「Reviewer 第三方记录」与「当前可复算事实」。

## 1. P1 提交（aab54f5）关键事实复算

```
版本号：
// 当前版本 0.1.1（0.1.1 任务书 v4.1 §5-18：versionCode 1 → 2、versionName 0.1.0 → 0.1.1）。
versionCode = 2
versionName = "0.1.1"
<activity> 计数：P0 收口 = 11 ； P1 = 17
exported="false" 计数（P1）：16
测试类文件数：P0 = 42 ； P1 = 48 （差 +6）
```

## 2. P1 归档测试日志（repo:evidence/android-0.1.1/tests-0.1.1-p1.log）

- 大小：4633 bytes ｜ 修改时间：2026-09-18 10:15:45
- 工作区文件 SHA-256：`E7303753F71AED479CB1CDDD2F1E97FD6771EC76D5EF6BDD92EEDFE6E0766C40`
- 与 P1 提交内的 blob 是否一致：git blob(工作区) = `02fbbd92b69165da135c7173b68bb3d0c603f86f` ／ git blob(aab54f5) = `02fbbd92b69165da135c7173b68bb3d0c603f86f`
- P1 之后的修改提交：`[]`（空 = 未改动）

日志末行（原文）：
```
> Task :app:testDebugUnitTest

BUILD SUCCESSFUL in 3m 34s
29 actionable tasks: 29 executed
```

> ⚠️ 该日志为 Gradle 控制台输出，**不含**「48 / 221 / 0 / 0 / 4」计数行；计数只能由 per-test XML 或该行以下的独立统计得出。

## 3. P1 记录（PROGRESS）是否被改写

见 `evidence/p1-section-vs-current.md`：P1 收口（commit `3fc08b4`）的 P1 节与当前工作区 P1 节**正文逐字一致**。

## 4. P1 提交是否触碰禁改区域（core / data-db / DraftStore / Web / iOS）

```
(空：P1 提交未改动 core/**、data/db/**、DraftStore.kt、Web(app/ tests/)、iOS(ios/) )
```

冻结资产校验脚本存在性（P1 期间是否运行需看日志，本 Bundle 不做结论）：
```
ios/tools/verify_frozen_assets.py exists = True
```

## 5. repo:evidence/android-0.1.1/ 在 P1 之后新增的文件（证明当前目录 ≠ P1 状态）
```
0915bd6|2026-09-19 09:12:12 +0800|Android 0.1.1 P5 最终收口：最终测试 257/0/0/4 + Release APK 与 SHA-256 登记 + 交付证据 + 文档收口
3b9fab5|2026-09-18 23:54:15 +0800|Android 0.1.1 P4 其余页面 UI 2.0：共享视觉基座 + 首页/月报/流水/预算/记/我的完成重构（含自绘图表）+ 修复手动记账入口回归
cba38dd|2026-09-18 20:31:15 +0800|P3 测试稳定性修复：消除 SettingsUiTest 间歇性 Robolectric teardown race（产品代码零改动）
7683034|2026-09-18 18:43:10 +0800|Android 0.1.1 P3 首页完整 UI 重构：4 个可独立显隐模块（余额/本月支出/预算/近期流水）+ 移除 AI 卡片
b2ea857|2026-09-18 14:20:49 +0800|Android 0.1.1 P2 入口收敛：流水页删导入并加右上角查账、AI 记账页删 5 个跳转
```

## 6. P0 Bundle 完整性复核（本任务要求：P0 Bundle 未发生任何变化）

- P0 Bundle 清单文件数：19
- 缺失：0 ；SHA-256 发生变化：0
- 结论：**P0 Bundle 内容未发生变化**（逐文件 SHA-256 全部一致）。

> 排序口径说明（重要）：P0-FREEZE.md 记录的「聚合 SHA-256」是其生成脚本按 `Get-ChildItem` 的 **FullName 文化序** 拼接得出；
> 本次复核按**相对路径序**重算，得到的聚合值不同（`FEE5AA4158C438AA0C56724091A3FC6A46E223E5E169844063B524865585AC40` vs 记录值 `A18AB48A157B65DBF40419175DCBDCAF8576F6581B637E6AFD2FBBA98BE9589C`）。
> 二者**不可直接比较**：属**排序口径差异**，不是内容变化。**完整性判据应以逐文件 SHA-256 为准（本次 0 changed）**；
> 本 P1 Bundle 已改用**相对路径 Ordinal 升序**作为唯一排序规则，并在 Freeze 中注明。

## 7. P1 → 当前：相关文件的后续变化（提示「当前 ≠ P1」）

### android/app/build.gradle.kts
```
(P1 之后无提交改动)
```
### android/app/src/main/java/com/bookkeeper/app/ui/ProfileActivity.kt
```
3b9fab5|2026-09-18 23:54:15 +0800|Android 0.1.1 P4 其余页面 UI 2.0：共享视觉基座 + 首页/月报/流水/预算/记/我的完成重构（含自绘图表）+ 修复手动记账入口回归
```
### android/app/src/main/java/com/bookkeeper/app/data/prefs/LocalPrefs.kt
```
(P1 之后无提交改动)
```
### evidence/android-0.1.1/tests-0.1.1-p1.log
```
(P1 之后无提交改动)
```

## 8. 当前工作区状态（git status --porcelain）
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