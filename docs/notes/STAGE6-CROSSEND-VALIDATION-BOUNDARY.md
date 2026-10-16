# Stage 6 · Web 基准 → App 跨端一致性验证边界（6.0 确认版 · 2026-09）

> 依据：`docs/taskbooks/STAGE6-TASKBOOK.md` v1.2 §4「确定性一致（跨端基准 = Web 冻结实现）」、
> `docs/notes/STAGE6-REUSE-BOUNDARY.md` §三、`docs/plans/STAGE6-PLAN.md` v0.3 §六。
> 本文件在 6.0 只做**边界确认与基准固化**，不实现 6.1+ 的业务逻辑，也不修改任何冻结材料。

## 一、基准定义（不可变）

- **口径基准 = Stage 1-5 已冻结的 Web 实现与冻结材料**（只读对照，不作为运行时代码复用；D2）。
- **一致性判定 = 同一批构造输入下，App 与 Web 的确定性结果逐项相等（金额按分精确）。**
- 任何“顺手改口径”= 契约变更 = 先写 `docs/notes/BLOCKED.md` 获批；不得为对齐 App 而修改 Web 冻结口径。

## 二、跨端一致性检查清单（6.1-6.6 逐项落地，6.0 只登记）

| # | 一致性项 | Web 基准位置（只读） | App 侧落地任务 | 判定方法 |
|---|---|---|---|---|
| 1 | 金额解析（整数分；>2 位拒绝，不舍入） | `app/services/amount.py`、`app/services/llm.py` | 6.1 | 同一输入集逐条比对分值与拒绝行为 |
| 2 | 日期解析（本地确定性；歧义澄清） | `app/services/llm.py` | 6.1 / 6.2 | 同一输入集逐条比对日期/澄清态 |
| 3 | 分类结果（user_rule > builtin；更长优先；等长歧义→未分类） | `app/services/classify.py`（冻结规则库） | 6.1 | 固定规则基线 + 固定预置 + 空 UserRule，逐条比对 category/source/hit_rule |
| 4 | 去重口径（金额+日期一致且备注归一化相同/互为子串） | `app/services/importing.py` | 6.1 / 6.3 | 同一记录集逐条比对判重与跳过 |
| 5 | 导入解析（微信 xlsx / 支付宝 csv；字段映射、收/支、状态过滤、row_id 顺序） | `app/services/importing.py` + `testdata/` 源文件 | 6.3 | 同一文件 → 同一批记录（逐条字段相等、顺序一致） |
| 6 | 导入预览（总行数/收支合计/重复行数/待分类行数） | `app/services/importing.py` | 6.3 | 同一记录集逐项相等 |
| 7 | 月报（分列/一级汇总/12 月趋势/环比/部分月/默认最近已完成月） | `app/services/report.py` | 6.4 | 固定库逐项相等（金额分） |
| 8 | 异常提醒（前 3 月均值、N=2、历史不足不评估、基线 0 不触发） | `app/services/report.py` | 6.4 | 固定库逐项相等 |
| 9 | 预算进度/超支（>0、严格大于、SET NULL 悬空、总/分类独立） | `app/services/budget.py` | 6.5 | 固定库逐项相等 |
| 10 | 查账四态（ok/clarify/unsupported/error；LLM 仅意图） | `app/services/ask.py` + `tests/self/ask_eval_data.py` | 6.6 | 10 条冻结样本 + 澄清正例，同口径判定 |
| 11 | AI 三态与错误语义（success/confirm/error；unconfigured/unavailable/timeout/bad_response） | `app/services/llm.py` | 6.2 | 契约对照（网关接入待 Q1 拍板） |

> 6.0 状态：清单已登记，**尚未执行**任何跨端一致性用例（属 6.1 起的任务）。

## 三、冻结材料零改动基线（SHA-256，2026-09-09 计算）

后续 6.9 收口时重新计算并逐项比对；任一变化即视为违反“冻结材料零改动”。

