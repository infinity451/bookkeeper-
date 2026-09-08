# S3-P3 LLM 候选诊断报告（真实 DeepSeek · 证据链 v3）

> 生成 2026-09-08T11:28:19 | today=2026-09-07
> meta：provider=deepseek model=deepseek-chat http_status=200(ok) LLM 调用 23 次，平均延迟 1020 ms（仅元数据，无请求正文/key/Authorization）

## 一、23 条 LLM-hit 证据链
| id | 原始建议(raw) | 丢弃(dropped:reason) | 最终候选(final) | 期望 | PASS | 失败分类 |
| L01 | 购物·日用百货｜食品·零食 | 购物·日用百货:not_in_tree；食品·零食:not_in_tree | - | confirm_category:购物消费·日用品 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| L02 | 居住·房租 | 居住·房租:not_in_tree | - | confirm_category:居住缴费·房租房贷 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| L03 | 生活服务·家政保洁 | 生活服务·家政保洁:not_in_tree | - | confirm_category:居住缴费·家居维修 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| L04 | 通讯·话费 | 通讯·话费:not_in_tree | - | confirm_category:居住缴费·网络通信 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| L05 | 交通·出租车｜交通·机场 | 交通·出租车:not_in_tree；交通·机场:not_in_tree | - | confirm_category:交通出行·打车 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| L06 | 娱乐·电影｜休闲·观影 | 娱乐·电影:not_in_tree；休闲·观影:not_in_tree | - | confirm_category:娱乐休闲·影视音乐 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| L07 | 医疗健康·药品 | - | 医疗健康·药品 | confirm_category:医疗健康·药品 | PASS | - |
| L08 | 宠物·宠物用品｜生活·日常消费 | 宠物·宠物用品:not_in_tree；生活·日常消费:not_in_tree | - | confirm_category:购物消费·其他购物 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| L09 | 服饰·鞋靴｜购物·百货 | 服饰·鞋靴:not_in_tree；购物·百货:not_in_tree | - | confirm_category:购物消费·服装鞋包 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| L10 | 娱乐·会员订阅｜日常消费·线上消费 | 娱乐·会员订阅:not_in_tree；日常消费·线上消费:not_in_tree | - | confirm_category:娱乐休闲·会员订阅 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| L11 | 娱乐·游乐场｜休闲·景点门票｜亲子·游乐 | 娱乐·游乐场:not_in_tree；休闲·景点门票:not_in_tree；亲子·游乐:not_in_tree | - | confirm_category:娱乐休闲·娱乐活动 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| I01 | 收入·工资 | 收入·工资:not_in_tree | 其他收入·其他 | confirm_category:工资薪酬·工资 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| I02 | 社交·红包 | 社交·红包:not_in_tree | 其他收入·其他 | confirm_category:红包礼金·红包 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| I03 | 收入·二手交易｜收入·其他 | 收入·二手交易:not_in_tree；收入·其他:not_in_tree | 其他收入·其他 | confirm_category:兼职经营·兼职收入 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| I04 | 收入·报销 | 收入·报销:not_in_tree | 其他收入·其他 | confirm_category:退款报销·消费报销 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| I05 | - | - | 其他收入·其他 | confirm_category:退款报销·其他退款报销 | FAIL | LLM理解错误（模型未给建议） |
| N02 | 食品·水果 | 食品·水果:not_in_tree | - | confirm_category:餐饮·买菜 | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| N03 | 转账·还款｜人情往来·还款｜其他·转账 | 转账·还款:not_in_tree；人情往来·还款:not_in_tree；其他·转账:not_in_tree | - | confirm_category:unclassified | PASS | - |
| U01 | 购物·电商平台｜日用百货·网购｜食品酒水·零食 | 购物·电商平台:not_in_tree；日用百货·网购:not_in_tree；食品酒水·零食:not_in_tree | - | confirm_category:unclassified | PASS | - |
| U02 | 转账·个人转账 | 转账·个人转账:not_in_tree | - | confirm_category:unclassified | PASS | - |
| U03 | 娱乐·数字消费｜购物·线上购物｜其他·其他支出 | 娱乐·数字消费:not_in_tree；购物·线上购物:not_in_tree；其他·其他支出:not_in_tree | - | confirm_category:unclassified | PASS | - |
| G01 | 食品烟酒·休闲食品｜食品烟酒·其他食品 | 食品烟酒·休闲食品:not_in_tree；食品烟酒·其他食品:not_in_tree | - | confirm_category: | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |
| G02 | 食品·粮油副食｜食品·蔬菜水果 | 食品·粮油副食:not_in_tree；食品·蔬菜水果:not_in_tree | - | confirm_category: | FAIL | vocabulary 不匹配（建议不在本类目树词汇内） |

## 二、LLM-hit 失败归类（18 条）
- **vocabulary 不匹配（建议不在本类目树词汇内）**（17）：L01, L02, L03, L04, L05, L06, L08, L09, L10, L11, I01, I02, I03, I04, N02, G01, G02
- **LLM理解错误（模型未给建议）**（1）：I05

### 各类样例（原始建议 vs 期望）
- vocabulary 不匹配（建议不在本类目树词汇内）：L01 raw=['购物·日用百货', '食品·零食'] → expected=购物消费·日用品
- LLM理解错误（模型未给建议）：I05 raw=[] → expected=退款报销·其他退款报销

## 三、Baseline 复核
- 诊断重跑（trace 开启不改变业务行为）：overall 32/50 与首轮一致 → **64% Baseline 保持**（amount 100%、date/type 100%、正确澄清 37/37、错误强分类 0、保持未分类 4/4）。
- 约束：未修改 Prompt / Stage 1 规则 / Gold / BLIND / Baseline；零调优；仅诊断、不提出代码优化方案。
- 原始诊断数据：S3-EVAL-DIAG-RAW.json（含 result._trace；不含请求正文/key/Authorization）。