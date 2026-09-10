# 待裁决清单（BLOCKED）

> 本文件只记录"当前任务需要做、但存在无法自行裁决的阻塞"；"以后想做的"不算，应写入 PROGRESS 待办或任务书后续阶段。

## 当前阻塞（Stage 6.8 门禁 A/B）

1. **正式测试服务器地址（HTTPS）未提供** —— 阻塞「真机/替代设备上的三条 AI 链路可用性验证」
   （AI 记账理解 / 预算建议 / 查账意图）。需要领导提供：正式测试环境的 **HTTPS base URL** 与
   **Gateway Token**。机制已就绪：构建内测包时用
   `-PgatewayBaseUrl=https://<host> -PgatewayToken=<token>` 注入（源码不硬编码正式地址）。
   说明：若该地址为明文 HTTP，需要额外批准在 `network_security_config` 里为该域名开放明文
   （当前只允许 127.0.0.1 / localhost / 10.0.2.2）——**不自行决定**。
2. **真实 Android 设备与真实用户未就位** —— 阻塞门禁 A（3～5 名真实用户）与门禁 B（≥3 名用户、
   每人 ≥7 天、≥20 笔有效交易）。D8 说明候选人由领导提供；本机无真机（仅雷电模拟器作为**前置替代环境**，
   已用于安装/启动预检，**不作为门禁证据**，也不改变任何门禁标准与分母口径）。
3. **模拟器不可替代的两项真机证据**：系统文件选择器（导出/恢复的真实路径）与系统指纹弹窗
   （生物识别锁真实行为）。需在真机上人工走查后归档。

以上均为**上报项**：不自行降低门禁标准、不修改分母口径、不用内部测试或模拟器替代真实用户验证。

（注：Stage 6 最小 Android 工具链已于 2026-09-09 经领导批准安装（选项 1）——JDK 17.0.16 / Gradle 8.7 /
Android SDK Command-line Tools 12.0 / Platform android-34 / Build-Tools 34.0.0 / Platform-Tools 37.0.1，
AGP 8.5.2 / Kotlin 1.9.24，运行时最小 AndroidX（core-ktx 1.13.1 / appcompat 1.7.0 / activity-ktx 1.9.0）；
全部逐项登记于 `STAGE6-DEPENDENCIES.md`（D10 白名单），工具链装在项目内 `.toolchain/`（gitignored）。
本条归档，不再阻塞。）

（注：非阻塞记录——本机未安装 Android 模拟器/真机（不属 6.0 必需，且模拟器需系统级虚拟化驱动，未获批）。
6.0 的“骨架可启动”以 Robolectric 在 JVM 内真实启动 MainActivity + 真实 SQLite 自检验证（5/5 通过）；
6.3 起的真机可用性与 6.8 门禁 A/B 需要真机证据，届时若无可用设备，按本文件流程上报阻塞，不自行降级。
Q1（AI 网关鉴权/防滥用）仍未裁决，仅阻塞 6.2 网关接入，不阻塞 6.0/6.1/6.3。）

（注：Stage 5 预算存储方案已于 2026-09 经领导裁决：**批准方案 A —— 新增 `Budget` SQLAlchemy 模型**。
该变更属公共契约扩展（`models.py` 契约文件封版），按任务书"变更契约先写 BLOCKED.md 经领导同意"纪律
上报并获批；实现时按此裁决执行，不新增其他模型/流程/依赖。本条归档，不再阻塞。）

（注：Stage 5 P1「类目删除联动」已于 2026-09 经领导裁决：`Budget.category_id` 采用 **FK + `ON DELETE SET NULL`**——
**不扩展** Stage 0/1 删除保护（删除被预算引用的一级类目照常允许）；删除后 **Budget 记录保留、`category_id` 变 NULL**；
读取预算时标记"类目已删除"并**跳过该分类预算计算**；`total` 预算恒 `category_id=NULL`；`category` 正常状态必须引用
现有 expense 一级类目。本条归档，不再阻塞。）

（注：openpyxl 依赖申请已于 2026-09 经领导裁决允许，已加入 requirements.txt；本条归档不再阻塞。）
