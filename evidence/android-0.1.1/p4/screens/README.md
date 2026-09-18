# Android 0.1.1 · P4 UI 2.0 页面截图证据

设备：雷电模拟器 Android 9 / API 28，1440×2560 @640dpi（≈360×640dp）；包：debug（`versionName 0.1.1 / versionCode 2`）。
演示数据：沿用既有脚本 `evidence/stage6-6.8/home-v1/seed-demo-data.py` 注入（非真实用户数据）。

| 文件 | 页面 | 说明 |
|---|---|---|
| `01-light-home.png` / `07-dark-home.png` | 首页 | 主色英雄卡（当前余额 + 本月支出/预算剩余摘要）、本月支出+预算使用进度条、预算模块（含分类预算明细）、最近交易 |
| `02-light-report.png` / `08-dark-report.png` | 月报 | 支出/预算使用进度条 + 自绘环形饼图与图例 + 自绘 12 月柱状趋势（零依赖） |
| `03-light-ledger.png` / `09-dark-ledger.png` | 流水 | 日期分组头 + 行（图标/标题/副标题/金额）+ 右上角查账入口 |
| `04-light-ai.png` / `10-dark-ai.png` | 记（AI 记账） | 「解析」为主按钮 + **「手动记账」次级入口（P4 修正，始终可见）** + 场景 chips + 个人余额 |
| `05-light-budget.png` / `11-dark-budget.png` | 预算 | 总预算进度条 + 分类预算进度条 + 已用/预算/剩余 |
| `06-light-profile.png` / `12-dark-profile.png` | 我的 | 主色英雄卡（身份 + 余额）、8 条目、底部说明卡、右上角设置入口 |

浅色 / 深色各 6 张，均为真实设备截图（`adb shell screencap`）；取证后已把系统深色切回 no。
