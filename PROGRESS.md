# 进度记录（PROGRESS）

## 开工回执（任务 0 · 第 6 步，≤10 行）

- **理解目标**：当前执行目标 = 阶段 0（数据模型+类目体系）+ 阶段 1（手动记账+纯规则分类）；严格以【公共契约】为对齐基准，不自我扩展。
- **执行顺序**：核对环境 → 建骨架+hello → db(外键) → 数据模型 → 删除保护/seed → 金额解析 → 各自自测。
- **最大风险**：① SQLite 默认关闭外键会令删除保护失效——已用 `PRAGMA foreign_keys=ON`（每个连接）解决并验证；② 金额浮点精度——已用整数分存储 + 拒绝超两位小数（不静默舍入）；③ 内置规则库红线——不得以 samples/ 判卷样本为输入。

## 已完成

### 任务 0：环境 + 骨架
- 项目内独立 venv（`.venv`，Python 3.12.3）；`requirements.txt` 锁定范围（清华源已装：fastapi 0.141.1 / uvicorn 0.52.4 / sqlalchemy 2.0.52 / jinja2 3.1.6 / python-multipart 0.0.32 / pytest 9.1.1）。
- 建【公共契约】目录骨架：`app/`、`app/services/`、`tests/self/`、`samples/`、`tests/`、`data/`。
- `app/main.py` 建 FastAPI 实例 + `run.py` 启动；**验证：`http://127.0.0.1:8000/` 返回 `200 {"message":"hello"}`**。

### 任务 0.1：数据模型（Category / Transaction / UserRule）
- `app/models.py` 三类模型，字段名/类型按契约；金额整数分、时间 UTC（naive）、`kind` 二级继承一级。
- 枚举校验：`pay_method`(固定集)、`tx_type`、`classification_source`、`kind` 非法即 ValueError。
- 外键/索引：`Transaction.category_id`、`UserRule.category_id` 外键；索引(created: tx_date, category_id)。
- 删除保护：`app/services/category.py: delete_category()`，契约五类阻止（is_system / 非叶子 / 被交易引 / 被用户规则引 / 被内置规则引）并可读提示。
- **测试结果：`tests/self/test_models.py` 17 用例全部通过（pytest，内存 SQLite，每用例独立会话）。**

### 任务 0.2：类目 seed（幂等）
- `seed_categories()`：一级支出 9 类 + 一级「收入」（含预置二级），`is_system` 兜底（其他/其他收入）标 True；幂等。
- **测试：seed 两次类目不重复；树完整（10 个一级，收入分支齐全）。**

### 金额解析（0.1 反向验证：非法金额报错）
- `app/services/amount.py: parse_amount_to_cents()`：金额转分，最多两位小数、>0，非法即 ValueError（不四舍五入）。
- **测试：`tests/self/test_amount.py` 11 用例全部通过。**

### 任务 1.1 记账页
- `app/services/classify.py`：实现 `classify()` 基础匹配（归一化/子串/user_rule>builtin/等长歧义→未分类）；`classify()` 契约入口（内部 SessionLocal）+ `_classify(session,...)`（供记账同事务复用）。
- `app/services/transaction.py`：`create_transaction()` 承载入库校验 + 自动分类前置（手动/自动分类/未命中兜底或报错）。
- `app/services/category.py`：新增 `get_category_tree()`（两级类目树，供表单级联）。
- `app/main.py` + `app/templates/add.html`：`GET/POST /add` 记账页（金额/类型/叶子类目/日期默认今天/备注/支付方式/分类方式，类型与分类方式联动，失败回填错误）。
- **验收通过**：Web 录入 10 笔（含收入 2、自动分类 3）全部入库正确，`classification_source` 正确（3×builtin_rule、5×manual 支出、2×manual 收入），金额正确转分（已贴实际输出）。
- 小 bug 修复：POST 成功后 `?ok=1` 的保存成功提示（GET 路由读取 query 参数）。

