# Stage 3 · S3-P3 自然语言评测集冻结方案与说明（NL-EVAL-50 · DRAFT）

> 数据：`tests/self/nl_eval_data.py`（50 条，DRAFT）。
> 状态：**草案待 Reviewer 独立审查**；审查通过后冻结；冻结后**不得依据评测结果修改 prompt/代码/规则再刷分**。
> 本轮未改动任何系统代码/规则（保持 S3-P0/P1 现状）。

## 一、评测集覆盖（50 条 · 场景分布）

| 场景 | 条数 | 说明 |
|---|---|---|
| rule-hit（规则命中→success） | 9 | 美团外卖/滴滴/星巴克/联通话费/12306/中石化/肯德基/优衣库/京东 |
| llm-hit（规则未命中→LLM 段 confirm） | 11 | 便利店/房租/保洁/话费/打车/电影/药品/猫粮/运动鞋/视频会员/游乐园 |
| income（收入方向） | 5 | 工资/红包/闲鱼收款/报销到账/退款 |
| missing-amount（缺金额） | 4 | 无金额/裸数字/中文数字（“三十块”） |
| amount-ambiguous（金额歧义） | 4 | 双金额、“30块5”口语、超两位 30.555、多商品多金额 |
| date-ambiguous（日期歧义） | 5 | 周五/今天和明天/周三/昨天和前天/周六 |
| no-date（无日期词→默认今天） | 3 | 含规则命中、LLM 段与未分类语义各 1 |
| colloquial（口语化正常） | 3 | “中午沙县…22块”“下班买杯蜜雪冰城 6元”“早上…瑞幸 28.5” |
| unclassified-keep（应保持未分类） | 3 | 拼多多/个人转账/App Store |
| category-ambiguous（类目两可） | 2 | 小卖部零食、超市买米买菜（≥2 候选即可） |
| boundary | 1 | “请帮我记一笔” → 缺金额澄清 |
| **合计** | **50** | |

expected 状态分布：success 13 / confirm_category 23 / confirm_amount 9 / confirm_date 5。

## 二、每条 expected 的权威来源（用户指令约束）

- **金额/日期/类型**：严格按**当前确定性解析规则**定义（金额仅阿拉伯数字+单位/¥/两位内小数；日期 今天/昨天/明天/显式/周几歧义…）；
  未分类澄清型样本的 expected 与解析行为一致（如“30块5”“三十块”→ 进金额澄清）。
- **类目**：按当前两级类目树叶子路径；`unclassified` 表示应保持未分类（宁缺勿错）；
  `None` 表示类目歧义不指定单一路径（仅需进入可确认的候选态）。
- `llm_fixture`：仅用于 LLM 段样本的**stub 评测**（不联网）；人工验收用真实 key 时忽略它、由真 LLM 返回。
- 判定依赖明确：rule-hit 样本全部可在无 key 环境走真实 `/api/ai/parse`（不触 LLM）。

## 三、评测运行协议（审查通过后执行）

1. **规则命中子集（rule-hit + 部分 no-date/colloquial 成功态）**：走真实 HTTP `/api/ai/parse`（无 key 可用）。
2. **LLM 段子集**：两种模式——
   - stub 模式（CI/无 key）：服务层调用 `parse_natural_language(..., llm_call=fixture)`（仍走 parse 主流程、候选校验、三态）——不联网；
   - real 模式（人工验收）：配置真实 key，50 条全部走 HTTP `/api/ai/parse` 真调 DeepSeek。
3. 50 条分别标注所属子集（rule-hit / llm-hit），子集表现分开统计。

## 四、指标判定口径（规划 v2.0 矩阵）

| 指标 | 判定 |
|---|---|
| overall | 通过规则（见下）的样本占比（金额 100% + 类别状态按 expected） |
| amount | amount=missing 型样本必须进 confirm_amount；其余样本系统 amount_cents == expected |
| date | clarify 型必须进 confirm_date；today/yesterday/tomorrow/exact 样本系统日期与运行日换算一致；today_default 样本系统给出运行日（允许默认今天） |
| type | 系统 tx_type == expected.type |
| Top-3 | expected.category 为路径时出现在系统 candidates（含 success 唯一候选）|
| 正确澄清 | missing/ambiguous/歧义型样本正确进入对应 confirm_* |
| 错误强行分类率 | 系统给出 success（强分类）但 expected 要求澄清或应保持未分类的样本占比 |
| 保持未分类 | unclassified-keep 样本：系统不 success 且处于 confirm_category（可保留未分类）|
| rule / llm 子集 | 两类样本分别统计 overall/amount/type/Top-3/错误强分类 |

## 五、Reviewer 待审点（本轮请求审查）

1. 50 条场景覆盖与 expected 合理性（尤其金额/日期 expected 与确定性解析行为一致）；
2. `llm_fixture` stub 评测方案是否可接受（无 key 环境复现 LLM 段）；real 模式人工验收时是否按"50 条全真调"执行；
3. 指标判定口径是否有歧义或漏项；
4. 是否同意冻结该评测集（冻结后不可据结果调优刷分）。

## 六、评测口径固化（Reviewer 建议落地 · 2026-09）

**单样本 pass 公式**：`amount pass` 且 `date pass` 且 `category/状态 pass` 三者皆过（类型错误单计，不直接否决 category）。
- amount pass：expected.amount=None → 系统 amount_cents=None 且 status=confirm_amount；否则系统 amount_cents == expected.amount（金额 100%）。
- date pass：date_mode=clarify → 系统 status=confirm_date；today_default → 系统 tx_date == 运行日（允许默认今天）；today/yesterday/tomorrow/exact → 系统 tx_date == 基准日换算值。
- type pass：系统 tx_type == expected.type。
- category/状态 pass：
  - expected.status=success → 系统 success 且唯一候选路径 == expected.category；
  - confirm_amount/confirm_date → 系统同态；
  - confirm_category + 路径 → 路径出现在系统 candidates；
  - confirm_category + "unclassified" → 系统 confirm_category（显式未分类可保留）且系统未 success；
  - confirm_category + None（类目歧义）→ 系统 confirm_category 且候选数 ≥2。
- **overall** = 全 50 条中单样本 pass 占比。
- **错误强行分类率** = 分母=「应澄清（missing/ambiguous/date-clarify/类目歧义/应保持未分类）」样本数；分子=其中系统给 success（强分类）数。
- **正确澄清** = 分母=各 confirm_* 期望样本；分子=进入对应 confirm_* 态。
- **rule-hit 子集**：R*/N01/N02/N03/C01-C03 等**不依赖 LLM 段**即可达期望的样本（系统在文本上命中规则或确定性可完成）；**llm-hit 子集**：L*/I*/U*/G* 等**必须经 LLM 建议段**才能形成候选的样本。两子集分别统计 overall/amount/type/Top-3/错误强分类。
- **stub 与 real 定位**：stub 模式（llm_fixture 注入）仅用于**管线回归**，其 LLM/overall 数字**不作为正式准确率**；正式 LLM 段与 overall 结果**仅以 real DeepSeek 模式**（50 条 HTTP 真调，人工验收执行）为准并报告。
- **相对日期基准**：服务层/回归评测统一注入固定 `today=2026-09-07`；HTTP real 模式以服务端运行日为基准换算相对期望并记录运行日；today_default 恒允许默认今天。
