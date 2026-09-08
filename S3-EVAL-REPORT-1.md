# S3-P3 正式评测报告（第 1 期 · rule/确定性段）

> 生成时间：2026-09-08T10:47:24
> git commit：88427b4（评测运行器 eval_runner.py 与报告为后续新增，不含任何调优改动）
> 运行方式：与 `/api/ai/parse` 同一 `parse_natural_language` 主流程（服务层直调，只读、不写库）
> real 日期口径：注入固定 today = 2026-09-07（NL-EVAL-50.md 第六节）
> DeepSeek key 已配置：False（LLM 段因此无法真调，见异常案例）

## 一、指标汇总（按实际是否调用 LLM 划分子集）
- **ALL(50)**：n=50，overall 27/50，amount 50/50，date 50/50，type 50/50，category/Top-3 27/50，正确进入 confirm 19/37，错误强行分类率 0/37，正确保持未分类 0/4
- **RULE/确定性段（实际未调 LLM）**：n=27，overall 27/27，amount 27/27，date 27/27，type 27/27，category/Top-3 27/27，正确进入 confirm 14/14，错误强行分类率 0/14，正确保持未分类 0/0
- **LLM 段（实际尝试调用）**：n=23，overall 0/23，amount 23/23，date 23/23，type 23/23，category/Top-3 0/23，正确进入 confirm 5/23，错误强行分类率 0/23，正确保持未分类 0/4

**结论（正式口径）**：rule/确定性段（无需 LLM）整体 **27/27 = 100%**（amount/date/type/category 全 100%，澄清 14/14，错误强行分类 0）；LLM 段因环境未配置真实 DeepSeek key，**无正式 LLM/overall 结果**（18 条 unconfigured + 5 条 income 降级 confirm），待 key 就绪后在 real 模式补跑 LLM 段与整体 overall。

