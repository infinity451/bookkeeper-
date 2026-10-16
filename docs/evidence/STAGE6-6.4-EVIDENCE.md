# Stage 6.4 · 月报 + 异常提醒 证据（2026-09）

> 范围：仅 6.4。未做 6.5 及以后；未新增依赖；未修改 Web 冻结口径与冻结材料；未改任何 Web 端源码。

## 一、交付内容

- `core/report/ReportService`（口径严格对齐 Web `app/services/report.py`）：
  - 月报：指定月份 / 默认最近已完成自然月 / 当前部分月（`is_partial` + `as_of`，统计上界截到 today）；
    收支分列合计、一级类目汇总（含二级、树序、`share_pct`）、近 12 月趋势（空月记 0）、
    分侧环比（仅已完成月且上月合计 > 0 才可比）。
  - 异常提醒：仅支出一级类目；目标月为已完成月才评估；基线 = 前 3 个完整自然月月均值；
    触发判定整数比较 `month×3 > n×base_total`（严格大于）；历史不足 3 月 / 基线 0 / 当月 0 均不触发（基线 0 给 notes）。
- `ui/ReportActivity`：月份输入（留空=默认月）+ 查看；展示合计/一级汇总/趋势/环比/异常提醒；
  **所有数字来自 ReportService**，UI 仅做分→元文本格式化；部分月明示“数据截至今日”。
- 入口：AI 首页新增「月报」按钮；Manifest 注册 `ReportActivity`。

## 二、与 Web 基准的一致性（合成数据集 + Web 机器金标逐项）

数据集：25 笔合成交易（2025-10 ~ 2026-09，含空月 2026-04、纯收入月 2026-05、未来日期 2026-09-20 须排除）；
today 固定 `2026-09-15`；金标由 `tests/self/stage6_report_export.py` 只读调用 Web 实现生成
（`android/app/src/test/resources/crossend/report/golden_report.json`，
SHA-256 `9E2723B7955402F605D7BAA09665BEE62677C1717AE87F9A96E954BBFB27B2FE`）。

| 用例 | 覆盖 | 结果 |
|---|---|---|
| 默认（最近已完成月 2026-08） | 分列合计 4501/100000、一级汇总 4 项、环比（支出 +73.12%、收入 0.0%）、12 月趋势 | 逐项相等 |
| 指定已完成月 2026-07 | 合计/汇总/环比（上月 0 收入月 → 收入可比 0.0） | 逐项相等 |
| 当前部分月 2026-09 | `is_partial=True`、`as_of=2026-09-15`、未来日期被排除（支出 650）、不做环比 | 逐项相等 |
| 未来月 2026-12 | 合计 0、趋势含空月、不适用环比及原因 | 逐项相等 |
| 非法月份 2026-13 | 与 Web 一致抛错 | 相等 |
| 提醒-默认月 2026-08 | 触发：交通出行（3.0 倍）、学习工作（2.0 倍）；note：购物消费（基线 0）；**餐饮恰好 2 倍不触发** | 逐项相等 |
| 提醒-2026-07 | 无触发；notes：交通出行、娱乐休闲（基线 0） | 逐项相等 |
| 提醒-部分月 / 未来月 | `evaluated=False` + 原因 | 逐项相等 |
| 提醒-历史不足 2025-12 | `evaluated=False`（账本历史不足 3 个完整自然月） | 逐项相等 |
| 提醒-空账本 | `evaluated=False`（账本无交易数据） | 逐项相等 |
| N 非法（0/负数） | 抛错 | 相等 |

关键边界（严格大于）：餐饮 2026-08 当月 2000 = 2 × 基线均值 1000 → **不触发**；
学习工作当月 2001（+1 分）→ **触发**（ratio 2.0）。两者与 Web 完全一致。

## 三、测试结果

- **Android 默认全量**：`74 tests / 0 failures / 0 errors / 3 skipped`
  （3 = 2 gateway live + 1 真实账单 gated，按设计默认跳过）。
  - 6.4 新增：`ReportCrossEndTest` 4、`ReportUiTest` 1。
- **Web 基线**：`tests/self` **247 passed**（无回归）。
- **构建**：`assembleDebug` 成功，`app-debug.apk` **3.41 MB**。
- **冻结材料零改动**：`report.py`（`d68d79b6…e960da`）/ `category.py` / `models.py` / `classify.py` / `accuracy_data.py` 哈希与既有基线一致；
  `REALDATA-GOLD-6M` / `REALDATA-BLIND-6M` 未变。

## 四、复现方式

```bash
# 生成月报金标（只读调用 Web 冻结实现）
cd D:/Learn/bookkeeper && .venv/Scripts/python.exe tests/self/stage6_report_export.py

# Android 默认全量
cd android && JAVA_HOME='C:/Program Files/Java/jdk-17' ./gradlew :app:testDebugUnitTest --no-daemon --max-workers=1
```

## 五、已知限制

- 真机尚未执行（本机无设备/模拟器）；月报 UI 由 Robolectric 冒烟验证，真机证据按 6.8 补。
- 6.5 及以后未开始；未引入账号/同步/语音；未新增依赖。
