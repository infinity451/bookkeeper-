# S3-P3 正式评测报告（第 2 期 · REAL mode 真实 DeepSeek）

> 评测时间：2026-09-08T10:58:26
> git commit：7e8bfbe（评测基线；报告与 raw 为本提交新增，无任何调优/业务改动）
> 运行方式：与 /api/ai/parse 同一 parse_natural_language 主流程（服务层直调，只读内存库，不写正式账本）
> real 日期口径：固定注入 today = 2026-09-07
> LLM：DeepSeek 真实调用（model=deepseek-chat）；llm_fixture/stub 不计入正式
> 冻结基线：50 条评测集（nl_eval_data.py）+ NL-EVAL-50.md 口径；跑分期间零调优

## 一、指标汇总
- **全 50**：n=50 overall 32/50 amount 50/50 date 50/50 type 50/50 category/Top3 32/50 正确澄清 37/37 错误强行分类 0/37 保持未分类 4/4
- **Rule-hit 子集（实际未调 LLM）**：n=27 overall 27/27 amount 27/27 date 27/27 type 27/27 category/Top3 27/27 正确澄清 14/14 错误强行分类 0/14 保持未分类 0/0
- **LLM-hit 子集（实际调用 LLM）**：n=23 overall 5/23 amount 23/23 date 23/23 type 23/23 category/Top3 5/23 正确澄清 23/23 错误强行分类 0/23 保持未分类 4/4

**结论**：overall 32/50；amount 50/50（须 100%）；rule-hit 子集 overall 27/27，llm-hit 子集 overall 5/23。

## 二、样本走向分类
- **实际调用 LLM（LLM-hit）**（23）：L01, L02, L03, L04, L05, L06, L07, L08, L09, L10, L11, I01, I02, I03, I04, I05, N02, N03, U01, U02, U03, G01, G02
- **规则直接完成（rule-hit，未调 LLM，非 confirm）**（13）：R01, R02, R03, R04, R05, R06, R07, R08, R09, N01, C01, C02, C03
- **确定性澄清（confirm，未调 LLM）**（14）：M01, M02, M03, M04, A01, A02, A03, A04, D01, D02, D03, D04, D05, B01
- **error 样本**（0）：无