## 二、50 行逐条
| id | 子集 | 系统态 | need | amount | date | type | 候选 | pass | 期望 |
| R01 | RULE | success | - | 3050 | 2026-09-08 | expense | 餐饮·外卖 | PASS | success:餐饮·外卖 |
| R02 | RULE | success | - | 1800 | 2026-09-06 | expense | 交通出行·打车 | PASS | success:交通出行·打车 |
| R03 | RULE | success | - | 3500 | 2026-09-05 | expense | 餐饮·咖啡奶茶 | PASS | success:餐饮·咖啡奶茶 |
| R04 | RULE | success | - | 5000 | 2026-09-07 | expense | 居住缴费·网络通信 | PASS | success:居住缴费·网络通信 |
| R05 | RULE | success | - | 30000 | 2026-09-06 | expense | 交通出行·火车飞机 | PASS | success:交通出行·火车飞机 |
| R06 | RULE | success | - | 20000 | 2026-09-07 | expense | 交通出行·加油 | PASS | success:交通出行·加油 |
| R07 | RULE | success | - | 4000 | 2026-09-08 | expense | 餐饮·三餐 | PASS | success:餐饮·三餐 |
| R08 | RULE | success | - | 19900 | 2026-09-06 | expense | 购物消费·服装鞋包 | PASS | success:购物消费·服装鞋包 |
| R09 | RULE | success | - | 5800 | 2026-09-07 | expense | 购物消费·数码家电 | PASS | success:购物消费·数码家电 |
| L01 | LLM | error | - | 2300 | 2026-09-07 | expense | - | FAIL | confirm_category:购物消费·日用品 |
| L02 | LLM | error | - | 250000 | 2026-09-06 | expense | - | FAIL | confirm_category:居住缴费·房租房贷 |
| L03 | LLM | error | - | 15000 | 2026-09-07 | expense | - | FAIL | confirm_category:居住缴费·家居维修 |
| L04 | LLM | error | - | 5000 | 2026-09-07 | expense | - | FAIL | confirm_category:居住缴费·网络通信 |
| L05 | LLM | error | - | 6000 | 2026-09-07 | expense | - | FAIL | confirm_category:交通出行·打车 |
| L06 | LLM | error | - | 4500 | 2026-09-07 | expense | - | FAIL | confirm_category:娱乐休闲·影视音乐 |
| L07 | LLM | error | - | 2500 | 2026-09-07 | expense | - | FAIL | confirm_category:医疗健康·药品 |
| L08 | LLM | error | - | 12000 | 2026-09-07 | expense | - | FAIL | confirm_category:购物消费·其他购物 |
| L09 | LLM | error | - | 30000 | 2026-09-07 | expense | - | FAIL | confirm_category:购物消费·服装鞋包 |
| L10 | LLM | error | - | 2500 | 2026-09-07 | expense | - | FAIL | confirm_category:娱乐休闲·会员订阅 |
| L11 | LLM | error | - | 18000 | 2026-09-07 | expense | - | FAIL | confirm_category:娱乐休闲·娱乐活动 |
| I01 | LLM | confirm_category | category | 1000000 | 2026-09-07 | income | 其他收入·其他 | FAIL | confirm_category:工资薪酬·工资 |
| I02 | LLM | confirm_category | category | 10000 | 2026-09-07 | income | 其他收入·其他 | FAIL | confirm_category:红包礼金·红包 |
| I03 | LLM | confirm_category | category | 80000 | 2026-09-07 | income | 其他收入·其他 | FAIL | confirm_category:兼职经营·兼职收入 |
| I04 | LLM | confirm_category | category | 30000 | 2026-09-07 | income | 其他收入·其他 | FAIL | confirm_category:退款报销·消费报销 |
| I05 | LLM | confirm_category | category | 8800 | 2026-09-07 | income | 其他收入·其他 | FAIL | confirm_category:退款报销·其他退款报销 |
| M01 | RULE | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| M02 | RULE | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| M03 | RULE | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| M04 | RULE | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| A01 | RULE | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| A02 | RULE | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| A03 | RULE | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| A04 | RULE | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| D01 | RULE | confirm_date | date | 10000 | None | expense | - | PASS | confirm_date: |
| D02 | RULE | confirm_date | date | 5000 | None | expense | - | PASS | confirm_date: |
| D03 | RULE | confirm_date | date | 5000 | None | expense | - | PASS | confirm_date: |
| D04 | RULE | confirm_date | date | 2000 | None | expense | - | PASS | confirm_date: |
| D05 | RULE | confirm_date | date | 10000 | None | expense | - | PASS | confirm_date: |
| N01 | RULE | success | - | 2000 | 2026-09-07 | expense | 餐饮·外卖 | PASS | success:餐饮·外卖 |
| N02 | LLM | error | - | 1500 | 2026-09-07 | expense | - | FAIL | confirm_category:餐饮·买菜 |
| N03 | LLM | error | - | 10000 | 2026-09-07 | expense | - | FAIL | confirm_category:unclassified |
| C01 | RULE | success | - | 2200 | 2026-09-07 | expense | 餐饮·三餐 | PASS | success:餐饮·三餐 |
| C02 | RULE | success | - | 600 | 2026-09-07 | expense | 餐饮·咖啡奶茶 | PASS | success:餐饮·咖啡奶茶 |
| C03 | RULE | success | - | 2850 | 2026-09-07 | expense | 餐饮·咖啡奶茶 | PASS | success:餐饮·咖啡奶茶 |
| U01 | LLM | error | - | 4500 | 2026-09-07 | expense | - | FAIL | confirm_category:unclassified |
| U02 | LLM | error | - | 10000 | 2026-09-07 | expense | - | FAIL | confirm_category:unclassified |
| U03 | LLM | error | - | 3000 | 2026-09-07 | expense | - | FAIL | confirm_category:unclassified |
| G01 | LLM | error | - | 1200 | 2026-09-07 | expense | - | FAIL | confirm_category: |
| G02 | LLM | error | - | 8000 | 2026-09-07 | expense | - | FAIL | confirm_category: |
| B01 | RULE | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |

## 三、异常案例（如实记录）
1. **LLM 段 18 条 unconfigured**（L01-L11、N02/N03、U01-U03、G01/G02）：本环境未配置 `DEEPSEEK_API_KEY`（.env 不存在），真实 DeepSeek 不可达 → 按正式口径这些样本的 LLM/整体结果**待 key 配置后补跑**；stub fixture 不计入正式。
2. **income 5 条降级 confirm（I01-I05）**：无 key 时 income 走既定降级（默认候选 其他收入·其他，用户可再改）；其期望具体收入叶子（工资薪酬·工资 等）需真实 LLM 建议 → 待 key 后补跑（降级本身是正确兜底，非错误）。
3. 评测判定器初版把系统 `status=confirm+need` 误当 `confirm_amount/date/category` 分层比较，导致澄清类误判失败——已修正为语义态映射（eval_runner.semantic_status）后复跑；修正只涉及评测判定代码，不影响业务/解析代码。

## 四、约束遵守
- 全程只读（内存库）；未写入真实账本；未修改 Stage 1 冻结规则、Gold、BLIND、Baseline；评测期间零调优。
- 子集按“实际是否调用 LLM”划分（表中列）；stub 仅管线回归用，不计正式。