| 文件 | SHA-256 |
|---|---|
| `app/services/classify.py` | `5f00aa3add0422c5d9d6ecd0567a7c12f1b55978d4760b5ad6ef8f7fc49ab4d7` |
| `tests/self/accuracy_data.py` | `5191373d399f9f6d8a6c7fe68813de2bc18f872a21d94b2a3d6dcbbe9c8d292a` |
| `tests/self/nl_eval_data.py` | `c9d2ebc44ae813f4a54af731808faa7bb99259b99a3155651a26ece8da0ec6c4` |
| `tests/self/ask_eval_data.py` | `4e01f72793e2e41c1a71ae8ddb032cf5b0107f3cc8ab6e0a5decdd7160b38478` |
| `testdata/REALDATA-GOLD-6M.csv` | `af27a387ce9623304aa64b6c3ec99565708256f968667fe70f5ca715d30bfa5d` |
| `testdata/STAGE2-GOLD-WX-1Y.csv` | `33a926836c1a7f46a48524cef5cd921f2cc8aac35ee1b88f6826a793f03f624c` |
| `testdata/STAGE2-GOLD-ALI-1Y.csv` | `865cd1c748740603e970edd3bc5be9db94df6b6ce6eea7e7085a98a105b24e37` |
| `samples/REALDATA-BLIND-6M.csv` | `b885eb20dfe9aaef65002973a88ca85a0567ed56f1a49820a4249e1ecd3e533c` |
| `samples/STAGE2-PARSE-BLIND-*.csv`（22 批，按文件名排序逐文件哈希拼接后再哈希） | `20bffc91b8e9f20de921704aa7fa6dedae0136cf64044346fae4b14d3a57cca1` |
| `docs/reports/codex/BLIND-REPORT-6M.md` | `41c12982dadef72fc48762f57cfe0fcbf29bfce9d60ec7f20ff05dca271641c7` |
| `docs/reports/codex/BASELINE-ALIGN-REVIEW.md` | `29cc653818254ef85399a208e1c6e8c2f080653f2f63c0c606fd567ea5c50d84` |
| `docs/evidence/S3-EVAL-BASELINE.md` | `a009580e238772fbf870ddc09036d93730d34b4997ac8b667df18810c51c813c` |
| `docs/evidence/NL-EVAL-50.md` | `cd961c1e4378d0d6240f82f9a2336a4f13d7669281c1df729c4df39600a8a40f` |
| `docs/evidence/ASK-EVAL-1.md` | `17ac016eb75c725b719b902fc956a4a0f0a531242dec01f26b5c2900371a3817` |
| `docs/reports/codex/S2-ACCEPT-REPORT.md` | `65eab2c260d259ed3589756b2bedb9723b84f41ed8fb731f49d057a680a2ff3f` |
| `docs/reports/codex/S3-EVAL-REPORT-3.md` | `807e8497b2085e2634a62f825983553228b664f4232ddc0eac7b89c201346677` |

## 四、App 侧验证组织方式（6.1 起）

- App 侧一致性用例放 `android/app/src/test/`（JVM + Robolectric，可无真机执行）；
- 冻结输入从项目内只读引用（`testdata/`、`samples/` 已 gitignored，但本地存在）；
- 每个一致性用例输出“Web 期望 vs App 实际”的逐条明细，作为 6.9 跨端一致性报告原始证据；
- 若某口径无法在 App 侧等价实现，立即写 `docs/notes/BLOCKED.md`，不得自行改口径或降低验收。

## 五、6.0 边界结论

- 基准与检查清单已确认并固化哈希；6.0 **未修改**任何 Stage 1-5 冻结材料。
- 跨端一致性**尚未执行**，是 6.1 起的硬验收项，不因 6.0 完成而视为已通过。

## 六、6.1 执行结果（2026-09 · commit 990d56b）

### 6.1.1 Web 基准源文件哈希（金标生成时校验，Android 测试断言一致）

| 文件 | SHA-256 |
|---|---|
| `app/services/amount.py` | `c6cc59c7e43b20cc5e52bc94754cb1803a710907af24a01e21edfd45c7f02dde` |
| `app/services/classify.py` | `5f00aa3add0422c5d9d6ecd0567a7c12f1b55978d4760b5ad6ef8f7fc49ab4d7` |
| `app/services/category.py` | `cce4d27ca5a6c981eb3942e7dcb6fe0974d1e3dc5def78825ac1709e84c48360` |
| `app/services/importing.py` | `2599ec6cb368cd815deb21f9f115844a98db1a82a076f1a6c406574fd0482de7` |
| `app/services/llm.py` | `ab5c1c333125f8055253bfe02521c2c24c62eb54dd73b46ddae821a525b36143` |
| `app/models.py` | `101c78f66a3d457eea30fd473efdc7c5d675a4be63c06023ab176dd1b989e61f` |
| `tests/self/accuracy_data.py` | `5191373d399f9f6d8a6c7fe68813de2bc18f872a21d94b2a3d6dcbbe9c8d292a` |

### 6.1.2 金标与规则资产（机器生成、可复现）

