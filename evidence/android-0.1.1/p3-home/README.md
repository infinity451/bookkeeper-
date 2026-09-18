# Android 0.1.1 · P3 首页 UI 2.0 证据

**范围**：首页完整 UI 重构（4 个可独立显隐模块：当前余额 / 本月支出 / 预算 / 近期流水；移除 AI 助手卡片）。
**取证时间**：2026-09-18 ｜ **构建**：debug 包 `versionName 0.1.1 / versionCode 2`（截图用可调试包，以便注入演示数据）

## 设备信息（原始命令输出）

```
adb -s emulator-5554 shell getprop ro.build.version.release  → 9
adb -s emulator-5554 shell getprop ro.build.version.sdk      → 28
adb -s emulator-5554 shell wm size                          → Physical size: 1440x2560
adb -s emulator-5554 shell wm density                       → Physical density: 640      （≈ 360×640dp）
adb -s emulator-5554 shell cmd uimode night                 → Night mode: yes / no（浅色深色切换实测可用）
adb -s emulator-5554 shell dumpsys package com.bookkeeper.app → versionName=0.1.1 / versionCode=2
```

## 演示数据（**非真实用户数据**）

复用既有取证脚本 `evidence/stage6-6.8/home-v1/seed-demo-data.py`（未改动它），注入口径：
余额 `842650`（¥8,426.50）｜本月总预算 `300000`（¥3,000）｜本月支出合计 `218400`（¥2,184）｜最近 8 笔流水。
脚本运行输出：`seeded: rows=8 spent=218400 budget=300000 balance=842650`。

其它状态的注入方式（只操作模拟器上的 App 私有数据，不改 App 代码）：

- 模块显隐：`run-as com.bookkeeper.app` + base64 写入 `shared_prefs/bookkeeper_local_prefs.xml`（与「首页显示内容」同一键名）；
- 超预算：`sqlite3` 把总预算临时改为 `100000`（取证后已恢复 `300000`）；
- 预算空态：`DELETE FROM budgets`（取证后用同一脚本重新 seed 恢复）。

## 截图清单与各自证明

| 文件 | 状态 | 证明内容 |
|---|---|---|
| `01-light-home-modules.png` | 浅色 · 4 模块全开 | 余额 ¥8,426.50 / 本月支出 ¥2,184 / 预算模块（预算 ¥3,000、已花 ¥2,184、还能花 ¥816、进度条、使用率 72.8%）/ 底部导航 月报·流水·记·预算·我的 |
| `02-light-home-recent.png` | 浅色 · 滚动 | 第 4 个模块「最近」正常渲染（今天 / 昨天 / 09-13 分组 + 类目图标 + 金额），模块间无断裂空白 |
| `03-dark-home-modules.png` | 深色 · 4 模块全开 | 深色下卡片 / 文字 / 进度条 / 导航对比度正常（无「浅字压浅底」） |
| `04-dark-home-recent.png` | 深色 · 滚动 | 深色下近期流水模块正常 |
| `05-dark-home-all-off.png` | 深色 · 4 模块全关 | 统一空态提示「首页模块已全部关闭。可在「我的 → 设置 → 首页显示内容」重新打开。」+ 底部导航仍可用 |
| `06-light-home-all-off.png` | 浅色 · 4 模块全关 | 同上的浅色表现 |
| `07-light-home-partial.png` | 浅色 · 部分关闭（关余额 + 关近期流水） | 任意显隐组合下布局不塌陷、无明显异常空白 |
| `08-light-home-over-budget.png` | 浅色 · **超预算** | 预算 ¥1,000 / 已花 ¥2,184 / 还能花 ¥-1,184 / 进度条满 / 「已超支 · 218.4%」（与 `BudgetService` 一致，未截断负数） |
| `09-jvm-night-home.png` | JVM night 渲染 | `DarkModeRenderTest` 在 `night` 限定符下渲染的真实首页（自动化视觉证据） |
| `10-light-home-budget-unset.png` | 浅色 · **预算空态** | 「未设置预算」+ 已花 / 还能花 均为「—」+ 空进度条；**同时**本月支出仍显示 ¥2,184（证明预算与本月支出互不推算） |

## 日志

- `../tests-0.1.1-p3.log`、`../tests-0.1.1-p3-rerun.log`：P3 全量单测两次连续通过（`--rerun-tasks --no-build-cache`）
- `../release-build-0.1.1-p3.log`：`:app:clean :app:assembleRelease` 构建日志（首行 AI 模式）

## 已知限制（如实）

- 截图使用 **debug** 包（可调试才允许 `run-as` 注入演示数据）；正式分发包为 release，见 `release-build-0.1.1-p3.log` 与 P5 的交付取证。
- 本轮只做首页；其它页面的 UI 2.0 属 P4，未在本次截图范围。
- 「本月支出」与「预算已用」在正常月份数值相同，但**来源不同**（`ReportService` / `BudgetService`），空预算时前者仍显示、后者进入空态（见 `10-*`）。
