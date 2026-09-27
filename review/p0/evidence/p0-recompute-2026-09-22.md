# P0 取证复核记录（生成于 2026-09-22 18:01:01，只读）

> 本文件记录**本次回溯时重新执行的校验**，用于区分「P0 当时记录」与「当前可复算事实」。

## 1. 基线 APK（dist/bookkeeper-0.1.0.apk）SHA-256 复算

- 文件：D:\Learn\bookkeeper\dist\bookkeeper-0.1.0.apk
- 大小：2898244 bytes ｜ 修改时间：2026-09-13 01:30:27
- **本次复算 SHA-256 = `53979D98A6C1551919C9EF14546C21997C20F97A7CFAA1E45C80D3391E222E13`**
- P0 记录值 / dist/apk-sha256.txt 登记值：`53979D98A6C1551919C9EF14546C21997C20F97A7CFAA1E45C80D3391E222E13`
- **一致：** True

对照登记行（dist/apk-sha256.txt）：
```
- SHA-256：`53979D98A6C1551919C9EF14546C21997C20F97A7CFAA1E45C80D3391E222E13`
```

## 2. P0 归档文件（evidence/android-0.1.1/）当前状态

- `README.md`：存在，大小 1822 bytes，修改时间 2026-09-17 23:35:33，SHA-256 `505C62F989BEA2663748C0FF23CE1E837E317D5D5460998D272392EE7792812F`
- `baseline-0.1.0-tests.log`：存在，大小 4621 bytes，修改时间 2026-09-17 23:04:08，SHA-256 `3D86160E30A32780AF6D44C597CFC1818D93A0A4A84B2DE2F24F1A3CC2784DFF`

P0 归档日志的构建结论行（原文）：
```

BUILD SUCCESSFUL in 2m 30s
29 actionable tasks: 29 executed
```

## 3. P0 归档文件在 P0 之后是否被修改（git diff --stat 4b2de9f..HEAD -- evidence/android-0.1.1/README.md evidence/android-0.1.1/baseline-0.1.0-tests.log）
```
(空：两个文件自 P0 提交以来未被修改)
```

## 4. evidence/android-0.1.1/ 在 P0 之后新增的文件（git log --diff-filter=A 4b2de9f..HEAD -- evidence/android-0.1.1/）
```
0915bd6|2026-09-19 09:12:12 +0800|Android 0.1.1 P5 最终收口：最终测试 257/0/0/4 + Release APK 与 SHA-256 登记 + 交付证据 + 文档收口
3b9fab5|2026-09-18 23:54:15 +0800|Android 0.1.1 P4 其余页面 UI 2.0：共享视觉基座 + 首页/月报/流水/预算/记/我的完成重构（含自绘图表）+ 修复手动记账入口回归
cba38dd|2026-09-18 20:31:15 +0800|P3 测试稳定性修复：消除 SettingsUiTest 间歇性 Robolectric teardown race（产品代码零改动）
7683034|2026-09-18 18:43:10 +0800|Android 0.1.1 P3 首页完整 UI 重构：4 个可独立显隐模块（余额/本月支出/预算/近期流水）+ 移除 AI 卡片
b2ea857|2026-09-18 14:20:49 +0800|Android 0.1.1 P2 入口收敛：流水页删导入并加右上角查账、AI 记账页删 5 个跳转
aab54f5|2026-09-18 10:28:47 +0800|Android 0.1.1 P1：本机偏好 + 「我的」及二级页面 + 底部导航 + 版本号
```