- `android/app/src/test/resources/crossend/golden.json`：SHA-256
  `EEBB8E32B30123E00841069F915FC1772A6F5615741E59993C144329C2C0418F`；
  由 `tests/self/stage6_crossend_export.py` 只读调用 Web 冻结实现生成，**连续两次重跑字节一致**。
- `android/app/src/test/resources/crossend/ask/golden_ask.json`：SHA-256
  `F0ACF2E77AA0B7E7F7FA53FC3A7A7AB7941631443457D9509BEB9B01D3D9EF12`；
- `android/app/src/test/resources/crossend/budget/golden_budget.json`：SHA-256
  `2C6DF129507CE935378D0E0519E74B578207D552F4FFFCBC97085AF2BFD81741`；
- `android/app/src/test/resources/crossend/import/golden_import.json`：SHA-256
  `1E3B6A8EB6A8E562DD6DAA8A50E7C4ADBD88D59B83728F1C0B807D7C951712F7`；
- `android/app/src/test/resources/crossend/import/golden_manual.json`：SHA-256
  `5005A7114A9B551487B3102E230C8DD05F16FDE506E4824BB28202A706A8A76C`；
- `android/app/src/test/resources/crossend/report/golden_report.json`：SHA-256
  `9E2723B7955402F605D7BAA09665BEE62677C1717AE87F9A96E954BBFB27B2FE`；

  （以上 5 份为 6 分片子金标，与主金标同源同规则、分别由 `tests/self/stage6_ask_export.py` /
  `stage6_budget_export.py` / `stage6_import_export.py`（import 与 manual） / `stage6_report_export.py`
  只读调用 Web 冻结实现生成；登记值为主金标同款**原样/CRLF 形态**，校验按"原样/LF/CRLF 三形态等价"判定。
  iOS `FrozenAssetIntegrityTests` 自 2026-09-17 起对**全部 6 份**金标做哈希比对。）
- `android/app/src/main/assets/builtin_rules.json`：SHA-256
  `893027BC25E6F0159C0A05BC7417D2B07A062B686022D7745F22E2464FCFAA27`；
  **116 条**冻结规则，`_meta.source_sha256` = `classify.py` 冻结哈希。

### 6.1.3 跨端一致性结果（Android JVM + Robolectric：26 tests / 0 failures）

| 项目 | 用例数 | 结果 |
|---|---|---|
| 金额-表单（含 0 元、超两位、全角、千分位、非法输入） | 27 | 逐项相等 |
| 金额-自然语言（含 30块5/30块５、1,234.56 元、0 元等边界） | 29 | 逐项相等 |
| 日期（周几歧义、多日期、非法日期、全角数字、2026/09/05 不解析） | 37 | 逐项相等 |
| 类目树（16 一级 + 75 二级 = 91 节点；纯 seed 与 DB seed） | 16 + 75 | 逐节点相等 |
| 分类（冻结 50 支出 + 5 收入 + 37 额外） | 92 | 逐项相等 |
| 分类（全部 116 条规则的关键词/上下文） | 344 | 逐项相等 |
| user_rule（优先级/歧义/覆盖更新） | 7 | 逐项相等 |
| detect_merchant | 10 | 逐项相等 |
| normalize | 5 | 逐项相等 |
| 去重（含空备注、批内重复、金额/日期前提、跨收支方向、归一化子串） | 10 | 逐项相等（另 3 例真实 SQLite 读回复验） |
| 字段语义（枚举/金额/叶子/kind） | 31 | 逐项相等 |
| 删除保护（is_system/非叶子/交易/用户规则/内置规则/可删/不存在） | 7 | 逐项相等 |

### 6.1.4 数据库与冻结纪律

- schema v1→v2 显式迁移、seed 幂等（91 节点）、每连接外键 ON、`merchant_token` 唯一且覆盖更新：均通过。
- 冻结材料零改动：`classify.py` / `accuracy_data` / `nl_eval_data` / `ask_eval_data` /
  `REALDATA-GOLD-6M` / `REALDATA-BLIND-6M` 哈希与 6.0 基线一致。
- **文档口径更正（不改代码）**：PROGRESS 早期写“内置规则库 100 条”，实际冻结代码为 **116 条**
  （`5a0307d` 冻结时即 116 条）；预置树“91 类目”= 16 一级 + 75 二级。均以代码冻结基线为准。
- 6.1 **未新增任何依赖**；未接 AI 网关（Q1 未决）；未实现 6.2 及以后。
