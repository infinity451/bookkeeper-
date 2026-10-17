# Bookkeeper TLS 最小化真机测试方案（v2）

| 字段 | 值 |
|---|---|
| 文档路径 | `docs/plans/BOOKKEEPER-TLS-MINIMAL-DEVICE-TEST-PLAN.md` |
| 文档版本 | **v2**（2026-10-17 按 Owner 评审意见修订；v1 为阶段二初始方案，未落盘版本） |
| 来源环境 | Codex 开发机 `D:\Learn\bookkeeper`（Windows） |
| 来源分支 | `codex/work`（本文件提交见 git log） |
| 对照基线 | `master` = `165604906a17317e4311c5c8b25623e7f718a83c`；共享状态表 v1.4（`shared/agent-sync@366b09e`） |
| 测试对象 | F3B7（443 真机诊断包，`F3B7F60F…78FE`）；C3A291（8443 测试包，`C3A291DE…9A50A1`）；AE43（站点分发版，仅对照，不参与测试） |
| 状态 | **待 Owner 审核后执行** |

## 修订记录

| 版本 | 变更 |
|---|---|
| v2（2026-10-17） | 按评审意见：①「完整异常堆栈」由**阻塞项**改为**当前 Release 包的证据能力限制**（不阻止消息级与系统级证据采集）；②移除「确保无 VPN/代理」要求，改为**如实记录实际网络状态**、优先复现原始故障环境、**不擅自修改网络设置**；③新增**测试凭据保护**要求（专用测试邮箱 + 一次性密码 + 交付前脱敏检查）；④明确 F3B7/443 → Owner 决定 → C3A291/8443 的顺序，**无论失败或成功均不得自动重试** |

## 1. 目标与边界

目标：为一次最小化真机复现准备可执行、可审查的清单，用于确认症状是否复现、以及服务端是否收到请求。

本方案**不执行测试**；执行阶段同样不包含：修改代码、构建 APK、探测/重启服务器、部署、TLS 根因推断。

## 2. 测试对象与证据清单

| APK | 身份（已证实） | 实际请求地址（由包内证据推导） | 构建/归档状态 | 真机状态 |
|---|---|---|---|---|
| **F3B7**（443） | SHA-256 `F3B7F60F4B68F9BB55055F8D1DBEF806A49EE8F9B3E1FB29DB65C1082CF478FE`；3,038,088 B；0.1.2 / versionCode 3；签名 `Bookkeeper Internal Test` | `https://bookkeeper.windts.com/api/v1/auth/register`（dex 无 `:8443`、无 `10.0.2.2`，含账号模块） | 构建时间 2026-10-16 10:24:14；默认 release 参数；源树 ≈ `c8de7b8` 的 android 树（与当前 HEAD 相同）；归档 `dist/bookkeeper-0.1.2-443-device-test.apk`（仅 `shared/agent-sync`，blob `9b362e2a`）；**构建日志未归档** | 曾交付测试者并尝试注册失败（`Unable to parse TLS packet header`）；**手机端 APK 哈希未核验** |
| **C3A291**（8443） | SHA-256 `C3A291DE54AF059255FE895CB9290B7A68EC79061D92E0D1078127F0BD9A50A1`；3,038,240 B；0.1.2 / versionCode 3；同签名 | `https://bookkeeper.windts.com:8443/api/v1/auth/register`（dex 含 `:8443`，含账号模块） | 构建时间 2026-10-17 10:02:15；`backendBaseUrl=…:8443` 覆盖构建；已随 master 跟踪（blob `2c6a0b58`）；**构建日志未归档** | **无任何真机安装/运行证据** |
| AE43（对照） | SHA-256 `AE43B417E76787A5298B3D0CDA7BECE7DF3F4C554114F18DEB6702DBCC8B4C8D`；3,010,332 B | 无 backend URL；**无账号模块** | 站点分发版 | **不适用于注册/登录测试** |

> 同名 0.1.2 / 同 versionCode / 同签名 / 同包名（`com.bookkeeper.app`）⇒ F3B7 与 C3A291 **不能共存**，只能顺序覆盖安装；每次安装后必须核验设备上的 APK 哈希。不得由“已归档”推断“手机已安装该文件”。