### 类目体系调整（领导纪要，2026-09）
- **支出类目**：一级 9 个（餐饮/交通出行/购物消费/居住缴费/娱乐休闲/医疗健康/学习工作/人情往来/其他），各自二级按纪要。
- **收入类目独立（本次新增）**：与支出彻底分开，一级 7 个（工资薪酬/兼职经营/投资理财/资产收入/退款报销/红包礼金/其他收入），各自带二级叶子；不再有单一"收入"根。`is_system` 兜底：支出"其他"→"其他"、收入"其他收入"→"其他"。选收入只展示收入类目、选支出只展示支出类目（`get_category_tree(kind=...)` 过滤，`/add` 联动）。
- **「商户」与「分类」彻底分开（方案 1）**：不新增 Merchant 表（守公共契约，模型仍 Category/Transaction/UserRule 三类）；商户仅为分类识别维度，以 `merchant_token → category_id` 存在于内置规则（`merchant` 字段）与 UserRule。未来真实需求再经新任务书扩展模型。
- 内置规则库为 `merchant → category_path` 输出映射（仅支出命中）：美团/饿了么→餐饮·外卖、星巴克→餐饮·咖啡奶茶、滴滴/高德打车→交通出行·打车、京东→购物消费·数码家电；收入不自动分类（默认归"收入·其他"，可手动调整）。
- 演示库 `data/bookkeeper.db` 已重建：**16 个一级（9 支出 + 7 收入）、共 91 类目**。
- 测试：`tests/self` 57 用例全过（含收入类目迁移与任务 1.2 新增用例）。

### 任务 1.2 流水列表
- `app/services/transaction.py` 新增：`list_transactions()`（日期**闭区间**含首尾/类目/类型筛选，**每页固定 20 条**，日期倒序）、`update_transaction()`（**编辑默认不自动重新分类**：仅改备注时 category_id 与 classification_source 保持；明确选 `auto` 才重跑规则更新两字段，未命中保留原分类；手动改类目置 `manual`）、`delete_transaction()`。
- `app/main.py` + `app/templates/list.html`、`app/templates/edit.html`：`GET /txs` 列表页（筛选表单/分页/每行编辑删除带确认）；`GET/POST /txs/{id}/edit`（类型只读，默认"手动不重分类"，可选自动）；`POST /txs/{id}/delete`；记账页加导航。
- **测试**：`tests/self/test_listing.py` **12 用例全过**（闭区间边界、每页 20、类目/类型筛选、编辑不重分类、auto 重分类、auto 未命中保留、删除不可见等）。
- **Web 验证**：录入 6 笔演示数据后列表渲染/收入筛选/闭区间 [2026-01-05,2026-01-11]=4 行/类目筛选/编辑仅改备注保持 source/删除后不可见 均通过（领导另有 2 笔浏览器自录数据，保留未动）。

### 任务 1.3 规则分类引擎（内置规则库扩充 + 准确率基线）
- `classify.py` 内置规则库扩充为 **100 条 merchant→category_path 规则**（按一级类目分组：餐饮/交通出行/购物消费/居住缴费/娱乐休闲/医疗健康/学习工作/人情往来/其他），含别名/平台/品牌词；关键词较长优先、等长歧义→未分类、income 不处理等契约行为不变。
- **中立红线声明（构建时间线）**：规则库与准确率样本均为执行者**按生活常识自建**，samples/ 判卷样本自始至终未注入、未参考；本轮起规则库**冻结为基线**，判卷注入后不得为提分修改（修真实 bug 先写 BLOCKED）。
- 新增 `tests/self/accuracy_data.py`（**50 条支出样本**：46 命中商户 + 4 无规则商户期望未分类；5 条收入备注）与 `tests/self/test_accuracy.py`（空 UserRule + 固定预置 + 固定内置基线）。
- **测试结果**：`[任务1.3 准确率] 50/50 = 100.0%（要求 ≥85%）`；收入样本不触发自动分类（契约返回）；全量 `tests/self` **59 passed**。
- 本次 commit 即**规则库冻结基线**。

### testdata 真实账单参考（2026-09 领导提供，供阶段 2 导入解析对齐）
- `testdata/支付宝交易明细(20260807-20260907).csv`：**GBK 编码**文本；头部为导出人信息块（姓名/账户/导出信息），明细区列含交易时间、交易分类、交易对方、商品说明、收/支、收付款方式等；一自然月约 115 行。
- `testdata/微信支付账单流水文件(20260807-20260907)_20260907092052.xlsx`：**标准 XLSX**（`sheet1.xml` + `sharedStrings.xml`），微信官方导出格式。
- 隐私：个人真实账单仅本地参考（数据不出本机、不随文档/记忆外传明细）；领导后续会补充更多数据。
- 解析实现与所需依赖（如 xlsx 需 openpyxl）留待**阶段 2 启动**时处理；新增依赖按红线先写 BLOCKED 裁决。
- 说明：以上数据不构成内置规则库输入（规则库已冻结基线，见任务 1.3）。

