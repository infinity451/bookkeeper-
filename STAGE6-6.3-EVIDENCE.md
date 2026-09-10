# Stage 6.3 · 手动记账兜底 + 导入 证据（2026-09）

> 范围：仅 6.3（手动新增/编辑/删除/列表/筛选 + 微信/支付宝导入）。
> 未做：6.4 及以后、账号/同步/语音；未新增依赖；未修改 Stage 1-5 冻结口径与冻结材料。

## 一、交付内容

**手动记账（确定性核心，口径对齐 Web）**

- `core/transaction/TransactionService`：`createTransaction`（manual / auto：命中走规则、未命中必须兜底否则报错）、
  `updateTransaction`（默认不重新分类；明确 auto 才重跑，未命中保留原值；用户改类目 → source=manual 并按 1.4 防误学写 UserRule）、
  `deleteTransaction`、`listTransactions`（日期闭区间、类目/类型筛选、每页 20、`tx_date DESC, id DESC`）。
- `data/db/LedgerDao`：`inTransaction`（单事务/整批回滚）、`transaction(id)`、`updateTransaction`、`deleteTransaction`、
  `listTransactions`（分页/筛选）、`countTransactions`。
- UI：`ui/LedgerListActivity`（列表 + 起止日期/类型/类目筛选 + 上/下一页 + 新增/导入入口 + 删除确认）、
  `ui/ManualEntryActivity`（新增/编辑：金额/类型/日期/二级类目/备注/支付方式/自动分类开关）。

**导入（口径对齐 Web）**

- `core/importing/`：`ImportAmountParser`（允许符号、去千分位、超两位拒绝、返回绝对值分）、`Csv`（引号/逗号/换行）、
  `AlipayParser`（utf-8-sig→gbk 自适应、表头定位、`收/支∈{支出,收入}` ∧ `交易成功` ∧ `交易分类≠账户存取`、时间异常跳过）、
  `XlsxReader`（零依赖最小 XLSX：共享/内联字符串、数值原样、单元格列定位）、`WechatParser`（状态组合过滤、Excel 日期序列→日期）、
  `ImportService`（预览统计 + 单事务入库 + 整批回滚）。
- UI：`ui/ImportActivity`（系统文件选择器 → 解析 → 预览：总行数/收支笔数与金额/重复/待分类 → 确认导入或取消；确认前零写入）。
- 去重复用 6.1 `DuplicateDetector`（金额+日期一致且备注归一化相同/互为子串；空备注不判；批内/库内一致）。

## 二、导入与 Web 基准一致性

### 2.1 合成 fixture + Web 机器生成金标（逐项比对）

- 解析：微信 5 条 / 支付宝（UTF-8）5 条 / 支付宝（GBK）5 条，逐字段（日期/类型/金额/备注/来源/对方/商品）相等；
  金额超两位、损坏 xlsx、缺表头 三类均与 Web 一致地报错。
- 预览：总行数 15、支出 12 笔、收入 3 笔、支出合计 31918 分、收入合计 25000 分、
  重复 6 笔（41428 分，含库内 1 笔 + 批内 5 笔）、待分类 5 笔，逐行 duplicate/status/pending 相等。
- 入库：导入 9 笔、跳过重复 6 笔；入库后全部交易（类目路径/分类来源/金额/日期/备注）逐条相等。
- 失败零写入：构造一笔非法金额 → 整批回滚，库内 0 行。

金标与 fixture（合成数据，`android/app/src/test/resources/crossend/import/`）：

| 文件 | SHA-256 |
|---|---|
| `golden_import.json` | `1e3b6a8eb6a8e562dd6daa8a50e7c4adbd88d59b83728f1c0b807d7c951712f7` |
| `golden_manual.json` | `5005a7114a9b551487b3102e230c8dd05f16fde506e4824bb28202a706a8a76c` |
| `wx_synthetic.xlsx` | `5fdac1c3191579d1769e6f43afd652984692afbb6a1fbfefb6f5c60bd28b309e` |
| `ali_synthetic.csv` | `5283d1755568609e989fe87b0c2fe198d43ef7d9e11628c0a60b3da92e879209` |
| `ali_synthetic_gbk.csv` | `00b91c2aa2440ea5943c6d300e1ba23212b9383953fb702630bef2ec61f55f2b` |
| `wx_bad_amount.xlsx` / `ali_bad_amount.csv` / `wx_corrupt.xlsx` / `ali_no_header.csv` | 见 `evidence/stage6-6.3`（逐文件哈希） |