## 3. 当前 Release 包的证据能力（含限制，非阻塞）

- 实现：`HttpAccountApi`（平台 `HttpURLConnection`，POST JSON，连接/读超时 5s/15s）；注册页把 `RegisterResult.Failure.message` 原样显示。
- **证据能力限制（不阻止测试执行）**：App 捕获 `IOException` 后不写日志；Conscrypt 的 Android 平台实现不记录 TLS 握手失败。因此**当前 Release 包无法提供完整 Java 异常堆栈**。此项为**已知限制**，不是阻塞项。
- 本方案按「消息级 + 系统级证据」执行：
  - ✅ 页面错误原文（`uiautomator dump` + 截图）、设备时间/型号/Android 版本、已安装 APK 哈希、网络状态、logcat 系统上下文（可能不含应用堆栈）。
  - ❌ 完整 Java 堆栈（需修改代码或另建诊断包；本阶段禁止，不在本方案范围）。
- 实际请求地址：以「设备上 APK 哈希 → 已核验 dex 内 `BACKEND_BASE_URL` + 固定代码路径」确认；无 root 不抓包（TLS 载荷本身不可读）。

## 4. 执行前置条件

1. 测试者同意参与，并提供可连接 adb 的电脑（首选）；无 adb 时采用降级方式（仅截图 + 手动设备信息，证据强度下降，需在报告中注明）。
2. **Owner 事先批准**：每个 APK 仅 1 次占位注册尝试；若 TLS 正常，该次提交可能真实创建账号（是否接受由 Owner 决定）。
3. **专用测试邮箱 + 一次性密码**（见 §6），不使用个人常用邮箱/密码。
4. DSH 准备好服务端日志基线流程（见 §7），测试窗口内不得发起任何探测/重启。
5. **环境要求：优先在原始故障环境复现**（同一设备、尽量同一网络/位置）。**不要求也不允许**为测试而关闭/开启 VPN、代理或修改网络设置；实际网络状态只做记录。

## 5. 最少化测试步骤

### Test A（F3B7 / 443，必须先做）

1. **DSH 基线**：记录 `service-stdout.log` 大小/行数/SHA-256/最后写入、`service-stderr.log` 大小/mtime、服务 PID 与启动时间、服务器时间；确认服务未重启；不发起任何探测。
2. **设备登记**：`adb shell getprop ro.product.model`、`ro.build.version.release`、`ro.build.version.sdk`；`adb shell date`（与 DSH 服务器时间对表，记录偏移）。
3. **APK 身份核验**：`adb shell pm path com.bookkeeper.app` → `adb shell sha256sum <path>`（权限受限时用 `adb exec-out cat <path> > local.apk` 后本机计算）；必须等于 `F3B7…78FE`，否则**停止测试**。
4. **网络状态记录（只记录，不修改）**：`adb shell dumpsys connectivity`（Wi‑Fi/蜂窝/VPN）、`adb shell settings get global http_proxy`、`adb shell settings get global airplane_mode_on`；如实记录，包括是否正在使用 VPN/代理。
5. **采集开启**：`adb logcat -c`；后台 `adb logcat -v time -b all > logcat_A.txt`；`adb exec-out screencap -p > A_before.png`。
6. **单次动作**：注册页填入专用测试邮箱 + 一次性密码（≥8 位），**点击“注册”一次**；记录点击时刻（设备时间）。
7. **结果固化**：`adb shell uiautomator dump /sdcard/ui.xml` 并 pull；`A_after.png`；停止 logcat；再次记录网络状态。
8. **DSH 复核**：测试后再次记录日志大小/行数/哈希，仅提取**新增行**，检索 `/api/v1/auth/register`；同样检查 stderr 新增内容。
9. **交付**：测试者回传（截图/UI dump/logcat/设备信息/时间）前先做 §6 脱敏检查；DSH 交日志增量；Codex 按 §9 判读表归类（不做根因归因）。
10. **无论结果如何，均不得自动重试**；失败/成功都直接进入结果汇报与 Owner 评估。

### Test B（C3A291 / 8443，条件性）

