# 待裁决清单（BLOCKED）

> 本文件只记录"当前任务需要做、但存在无法自行裁决的阻塞"；"以后想做的"不算，应写入 PROGRESS 待办或任务书后续阶段。

当前无阻塞。

（注：Stage 5 预算存储方案已于 2026-09 经领导裁决：**批准方案 A —— 新增 `Budget` SQLAlchemy 模型**。
该变更属公共契约扩展（`models.py` 契约文件封版），按任务书"变更契约先写 BLOCKED.md 经领导同意"纪律
上报并获批；实现时按此裁决执行，不新增其他模型/流程/依赖。本条归档，不再阻塞。）

（注：Stage 5 P1「类目删除联动」已于 2026-09 经领导裁决：`Budget.category_id` 采用 **FK + `ON DELETE SET NULL`**——
**不扩展** Stage 0/1 删除保护（删除被预算引用的一级类目照常允许）；删除后 **Budget 记录保留、`category_id` 变 NULL**；
读取预算时标记"类目已删除"并**跳过该分类预算计算**；`total` 预算恒 `category_id=NULL`；`category` 正常状态必须引用
现有 expense 一级类目。本条归档，不再阻塞。）

（注：openpyxl 依赖申请已于 2026-09 经领导裁决允许，已加入 requirements.txt；本条归档不再阻塞。）