### 2.2 真实账单本地复验（只比对计数与哈希；**不提交任何真实数据**）

- 微信：**1735 条**，Android 解析规范化哈希 `f25664a8ec02ab4cf8b496eadbd4fd03188875bbfc8a362a87996d4fae29c7d5` = Web 解析哈希。
- 支付宝：**315 条**，Android 解析规范化哈希 `2ce14b6d4c6d688a06683de79766098e29095eb2981e2037a08734010dfbaa16` = Web 解析哈希。
- 规范化串 = `日期|类型|金额分|备注|来源|对方|商品` 逐行拼接后 SHA-256（顺序与 Web 一致）；真实账单仅本地读取，
  报告中只出现计数与哈希，不含任何商户/金额/日期明细。

## 三、手动记账跨端一致性（Web 金标逐项）

| 类别 | 用例 | 结果 |
|---|---|---|
| 新增 | manual 指定叶子 / auto 命中规则 / auto 未命中+兜底 / auto 未命中无兜底（报错）/ 收入 auto+兜底 / 金额 0（报错）/ 非叶子（报错）/ kind 不符（报错）/ sourceOverride | 9/9 相等 |
| 编辑 | 仅改金额日期（不重分类）/ auto 重分类 / 手工改类目（source=manual + 学 UserRule）/ auto 未命中保留原值 | 4/4 相等（含 UserRule 结果） |
| 列表/筛选 | 全部 / 日期闭区间 / 类目 / 类型 / 第 2 页（每页 2） | 5/5 相等（行序/总数/页数） |

## 四、测试结果

- **Android 默认全量**：`69 tests / 0 failures / 0 errors / 3 skipped`
  （3 个 = 2 个 gateway live + 1 个真实账单 gated，默认按设计跳过）。
  - 6.3 新增：`ImportCrossEndTest` 7、`ImportParserUnitTest` 4、`ManualEntryCrossEndTest` 3、`LedgerUiTest` 5。
- **真实账单 gated 运行**：`ImportCrossEndTest` **7 tests / 0 failures / 0 errors / 0 skipped**（含哈希复验）。
- **Web 基线**：`tests/self` **247 passed**（前阶段 247，无回归）。
- **构建**：`assembleDebug` 成功，`app-debug.apk` **3.40 MB**。

## 五、复现方式

```bash
# 生成合成 fixture + 跨端金标（只读调用 Web 冻结实现）
cd D:/Learn/bookkeeper && .venv/Scripts/python.exe tests/self/stage6_import_export.py

# Android 默认全量（无需真实账单）
cd android && JAVA_HOME='C:/Program Files/Java/jdk-17' ./gradlew :app:testDebugUnitTest --no-daemon --max-workers=1

# 可选：真实账单本地逐条哈希复验（需 testdata/ 私有两份年度导出；不提交任何真实数据）
JAVA_HOME='C:/Program Files/Java/jdk-17' ./gradlew cleanTest :app:testDebugUnitTest \
  --tests "*ImportCrossEndTest" --no-daemon \
  -Dimport.testdata=true -Dimport.testdata.dir=D:/Learn/bookkeeper/testdata \
  -Dimport.wxCount=1735 -Dimport.wxHash=<见 §2.2> -Dimport.aliCount=315 -Dimport.aliHash=<见 §2.2>
```

## 六、纪律与已知限制

- **冻结材料零改动**（SHA-256 与 6.1 基线一致）：`importing.py` / `classify.py` / `category.py` / `transaction.py` /
  `models.py` / `amount.py` / `llm.py` / `accuracy_data.py`；本次 6.3 **未修改任何 Web 端源码**（仅新增生成器脚本）。
- 未新增任何依赖；未引入账号/云同步/多设备/语音。
- 已知限制（非阻塞）：真机尚未执行（本机无设备/模拟器），UI 由 Robolectric 冒烟，真机证据按 6.8 补；
  导入使用系统文件选择器，个别文件提供方对 xlsx 的 MIME 处理可能不同（真机内测时确认）；
  6.2 的 HTTPS/真机问题按任务书本阶段不扩大处理（未阻塞）。
