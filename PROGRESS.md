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

## 判卷注入现状
- `tests/`、`samples/` 当前均无文件（判卷尚未注入）；自测全部放 `tests/self/`。

## 注意 / 待办
- 阶段 1 待做：任务 1.1 记账页、1.2 流水列表、1.3 规则分类引擎（`classify()` 完整实现）、1.4 纠错学习。
- 内置规则库当前为**最小骨架**（供删除保护引用）；阶段 1.3 按要求充实并测准确率（冻结前 git commit 基线）。
- `classify()` 的支出方向现为 `NotImplementedError` 占位（阶段 1.3 实现）；income 返回符合契约的占位结果。
- `BLOCKED.md`：当前无阻塞。
