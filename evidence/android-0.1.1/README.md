# Android 0.1.1 证据目录

**任务书**：`ANDROID-0.1.1-TASKBOOK.md` v4（执行唯一基线）
**基线**：Android 0.1.0（`dist/bookkeeper-0.1.0.apk`，commit 427db10）

## 目录约定（随阶段逐步填充，不提前占位）

| 文件 / 目录 | 内容 | 对应验收 |
|---|---|---|
| `baseline-0.1.0-tests.log` | 0.1.0 基线全量单测日志（开工前实测，证明改动前基线为 42 类 / 198 / 0 / 0 / 4） | 开工基线 |
| `tests-0.1.1-final.log` | 0.1.1 全量单测日志（`--rerun-tasks --no-build-cache` 强制真实执行） | §6 自动化 |
| `shots/` | 雷电模拟器 `adb` 截图（浅色 / 深色 × 首页、AI 记账、流水、月报、预算、导入、我的，≥14 张）+ 首页模块全开 / 部分关闭对照图 | §5-2 / §5-3 / §6 视觉证据 |
| `shots/device-info.txt` | `wm size` / `wm density` / `cmd uimode night` / `getprop ro.build.version.release` 原始命令与输出 | §6 视觉证据 |
| `badging-0.1.1.txt` | `aapt dump badging` 全文（versionName 0.1.1 / versionCode 2 / launcher = HomeActivity） | §5-18 / §6 版本取证 |
| `release-build-0.1.1.log` | `:app:clean :app:assembleRelease` 日志（首行即 AI 模式） | §5-18 |
| `apk-sha256-0.1.1.txt` | `dist/bookkeeper-0.1.1.apk` 的 SHA-256 与大小实测 | §5-18 |
| `frozen-assets-0.1.1.log` | `python ios/tools/verify_frozen_assets.py` 输出（证明未触碰冻结资产） | §5-19 |
| `jvm-night/` | `DarkModeRenderTest` 生成的 night 限定符页面渲染图 | §6 视觉证据 |

## 纪律

- 截图与日志必须来自**真实执行**；未实际跑出的证据不得写入本目录。
- 截图内出现的账本数据一律为**演示数据**（非真实用户数据）。
- 本目录只登记结果与原始输出，不含结论性判断；结论写入 `PROGRESS.md`。