## 三、50 行逐条
| id | 走向 | 系统态 | need | amount | date | type | 候选 | pass | 期望 |
| R01 | RULE | success | - | 3050 | 2026-09-08 | expense | 餐饮·外卖 | PASS | success:餐饮·外卖 |
| R02 | RULE | success | - | 1800 | 2026-09-06 | expense | 交通出行·打车 | PASS | success:交通出行·打车 |
| R03 | RULE | success | - | 3500 | 2026-09-05 | expense | 餐饮·咖啡奶茶 | PASS | success:餐饮·咖啡奶茶 |
| R04 | RULE | success | - | 5000 | 2026-09-07 | expense | 居住缴费·网络通信 | PASS | success:居住缴费·网络通信 |
| R05 | RULE | success | - | 30000 | 2026-09-06 | expense | 交通出行·火车飞机 | PASS | success:交通出行·火车飞机 |
| R06 | RULE | success | - | 20000 | 2026-09-07 | expense | 交通出行·加油 | PASS | success:交通出行·加油 |
| R07 | RULE | success | - | 4000 | 2026-09-08 | expense | 餐饮·三餐 | PASS | success:餐饮·三餐 |
| R08 | RULE | success | - | 19900 | 2026-09-06 | expense | 购物消费·服装鞋包 | PASS | success:购物消费·服装鞋包 |
| R09 | RULE | success | - | 5800 | 2026-09-07 | expense | 购物消费·数码家电 | PASS | success:购物消费·数码家电 |
| L01 | LLM | confirm_category | category | 2300 | 2026-09-07 | expense | - | FAIL | confirm_category:购物消费·日用品 |
| L02 | LLM | confirm_category | category | 250000 | 2026-09-06 | expense | - | FAIL | confirm_category:居住缴费·房租房贷 |
| L03 | LLM | confirm_category | category | 15000 | 2026-09-07 | expense | - | FAIL | confirm_category:居住缴费·家居维修 |
| L04 | LLM | confirm_category | category | 5000 | 2026-09-07 | expense | - | FAIL | confirm_category:居住缴费·网络通信 |
| L05 | LLM | confirm_category | category | 6000 | 2026-09-07 | expense | - | FAIL | confirm_category:交通出行·打车 |
| L06 | LLM | confirm_category | category | 4500 | 2026-09-07 | expense | - | FAIL | confirm_category:娱乐休闲·影视音乐 |
| L07 | LLM | confirm_category | category | 2500 | 2026-09-07 | expense | 医疗健康·药品 | PASS | confirm_category:医疗健康·药品 |
| L08 | LLM | confirm_category | category | 12000 | 2026-09-07 | expense | - | FAIL | confirm_category:购物消费·其他购物 |
| L09 | LLM | confirm_category | category | 30000 | 2026-09-07 | expense | - | FAIL | confirm_category:购物消费·服装鞋包 |
| L10 | LLM | confirm_category | category | 2500 | 2026-09-07 | expense | - | FAIL | confirm_category:娱乐休闲·会员订阅 |
| L11 | LLM | confirm_category | category | 18000 | 2026-09-07 | expense | - | FAIL | confirm_category:娱乐休闲·娱乐活动 |
| I01 | LLM | confirm_category | category | 1000000 | 2026-09-07 | income | 其他收入·其他 | FAIL | confirm_category:工资薪酬·工资 |
| I02 | LLM | confirm_category | category | 10000 | 2026-09-07 | income | 其他收入·其他 | FAIL | confirm_category:红包礼金·红包 |
| I03 | LLM | confirm_category | category | 80000 | 2026-09-07 | income | 其他收入·其他 | FAIL | confirm_category:兼职经营·兼职收入 |
| I04 | LLM | confirm_category | category | 30000 | 2026-09-07 | income | 其他收入·其他 | FAIL | confirm_category:退款报销·消费报销 |
| I05 | LLM | confirm_category | category | 8800 | 2026-09-07 | income | 其他收入·其他 | FAIL | confirm_category:退款报销·其他退款报销 |
| M01 | CONF | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| M02 | CONF | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| M03 | CONF | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| M04 | CONF | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| A01 | CONF | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| A02 | CONF | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| A03 | CONF | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| A04 | CONF | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |
| D01 | CONF | confirm_date | date | 10000 | None | expense | - | PASS | confirm_date: |
| D02 | CONF | confirm_date | date | 5000 | None | expense | - | PASS | confirm_date: |
| D03 | CONF | confirm_date | date | 5000 | None | expense | - | PASS | confirm_date: |
| D04 | CONF | confirm_date | date | 2000 | None | expense | - | PASS | confirm_date: |
| D05 | CONF | confirm_date | date | 10000 | None | expense | - | PASS | confirm_date: |
| N01 | RULE | success | - | 2000 | 2026-09-07 | expense | 餐饮·外卖 | PASS | success:餐饮·外卖 |
| N02 | LLM | confirm_category | category | 1500 | 2026-09-07 | expense | - | FAIL | confirm_category:餐饮·买菜 |
| N03 | LLM | confirm_category | category | 10000 | 2026-09-07 | expense | - | PASS | confirm_category:unclassified |
| C01 | RULE | success | - | 2200 | 2026-09-07 | expense | 餐饮·三餐 | PASS | success:餐饮·三餐 |
| C02 | RULE | success | - | 600 | 2026-09-07 | expense | 餐饮·咖啡奶茶 | PASS | success:餐饮·咖啡奶茶 |
| C03 | RULE | success | - | 2850 | 2026-09-07 | expense | 餐饮·咖啡奶茶 | PASS | success:餐饮·咖啡奶茶 |
| U01 | LLM | confirm_category | category | 4500 | 2026-09-07 | expense | - | PASS | confirm_category:unclassified |
| U02 | LLM | confirm_category | category | 10000 | 2026-09-07 | expense | - | PASS | confirm_category:unclassified |
| U03 | LLM | confirm_category | category | 3000 | 2026-09-07 | expense | - | PASS | confirm_category:unclassified |
| G01 | LLM | confirm_category | category | 1200 | 2026-09-07 | expense | - | FAIL | confirm_category: |
| G02 | LLM | confirm_category | category | 8000 | 2026-09-07 | expense | - | FAIL | confirm_category: |
| B01 | CONF | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: |

## 四、异常与说明
- error 样本 0 条：无
- 约束遵守：只读、不写正式账本；未改 Stage 1 冻结规则/Gold/BLIND/Baseline；跑分期间零调优；原始结果见 S3-EVAL-RAW.json。