新增文件（50）：
```
evidence/android-0.1.1/badging-0.1.1.txt
evidence/android-0.1.1/p3-home/01-light-home-modules.png
evidence/android-0.1.1/p3-home/02-light-home-recent.png
evidence/android-0.1.1/p3-home/03-dark-home-modules.png
evidence/android-0.1.1/p3-home/04-dark-home-recent.png
evidence/android-0.1.1/p3-home/05-dark-home-all-off.png
evidence/android-0.1.1/p3-home/06-light-home-all-off.png
evidence/android-0.1.1/p3-home/07-light-home-partial.png
evidence/android-0.1.1/p3-home/08-light-home-over-budget.png
evidence/android-0.1.1/p3-home/09-jvm-night-home.png
evidence/android-0.1.1/p3-home/10-light-home-budget-unset.png
evidence/android-0.1.1/p3-home/README.md
evidence/android-0.1.1/p3-stability/full-run1.log
evidence/android-0.1.1/p3-stability/full-run2.log
evidence/android-0.1.1/p3-stability/full-run3.log
evidence/android-0.1.1/p3-stability/README.md
evidence/android-0.1.1/p3-stability/settings-run1.log
evidence/android-0.1.1/p3-stability/settings-run2.log
evidence/android-0.1.1/p3-stability/settings-run3.log
evidence/android-0.1.1/p4/budget-ai-manual/README.md
evidence/android-0.1.1/p4/budget-ai-manual/shots/dark/dark-ai-entry.png
evidence/android-0.1.1/p4/budget-ai-manual/shots/dark/dark-budget.png
evidence/android-0.1.1/p4/budget-ai-manual/shots/dark/dark-manual-entry.png
evidence/android-0.1.1/p4/budget-ai-manual/shots/light/light-ai-entry.png
evidence/android-0.1.1/p4/budget-ai-manual/shots/light/light-budget.png
evidence/android-0.1.1/p4/budget-ai-manual/shots/light/light-manual-entry.png
evidence/android-0.1.1/p4/budget-ai-manual/shots/zoom/zoom-ai-actions-idle-light.png
evidence/android-0.1.1/p4/budget-ai-manual/shots/zoom/zoom-hero-bar-light.png
evidence/android-0.1.1/p4/screens/01-light-home.png
evidence/android-0.1.1/p4/screens/02-light-report.png
evidence/android-0.1.1/p4/screens/03-light-ledger.png
evidence/android-0.1.1/p4/screens/04-light-ai.png
evidence/android-0.1.1/p4/screens/05-light-budget.png
evidence/android-0.1.1/p4/screens/06-light-profile.png
evidence/android-0.1.1/p4/screens/07-dark-home.png
evidence/android-0.1.1/p4/screens/08-dark-report.png
evidence/android-0.1.1/p4/screens/09-dark-ledger.png
evidence/android-0.1.1/p4/screens/10-dark-ai.png
evidence/android-0.1.1/p4/screens/11-dark-budget.png
evidence/android-0.1.1/p4/screens/12-dark-profile.png
evidence/android-0.1.1/p4/screens/README.md
evidence/android-0.1.1/p4/UI-SPEC.md
evidence/android-0.1.1/release-build-0.1.1-final.log
evidence/android-0.1.1/release-build-0.1.1-p3.log
evidence/android-0.1.1/release-sha256-0.1.1.txt
evidence/android-0.1.1/tests-0.1.1-final.log
evidence/android-0.1.1/tests-0.1.1-p1.log
evidence/android-0.1.1/tests-0.1.1-p2.log
evidence/android-0.1.1/tests-0.1.1-p3.log
evidence/android-0.1.1/tests-0.1.1-p3-rerun.log
```

> 结论：**当前 evidence/android-0.1.1/ 目录不等于 P0 当时的状态**；P0 当时只有 README.md 与 baseline-0.1.0-tests.log 两个文件。

## 5. 项目规则与任务书在 P0 之后的变化

### REVIEW-RULE.md
```
(P0 之后无提交改动)
```
### ANDROID-0.1.1-TASKBOOK.md
```
3fc08b4|2026-09-18 13:03:10 +0800|Android 0.1.1 P1 文档收口：任务书 v4.2 追认 BookkeeperApp.kt 2 行外观接线 + PROGRESS 记录 P1 Reviewer 结论
```
### UI-2.0-TASKBOOK.md
```
(P0 之后无提交改动)
```
### UI-FIX-TASKBOOK.md
```
(P0 之后无提交改动)
```

## 6. 当前工作区状态（git status --porcelain）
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

> P0 记录称「未提交前任遗留的 BLOCKED.md / Reviewer.md 工作区改动」；上表中这两个文件**至今仍为未提交的工作区改动**，与 P0 记录一致。