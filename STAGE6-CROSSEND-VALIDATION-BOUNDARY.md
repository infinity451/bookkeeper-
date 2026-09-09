# Stage 6 · Web 基准 → App 跨端一致性验证边界（6.0 确认版 · 2026-09）

> 依据：`STAGE6-TASKBOOK.md` v1.2 §4「确定性一致（跨端基准 = Web 冻结实现）」、
> `STAGE6-REUSE-BOUNDARY.md` §三、`STAGE6-PLAN.md` v0.3 §六。
> 本文件在 6.0 只做**边界确认与基准固化**，不实现 6.1+ 的业务逻辑，也不修改任何冻结材料。

## 一、基准定义（不可变）

- **口径基准 = Stage 1-5 已冻结的 Web 实现与冻结材料**（只读对照，不作为运行时代码复用；D2）。
- **一致性判定 = 同一批构造输入下，App 与 Web 的确定性结果逐项相等（金额按分精确）。**
- 任何“顺手改口径”= 契约变更 = 先写 `BLOCKED.md` 获批；不得为对齐 App 而修改 Web 冻结口径。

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
| `BLIND-REPORT-6M.md` | `41c12982dadef72fc48762f57cfe0fcbf29bfce9d60ec7f20ff05dca271641c7` |
| `BASELINE-ALIGN-REVIEW.md` | `29cc653818254ef85399a208e1c6e8c2f080653f2f63c0c606fd567ea5c50d84` |
| `S3-EVAL-BASELINE.md` | `a009580e238772fbf870ddc09036d93730d34b4997ac8b667df18810c51c813c` |
| `NL-EVAL-50.md` | `cd961c1e4378d0d6240f82f9a2336a4f13d7669281c1df729c4df39600a8a40f` |
| `ASK-EVAL-1.md` | `17ac016eb75c725b719b902fc956a4a0f0a531242dec01f26b5c2900371a3817` |
| `S2-ACCEPT-REPORT.md` | `65eab2c260d259ed3589756b2bedb9723b84f41ed8fb731f49d057a680a2ff3f` |
| `S3-EVAL-REPORT-3.md` | `807e8497b2085e2634a62f825983553228b664f4232ddc0eac7b89c201346677` |

## 四、App 侧验证组织方式（6.1 起）

- App 侧一致性用例放 `android/app/src/test/`（JVM + Robolectric，可无真机执行）；
- 冻结输入从项目内只读引用（`testdata/`、`samples/` 已 gitignored，但本地存在）；
- 每个一致性用例输出“Web 期望 vs App 实际”的逐条明细，作为 6.9 跨端一致性报告原始证据；
- 若某口径无法在 App 侧等价实现，立即写 `BLOCKED.md`，不得自行改口径或降低验收。

## 五、6.0 边界结论

- 基准与检查清单已确认并固化哈希；6.0 **未修改**任何 Stage 1-5 冻结材料。
- 跨端一致性**尚未执行**，是 6.1 起的硬验收项，不因 6.0 完成而视为已通过。
