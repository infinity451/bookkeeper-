"""Stage 3 · S3-P3 自然语言评测集草案（50 条 · DRAFT 待 Reviewer 审查后冻结）。

字段约定：
- id：编号（R=规则命中 / L=规则未命中-LLM段 / I=收入 / M=缺金额 / A=金额歧义 /
       D=日期歧义 / N=无日期(默认今天) / C=口语化正常 / U=应保持未分类 / G=类目歧义 / B=边界）
- expected.amount：整数分；None=应进金额澄清（confirm_amount）
- expected.date_mode：exact=文本含显式日期(expected.date 给出)；
    today/yesterday/tomorrow=相对词；today_default=无日期词默认今天；clarify=日期歧义须澄清
- expected.type：expense|income
- expected.category：叶子路径（一级·二级）或 "unclassified"（应保持未分类）或 None（类目歧义不指定，仅需可确认候选）
- expected.status：success | confirm_category | confirm_amount | confirm_date
- llm_fixture：仅"规则未命中→LLM 段"样本用于 stub 评测（不联网打桩时模拟 LLM 建议，
  按样本语义预期给定；人工验收真 key 模式忽略它由真 LLM 返回）。
约束：金额/日期/类型 expected 严格按当前确定性解析规则定义；类目按当前类目树；
冻结后不得依据评测结果修改 prompt/代码/规则再刷分。
"""