### 任务 1.4 纠错反馈学习（防误学）
- `classify.py` 新增 `detect_merchant(remark)`：从备注识别命中的**最长关键词对应内置商户**，等长歧义/未命中返回 None（"只学习可识别商户"判定）。
- `transaction.py`：编辑交易（`update_transaction`）中，仅当**原分类确实来自规则引擎（builtin_rule/user_rule）且被手动改类目推翻**时，按原备注识别商户并 `upsert_user_rule`（merchant_token 唯一、重复纠正**覆盖更新**=保留最近一次用户决定）。纯手选不学、收入不自动不学、备注无法识别商户不学。
- **测试**：`tests/self/test_learning.py` 5 用例全过（推翻后落库一条且同商户再命中新规则；重复纠正覆盖不新增行；纯手选不学；自标 token 不学；收入不学）。
- **Web 端到端**：自动入库 builtin → 编辑推翻 → UserRule(美团→三餐) 落库 1 条 → 同商户再自动分类 source=user_rule 命中三餐；纯手选编辑不新增；验证痕迹已清理。
- 全量 `tests/self` **64 passed**。

### Review 修复与记录（独立 Review 结论落地，2026-09）
- **【P1-修复】应用启动自动建库与 seed**：`main.py` lifespan 启动时幂等执行 `init_db()` + `seed_categories()`。
  **验证（实际输出）**：删除 `data/bookkeeper.db` 后重启 → 库文件自动生成 → `GET /add` 200 且类目树完整 → POST 记第一笔成功（9.9→990 分，三餐/manual）。验证后已恢复原库（57 笔）。全量 `tests/self` 复跑 64 过。
- **【P1-已满足】** 任务 1.4 已于 commit `6bddf1a` 正式收口（含 test_learning.py 5 用例、PROGRESS 更新、64 passed）；Review 结论基于稍早快照，无需重复动作。
- **【P2-记录，暂不处理】** ① 50/50=100% 为自建中立样本自测结果，不代表真实世界泛化（真实数据待阶段 2 导入后积累真实案例，届时单独规则 Review）；② 内置规则经类目名称路径引用，类目重命名后规则可能失效（启用前评估）；③ UserRule 按 merchant_token 子串匹配，同前缀商户可能互相覆盖，暂接受并记录。
- **【收入分类差异-记录】** 收入类目按领导纪要改为**独立 7 个一级**（工资薪酬/兼职经营/投资理财/资产收入/退款报销/红包礼金/其他收入），与任务书 0.2 示例（单一"收入"一级 + 工资奖金等 5 个二级）不同；属 B1「树可改」+ 领导明确需求。判卷尚未注入、无法确认是否有硬断言；**待判卷注入后核验**，若判卷对收入类目结构有硬断言，按 BLOCKED 上报裁决，不擅自回退。

### 阶段 2（进行中）：账单导入
- 2026-09：**任务 2.2 支付宝导出解析完成**：`app/services/importing.py`——编码自适应（utf-8-sig/gbk）、跳过导出信息块、表头定位、收/支方向映射、金额(含负号/千分位)→整数分、过滤「不计收支/非交易成功」噪音行、异常时间行跳过（宁缺勿错）。自测 `tests/self/test_import_alipay.py` **8 用例全过**；**真实 testdata 支付宝账单冒烟：42 条有效收支（40 支出 / 2 收入）**，与人工统计一致（全量 tests/self 72 过）。
- **任务 2.1 微信解析待办**：xlsx 读取需 openpyxl，已写入 `BLOCKED.md` 待领导裁决；解析入口按"行流+列映射"预留。

## 判卷注入现状
- `tests/`、`samples/` 当前均无文件（判卷尚未注入）；自测全部放 `tests/self/`。

## 注意 / 待办
- 阶段 1（任务 1.1-1.4）**开发侧已完成**（硬指标 1 满足）。**硬指标 2（人工门禁：《使用/验收指引》+ 反馈收集表 + 朋友试用）按领导指示暂缓，标记「待后续补齐」**。
- **阶段 2（账单导入）进行中**：任务 2.1 微信导出解析、2.2 支付宝导出解析、2.3 导入预览、2.4 去重、2.5 导入即分类（验收：判卷注入后两平台真实样本各 100 条解析正确率 ≥95%）。
- 内置规则库已扩充并**冻结为基线**（见任务 1.3）；不得以 samples/ 判卷样本为输入，冻结后不为提分修改。
- 后续：MVE 完成后按 PROGRESS 逐层推进阶段 2（账单导入：testdata 真实账单已备参考，格式要点见上）。
- `BLOCKED.md`：当前无阻塞。
