# S3-P3 scope 修复后评测报告（REAL · vocabulary 对齐）

> 时间 2026-09-08T11:56:42 | today=2026-09-07 | commit 见 git log（修复 382cca6 之后）
> 变更：默认真实 LLM 调用注入冻结类目树叶子清单（唯一改动，非调优/非扩树）

## 一、指标对比（vs 修复前 64% Baseline = S3-EVAL-REPORT-2.md）
- ALL：overall 46/50（修复前 32/50）| amount 50/50 | date 50/50 | type 50/50 | category/Top3 46/50 | 正确澄清 37/37 | 错误强分类 0/37 | 保持未分类 4/4
- Rule-hit 子集：overall 13/13（修复前 27/27 保持要求）
- LLM-hit 子集：overall 19/23（修复前 5/23）

## 二、LLM-hit 失败归类对比
- 修复前：vocabulary 不匹配 17、LLM理解错误(未给建议) 1（I05）
- 修复后：**LLM理解错误（给出但与期望不符）4 条（L06/N02/G01/I03），vocabulary 不匹配 0**
  - L06 看电影→模型给「娱乐休闲·娱乐活动」（期望 影视音乐）；N02 水果店→「餐饮·零食饮料」（期望 买菜）；
    G01 歧义样本仅给单候选「餐饮·零食饮料」（评测口径要求 ≥2 候选）；I03 闲鱼→给了「兼职经营·生意经营/资产收入·设备/物品出租/其他收入·其他」但未含期望「兼职收入」。
  - 说明：I03 中「资产收入·设备/物品出租」因**该叶子名本身含 `/`**，服务端按 `/` 拆分判 format_invalid（解析边界，非模型词汇错误）。
- 观察（不改动，仅记录）：① I03 模型建议含默认叶「其他收入·其他」→ 候选出现重复项（LLM 建议命中默认叶时去重缺失）；② 树内含 `/` 的叶子名（如 资产收入·设备/物品出租）被建议时会被服务端 format 拒绝。以上未做顺手修复。