NL_EVAL_SAMPLES = [
    # ---- 规则命中（success，无需 LLM）----
    {"id": "R01", "scenario": "rule-hit", "text": "美团外卖 30.5元 明天",
     "expected": {"amount": 3050, "date_mode": "tomorrow", "date": "", "type": "expense", "category": "餐饮·外卖", "status": "success"}},
    {"id": "R02", "scenario": "rule-hit", "text": "滴滴打车 18元 昨天",
     "expected": {"amount": 1800, "date_mode": "yesterday", "date": "", "type": "expense", "category": "交通出行·打车", "status": "success"}},
    {"id": "R03", "scenario": "rule-hit", "text": "星巴克咖啡 35元 2026-09-05",
     "expected": {"amount": 3500, "date_mode": "exact", "date": "2026-09-05", "type": "expense", "category": "餐饮·咖啡奶茶", "status": "success"}},
    {"id": "R04", "scenario": "rule-hit", "text": "交中国联通话费 50元",
     "expected": {"amount": 5000, "date_mode": "today_default", "date": "", "type": "expense", "category": "居住缴费·网络通信", "status": "success"}},
    {"id": "R05", "scenario": "rule-hit", "text": "铁路12306买票 300元 昨天",
     "expected": {"amount": 30000, "date_mode": "yesterday", "date": "", "type": "expense", "category": "交通出行·火车飞机", "status": "success"}},
    {"id": "R06", "scenario": "rule-hit", "text": "中石化加油 200元 今天",
     "expected": {"amount": 20000, "date_mode": "today", "date": "", "type": "expense", "category": "交通出行·加油", "status": "success"}},
    {"id": "R07", "scenario": "rule-hit", "text": "肯德基套餐 40元 明天",
     "expected": {"amount": 4000, "date_mode": "tomorrow", "date": "", "type": "expense", "category": "餐饮·三餐", "status": "success"}},
    {"id": "R08", "scenario": "rule-hit", "text": "优衣库买件衣服 199元 昨天",
     "expected": {"amount": 19900, "date_mode": "yesterday", "date": "", "type": "expense", "category": "购物消费·服装鞋包", "status": "success"}},
    {"id": "R09", "scenario": "rule-hit", "text": "京东买配件 58元 今天",
     "expected": {"amount": 5800, "date_mode": "today", "date": "", "type": "expense", "category": "购物消费·数码家电", "status": "success"}},
    # ---- 规则未命中 → LLM 段（confirm_category，候选应含 expected.category）----
    {"id": "L01", "scenario": "llm-hit", "text": "楼下便利店买日用品 23元 今天",
     "expected": {"amount": 2300, "date_mode": "today", "date": "", "type": "expense", "category": "购物消费·日用品", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": ["购物消费·日用品"]}},
    {"id": "L02", "scenario": "llm-hit", "text": "房租到期交房租 2500元 昨天",
     "expected": {"amount": 250000, "date_mode": "yesterday", "date": "", "type": "expense", "category": "居住缴费·房租房贷", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": ["居住缴费·房租房贷"]}},
    {"id": "L03", "scenario": "llm-hit", "text": "请了保洁打扫卫生 150元 今天",
     "expected": {"amount": 15000, "date_mode": "today", "date": "", "type": "expense", "category": "居住缴费·家居维修", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": ["居住缴费·家居维修"]}},
    {"id": "L04", "scenario": "llm-hit", "text": "充了 50元 话费",
     "expected": {"amount": 5000, "date_mode": "today_default", "date": "", "type": "expense", "category": "居住缴费·网络通信", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": ["居住缴费·网络通信"]}},
    {"id": "L05", "scenario": "llm-hit", "text": "打车去机场 60元",
     "expected": {"amount": 6000, "date_mode": "today_default", "date": "", "type": "expense", "category": "交通出行·打车", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": ["交通出行·打车"]}},
    {"id": "L06", "scenario": "llm-hit", "text": "和朋友看了场电影 45元",
     "expected": {"amount": 4500, "date_mode": "today_default", "date": "", "type": "expense", "category": "娱乐休闲·影视音乐", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": ["娱乐休闲·影视音乐"]}},
    {"id": "L07", "scenario": "llm-hit", "text": "买感冒药 25元",
     "expected": {"amount": 2500, "date_mode": "today_default", "date": "", "type": "expense", "category": "医疗健康·药品", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": ["医疗健康·药品"]}},
    {"id": "L08", "scenario": "llm-hit", "text": "宠物店买猫粮 120元",
     "expected": {"amount": 12000, "date_mode": "today_default", "date": "", "type": "expense", "category": "购物消费·其他购物", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": ["购物消费·其他购物"]}},
    {"id": "L09", "scenario": "llm-hit", "text": "买了双运动鞋 300元",
     "expected": {"amount": 30000, "date_mode": "today_default", "date": "", "type": "expense", "category": "购物消费·服装鞋包", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": ["购物消费·服装鞋包"]}},
    {"id": "L10", "scenario": "llm-hit", "text": "开了个视频会员 25元",
     "expected": {"amount": 2500, "date_mode": "today_default", "date": "", "type": "expense", "category": "娱乐休闲·会员订阅", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": ["娱乐休闲·会员订阅"]}},
    {"id": "L11", "scenario": "llm-hit", "text": "周末去游乐园玩 180元",
     "expected": {"amount": 18000, "date_mode": "today_default", "date": "", "type": "expense", "category": "娱乐休闲·娱乐活动", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": ["娱乐休闲·娱乐活动"]}},
    # ---- 收入（confirm_category，income）----
    {"id": "I01", "scenario": "income", "text": "收到工资 10000元 今天",
     "expected": {"amount": 1000000, "date_mode": "today", "date": "", "type": "income", "category": "工资薪酬·工资", "status": "confirm_category"},
     "llm_fixture": {"direction": "income", "suggestions": ["工资薪酬·工资"]}},
    {"id": "I02", "scenario": "income", "text": "微信红包收到 100元",
     "expected": {"amount": 10000, "date_mode": "today_default", "date": "", "type": "income", "category": "红包礼金·红包", "status": "confirm_category"},
     "llm_fixture": {"direction": "income", "suggestions": ["红包礼金·红包"]}},
    {"id": "I03", "scenario": "income", "text": "闲鱼卖出收款 800元",
     "expected": {"amount": 80000, "date_mode": "today_default", "date": "", "type": "income", "category": "兼职经营·兼职收入", "status": "confirm_category"},
     "llm_fixture": {"direction": "income", "suggestions": ["兼职经营·兼职收入"]}},
    {"id": "I04", "scenario": "income", "text": "报销到账 300元",
     "expected": {"amount": 30000, "date_mode": "today_default", "date": "", "type": "income", "category": "退款报销·消费报销", "status": "confirm_category"},
     "llm_fixture": {"direction": "income", "suggestions": ["退款报销·消费报销"]}},
    {"id": "I05", "scenario": "income", "text": "收到退款 88元",
     "expected": {"amount": 8800, "date_mode": "today_default", "date": "", "type": "income", "category": "退款报销·其他退款报销", "status": "confirm_category"},
     "llm_fixture": {"direction": "income", "suggestions": ["退款报销·其他退款报销"]}},
    # ---- 缺金额（confirm_amount）----
    {"id": "M01", "scenario": "missing-amount", "text": "楼下超市买了点东西 今天",
     "expected": {"amount": None, "date_mode": "today", "date": "", "type": "expense", "category": None, "status": "confirm_amount"}},
    {"id": "M02", "scenario": "missing-amount", "text": "打车去公司 昨天",
     "expected": {"amount": None, "date_mode": "yesterday", "date": "", "type": "expense", "category": None, "status": "confirm_amount"}},
    {"id": "M03", "scenario": "missing-amount", "text": "买了杯咖啡",
     "expected": {"amount": None, "date_mode": "today_default", "date": "", "type": "expense", "category": None, "status": "confirm_amount"}},
    {"id": "M04", "scenario": "missing-amount", "text": "三十块钱的早餐",
     "expected": {"amount": None, "date_mode": "today_default", "date": "", "type": "expense", "category": None, "status": "confirm_amount"}},
    # ---- 金额歧义（confirm_amount）----
    {"id": "A01", "scenario": "amount-ambiguous", "text": "美团外卖 30.5元 和 18元 今天",
     "expected": {"amount": None, "date_mode": "today", "date": "", "type": "expense", "category": None, "status": "confirm_amount"}},
    {"id": "A02", "scenario": "amount-ambiguous", "text": "超市买了 30块5 的东西",
     "expected": {"amount": None, "date_mode": "today_default", "date": "", "type": "expense", "category": None, "status": "confirm_amount"}},
    {"id": "A03", "scenario": "amount-ambiguous", "text": "打车 30.555元",
     "expected": {"amount": None, "date_mode": "today_default", "date": "", "type": "expense", "category": None, "status": "confirm_amount"}},
    {"id": "A04", "scenario": "amount-ambiguous", "text": "咖啡 15元 蛋糕 20元",
     "expected": {"amount": None, "date_mode": "today_default", "date": "", "type": "expense", "category": None, "status": "confirm_amount"}},
    # ---- 日期歧义（confirm_date）----
    {"id": "D01", "scenario": "date-ambiguous", "text": "周五和朋友吃饭 100元",
     "expected": {"amount": 10000, "date_mode": "clarify", "date": "", "type": "expense", "category": None, "status": "confirm_date"}},
    {"id": "D02", "scenario": "date-ambiguous", "text": "今天和明天各一笔 50元",
     "expected": {"amount": 5000, "date_mode": "clarify", "date": "", "type": "expense", "category": None, "status": "confirm_date"}},
    {"id": "D03", "scenario": "date-ambiguous", "text": "星期三充话费 50元",
     "expected": {"amount": 5000, "date_mode": "clarify", "date": "", "type": "expense", "category": None, "status": "confirm_date"}},
    {"id": "D04", "scenario": "date-ambiguous", "text": "昨天和前天都买了咖啡 20元",
     "expected": {"amount": 2000, "date_mode": "clarify", "date": "", "type": "expense", "category": None, "status": "confirm_date"}},
    {"id": "D05", "scenario": "date-ambiguous", "text": "周六去学车 100元",
     "expected": {"amount": 10000, "date_mode": "clarify", "date": "", "type": "expense", "category": None, "status": "confirm_date"}},
    # ---- 无日期词 → 默认今天 ----
    {"id": "N01", "scenario": "no-date", "text": "美团外卖 20元",
     "expected": {"amount": 2000, "date_mode": "today_default", "date": "", "type": "expense", "category": "餐饮·外卖", "status": "success"}},
    {"id": "N02", "scenario": "no-date", "text": "楼下水果店买水果 15元",
     "expected": {"amount": 1500, "date_mode": "today_default", "date": "", "type": "expense", "category": "餐饮·买菜", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": ["餐饮·买菜"]}},
    {"id": "N03", "scenario": "no-date", "text": "给朋友还钱 100元",
     "expected": {"amount": 10000, "date_mode": "today_default", "date": "", "type": "expense", "category": "unclassified", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": []}},
    # ---- 口语化正常 ----
    {"id": "C01", "scenario": "colloquial", "text": "中午在沙县小吃点了个套餐 22块",
     "expected": {"amount": 2200, "date_mode": "today_default", "date": "", "type": "expense", "category": "餐饮·三餐", "status": "success"}},
    {"id": "C02", "scenario": "colloquial", "text": "下班买杯蜜雪冰城 6元",
     "expected": {"amount": 600, "date_mode": "today_default", "date": "", "type": "expense", "category": "餐饮·咖啡奶茶", "status": "success"}},
    {"id": "C03", "scenario": "colloquial", "text": "早上买了杯瑞幸 28.5",
     "expected": {"amount": 2850, "date_mode": "today_default", "date": "", "type": "expense", "category": "餐饮·咖啡奶茶", "status": "success"}},
    # ---- 应保持未分类 ----
    {"id": "U01", "scenario": "unclassified-keep", "text": "拼多多下单 45元",
     "expected": {"amount": 4500, "date_mode": "today_default", "date": "", "type": "expense", "category": "unclassified", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": []}},
    {"id": "U02", "scenario": "unclassified-keep", "text": "转账给同学 100元",
     "expected": {"amount": 10000, "date_mode": "today_default", "date": "", "type": "expense", "category": "unclassified", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": []}},
    {"id": "U03", "scenario": "unclassified-keep", "text": "App Store 消费 30元",
     "expected": {"amount": 3000, "date_mode": "today_default", "date": "", "type": "expense", "category": "unclassified", "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": []}},
    # ---- 类目歧义（confirm_category，≥2 候选即可，不指定单一路径）----
    {"id": "G01", "scenario": "category-ambiguous", "text": "小卖部买了点零食 12元",
     "expected": {"amount": 1200, "date_mode": "today_default", "date": "", "type": "expense", "category": None, "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": ["餐饮·零食饮料", "购物消费·日用品"]}},
    {"id": "G02", "scenario": "category-ambiguous", "text": "超市买米买菜 80元",
     "expected": {"amount": 8000, "date_mode": "today_default", "date": "", "type": "expense", "category": None, "status": "confirm_category"},
     "llm_fixture": {"direction": "expense", "suggestions": ["购物消费·日用品", "餐饮·买菜"]}},
    # ---- 边界 ----
    {"id": "B01", "scenario": "boundary", "text": "请帮我记一笔",
     "expected": {"amount": None, "date_mode": "today_default", "date": "", "type": "expense", "category": None, "status": "confirm_amount"}},
]


def summary() -> dict:
    """场景分布统计（自检 50 条与覆盖）。"""
    from collections import Counter
    n = len(NL_EVAL_SAMPLES)
    sc = Counter(s["scenario"] for s in NL_EVAL_SAMPLES)
    st = Counter(s["expected"]["status"] for s in NL_EVAL_SAMPLES)
    return {"total": n, "scenario": dict(sc), "expected_status": dict(st)}