- **仅当 Test A 完成并记录后，由 Owner 决定是否执行**。
- 同一设备、尽量同一网络；安装 C3A291 覆盖 F3B7（同签名同版本），先核验设备上 APK 哈希 = `C3A291…9A50A1`；重复 Test A 的步骤 4–10（日志文件换 `logcat_B.txt`）。
- 若 Test A 已注册成功：Test B 仅作为可选对照，是否执行由 Owner 决定。
- 同样**仅 1 次动作，失败/成功均不重试**。

## 6. 测试凭据与隐私保护

1. 使用**专用测试邮箱**（由 Owner 提供/指定，非个人常用邮箱）与**一次性密码**（唯一、不用于其他服务）。
2. 密码只输入到 App 的密码输入框；**不得**出现在聊天、报告、日志、截图中。
3. 交付任何截图/UI dump/logcat 前必须检查并脱敏：邮箱只保留可识别前缀（如 `test***@example.com`）；裁剪通知栏/通知内容；确认无密码、令牌或其他个人信息。
4. 测试完成后按 Owner 要求处置测试邮箱/账号（如需删除，由 Owner 决定，不在本方案自动执行）。

## 7. DSH 服务端取证步骤

1. **基线**：记录 PID/启动时间、stdout/stderr 字节大小、行数、SHA-256、服务器时间；确认服务未重启。
2. **隔离窗口**：T0（基线）→ 仅一次设备动作 → T1（复测）；期间 DSH 不得做任何 443/8443 探测、重启或配置变更。
3. **差异比对**：用行/字节偏移提取新增行（日志无时间戳，不能依赖时间戳）；检索 `auth/register`、`chainprobe`。
4. **判读红线**：
   - 既有 `WARNING: Invalid HTTP request received`（11:34:40 前写入，可能来自 DSH 自身 https→8001 对照测试）**不得**作为 Android 证据；只有 T0–T1 新增的 stderr 行才允许登记（仍不能单独归因 Android）。
   - `405/422` 只表示请求到达接口并被拒绝，**不代表登录成功**。

## 8. 分工

| 角色 | 职责 |
|---|---|
| 测试者 | 设备/adb 操作、单次点击、按 §6 脱敏并回传证据；提供设备信息 |
| DSH | 日志基线/增量与服态核对；只读；不探测/不重启/不改配置 |
| Codex | 方案维护与结果归类；不改代码/不构建/不部署 |
| Owner | 批准测试次数与测试账号风险；决定 Test B；协调测试者 |

## 9. 测试结果判读表

| 场景 | 证据组合 | 能支持 | 不能支持 |
|---|---|---|---|
| A-1 同文案 `Unable to parse TLS packet header`，服务端无新增 register 行 | 截图+UI dump+时间+APK 哈希+设备信息；日志增量空 | 该设备/环境复现同一 TLS 记录层症状；HTTP 未达 FastAPI（支持性） | 注入设备身份/根因；Android 握手分段 |
| A-2 同文案，但服务端出现新增 register 行 | 同上 + 日志新行 | 存在与“未发出 HTTP”矛盾的证据，需重查 | 不能直接判定哪一方错误 |
| A-3 其他错误（超时/连接失败/HTTP 状态提示） | 截图/UI 文案 + 时间 | 失败层面与历史不同（网络/HTTP 层） | 不能说明历史 TLS 问题消失或根因变化 |
| A-4 注册成功 | 截图 + 服务端新增 register 行 | TLS 在该设备/环境恢复 | 不能说明此前失败原因；不能代表其他环境 |
| B-1 C3A291 同文案 | 同 A-1 证据（8443） | 8443 路径同型症状 | 不能证明与 443 为同一注入设备 |
| B-2 C3A291 成功而 A 失败 | 两组证据 | 端口/路径差异信号 | 不能作为根因结论 |
| B-3 A 无服务端记录、B 有 | 日志增量对比 | 与“A 在 TLS 层失败、B 到达后端”一致 | 仍需更多证据避免单证据定论 |
| 任一：无 logcat/无设备哈希 | 仅截图 | 记录症状与时间 | 不能核验安装包身份，无法绑定到 F3B7/C3A291 |

> 所有场景均**不自动重试**；结果交由 Owner 评估，是否进入后续阶段另行决策。

## 10. 边界

本方案不包含：修改代码、构建 APK、探测或重启服务器、修改网络/VPN/代理设置、部署、TLS 根因推断、阶段三工作。