## 三、50 行逐条（scope 修复后）
| id | 系统态 | need | amount | date | type | 候选(final) | PASS | 期望 | 丢弃原因 |
| R01 | success | - | 3050 | 2026-09-08 | expense | 餐饮·外卖 | PASS | success:餐饮·外卖 | - |
| R02 | success | - | 1800 | 2026-09-06 | expense | 交通出行·打车 | PASS | success:交通出行·打车 | - |
| R03 | success | - | 3500 | 2026-09-05 | expense | 餐饮·咖啡奶茶 | PASS | success:餐饮·咖啡奶茶 | - |
| R04 | success | - | 5000 | 2026-09-07 | expense | 居住缴费·网络通信 | PASS | success:居住缴费·网络通信 | - |
| R05 | success | - | 30000 | 2026-09-06 | expense | 交通出行·火车飞机 | PASS | success:交通出行·火车飞机 | - |
| R06 | success | - | 20000 | 2026-09-07 | expense | 交通出行·加油 | PASS | success:交通出行·加油 | - |
| R07 | success | - | 4000 | 2026-09-08 | expense | 餐饮·三餐 | PASS | success:餐饮·三餐 | - |
| R08 | success | - | 19900 | 2026-09-06 | expense | 购物消费·服装鞋包 | PASS | success:购物消费·服装鞋包 | - |
| R09 | success | - | 5800 | 2026-09-07 | expense | 购物消费·数码家电 | PASS | success:购物消费·数码家电 | - |
| L01 | confirm_category | category | 2300 | 2026-09-07 | expense | 购物消费·日用品 | PASS | confirm_category:购物消费·日用品 | - |
| L02 | confirm_category | category | 250000 | 2026-09-06 | expense | 居住缴费·房租房贷 | PASS | confirm_category:居住缴费·房租房贷 | - |
| L03 | confirm_category | category | 15000 | 2026-09-07 | expense | 居住缴费·家居维修 | PASS | confirm_category:居住缴费·家居维修 | - |
| L04 | confirm_category | category | 5000 | 2026-09-07 | expense | 居住缴费·网络通信 | PASS | confirm_category:居住缴费·网络通信 | - |
| L05 | confirm_category | category | 6000 | 2026-09-07 | expense | 交通出行·打车 | PASS | confirm_category:交通出行·打车 | - |
| L06 | confirm_category | category | 4500 | 2026-09-07 | expense | 娱乐休闲·娱乐活动 | FAIL | confirm_category:娱乐休闲·影视音乐 | - |
| L07 | confirm_category | category | 2500 | 2026-09-07 | expense | 医疗健康·药品 | PASS | confirm_category:医疗健康·药品 | - |
| L08 | confirm_category | category | 12000 | 2026-09-07 | expense | 购物消费·其他购物 | PASS | confirm_category:购物消费·其他购物 | - |
| L09 | confirm_category | category | 30000 | 2026-09-07 | expense | 购物消费·服装鞋包 | PASS | confirm_category:购物消费·服装鞋包 | - |
| L10 | confirm_category | category | 2500 | 2026-09-07 | expense | 娱乐休闲·会员订阅 | PASS | confirm_category:娱乐休闲·会员订阅 | - |
| L11 | confirm_category | category | 18000 | 2026-09-07 | expense | 娱乐休闲·娱乐活动 | PASS | confirm_category:娱乐休闲·娱乐活动 | - |
| I01 | confirm_category | category | 1000000 | 2026-09-07 | income | 其他收入·其他｜工资薪酬·工资 | PASS | confirm_category:工资薪酬·工资 | - |
| I02 | confirm_category | category | 10000 | 2026-09-07 | income | 其他收入·其他｜红包礼金·红包 | PASS | confirm_category:红包礼金·红包 | - |
| I03 | confirm_category | category | 80000 | 2026-09-07 | income | 其他收入·其他｜兼职经营·生意经营｜其他收入·其他 | FAIL | confirm_category:兼职经营·兼职收入 | 资产收入·设备/物品出租:format_invalid |
| I04 | confirm_category | category | 30000 | 2026-09-07 | income | 其他收入·其他｜退款报销·消费报销 | PASS | confirm_category:退款报销·消费报销 | - |
| I05 | confirm_category | category | 8800 | 2026-09-07 | income | 其他收入·其他｜退款报销·商品退款｜退款报销·服务退款｜退款报销·其他退款报销 | PASS | confirm_category:退款报销·其他退款报销 | - |
| M01 | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: | - |
| M02 | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: | - |
| M03 | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: | - |
| M04 | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: | - |
| A01 | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: | - |
| A02 | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: | - |
| A03 | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: | - |
| A04 | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: | - |
| D01 | confirm_date | date | 10000 | None | expense | - | PASS | confirm_date: | - |
| D02 | confirm_date | date | 5000 | None | expense | - | PASS | confirm_date: | - |
| D03 | confirm_date | date | 5000 | None | expense | - | PASS | confirm_date: | - |
| D04 | confirm_date | date | 2000 | None | expense | - | PASS | confirm_date: | - |
| D05 | confirm_date | date | 10000 | None | expense | - | PASS | confirm_date: | - |
| N01 | success | - | 2000 | 2026-09-07 | expense | 餐饮·外卖 | PASS | success:餐饮·外卖 | - |
| N02 | confirm_category | category | 1500 | 2026-09-07 | expense | 餐饮·零食饮料 | FAIL | confirm_category:餐饮·买菜 | - |
| N03 | confirm_category | category | 10000 | 2026-09-07 | expense | 人情往来·红包礼金 | PASS | confirm_category:unclassified | - |
| C01 | success | - | 2200 | 2026-09-07 | expense | 餐饮·三餐 | PASS | success:餐饮·三餐 | - |
| C02 | success | - | 600 | 2026-09-07 | expense | 餐饮·咖啡奶茶 | PASS | success:餐饮·咖啡奶茶 | - |
| C03 | success | - | 2850 | 2026-09-07 | expense | 餐饮·咖啡奶茶 | PASS | success:餐饮·咖啡奶茶 | - |
| U01 | confirm_category | category | 4500 | 2026-09-07 | expense | 购物消费·其他购物 | PASS | confirm_category:unclassified | - |
| U02 | confirm_category | category | 10000 | 2026-09-07 | expense | 人情往来·红包礼金 | PASS | confirm_category:unclassified | - |
| U03 | confirm_category | category | 3000 | 2026-09-07 | expense | 娱乐休闲·会员订阅｜娱乐休闲·游戏｜购物消费·数码家电 | PASS | confirm_category:unclassified | - |
| G01 | confirm_category | category | 1200 | 2026-09-07 | expense | 餐饮·零食饮料 | FAIL | confirm_category: | - |
| G02 | confirm_category | category | 8000 | 2026-09-07 | expense | 餐饮·买菜｜餐饮·三餐 | PASS | confirm_category: | - |
| B01 | confirm_amount | amount | None | None | expense | - | PASS | confirm_amount: | - |

## 四、约束与说明
- 仅改动：默认真实 LLM 调用注入冻结树叶子清单（scope）；未改 Stage1 规则/Gold/BLIND/评测答案/金额日期解析/未分类行为；零其它调优。
- 原始数据：S3-EVAL-RAW-SCOPE.json（含 result._trace；无请求正文/key）。