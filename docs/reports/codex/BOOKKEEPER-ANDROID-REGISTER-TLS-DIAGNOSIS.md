# Bookkeeper Android 真机注册失败诊断报告（只读）

- 日期：2026-10-16
- 执行：Codex（本机 Windows 开发机；未接触测试者设备与 VM）
- 对象：Release APK 0.1.2（versionCode 3，SHA-256 F3B7F6…78FE）注册失败，页面显示 `Unable to parse TLS packet header`
- 边界：只读诊断；未修改业务代码/配置；未改 Nginx/Caddy/防火墙/DNS/代理/VPN；未停启服务；未提交/部署；未执行真实注册或登录；未使用真实账号。

## 结论摘要（一句话）

失败发生在 **TLS 记录处理阶段（握手第一步）收到的字节不是合法 TLS 记录头**；错误文本在 Conscrypt 代码库中**唯一**出自 `ConscryptEngine.java:720`（读取对端首条 TLS 记录时解析失败即抛该 SSLException）。该形态与既有的「短 ClientHello 被中间层注入明文 HTTP 302」实验**高度吻合**，是当前最可能根因；但因缺少测试者设备堆栈、其网络环境未知、Android 端握手分段行为未实测，尚不能作为已证实因果。**请求基本不可能到达 FastAPI**（尚未发出 HTTP 请求），待 VM 日志复核。

## 一、最可能根因与置信度

- 首选分类：**B（TLS 握手阶段失败，且收到非 TLS 数据）**，来源指向 **D（外部/中间网络设备拦截或注入）**。
- 形态：客户端 ClientHello 发出后，收到 ≥5 字节但**非法 TLS 记录头**的响应数据（典型即明文 HTTP 响应），Conscrypt 抛 `SSLException: Unable to parse TLS packet header`。
- 置信度：**中高**（代码层归因基本闭合；字节层原因与此前实验吻合），但“具体是哪台设备、是否同一台注入器、是否测试者路径特有”仍未证实。
- 排除 A（URL/配置错误）：代码、BuildConfig、APK dex 三重核对为空（见 §三）。
- 排除 E（FastAPI 业务失败）：错误在客户端 TLS 层，尚未发出 HTTP 请求（待日志复核）。

## 二、已确认事实 / 合理推测 / 未验证

**已确认事实**
1. Release 实际 API 地址 = `https://bookkeeper.windts.com`（无端口）；请求 `POST /api/v1/auth/register`，`Content-Type: application/json; charset=utf-8`，body 仅 `{email, password}`。
2. App 无任何自定义 `SSLSocketFactory`/`TrustManager`/代理/第三方网络库（依赖仅 AndroidX），走平台 `HttpURLConnection`（HTTPS → Android 平台 TLS 栈）。
3. 错误文本 `Unable to parse TLS packet header` **不存在于本仓库任何源码**；在 google/conscrypt 全库中**唯一**出现于 `common/src/main/java/org/conscrypt/ConscryptEngine.java:720`：
   `int packetLength = SSLUtils.getEncryptedPacketLength(srcs, srcsOffset); if (packetLength < 0) throw new SSLException("Unable to parse TLS packet header");`
   （此路径仅在“已收到 ≥5 字节 TLS 记录头且内容非法”时触发；纯超时/拒连/正常关闭不会产生该文案。）
4. `HttpAccountApi` 对 `IOException` 的映射是原样透传 `error.message`；注册页直接把 `result.message` 显示到页面——即页面文案就是底层 SSLException 的原文。
5. 本机 APK（0.1.2 / versionCode 3，SHA-256 `F3B7F60F…78FE`，2026-10-16 10:24:14 构建）与上次交付一致（本地复核）。
6. 本机无 VM 日志访问：`D:\bookkeeper-backend` 不存在、`service-stdout.log` 本目录树无、VM 192.168.5.121 ping 超时。

**合理推测（未证实）**
- Android（Conscrypt/BoringSSL）的 ClientHello 体积通常明显小于 1.4KB（未实测），若如此会落入既有实验的“单 TCP 段 → 被注入明文 302”区间；
- 因此测试者手机很可能是：ClientHello 被路径中间层以明文 HTTP 302 应答 → Conscrypt 记录头解析失败 → 显示该文案。
- 亦不能排除同形态的其他中间层（如强制门户/运营商拦截页）在其网络作答。

**未验证事项**
- 测试者安装的 APK 是否确为上述 SHA-256 文件；失败发生的具体时间、网络类型（Wi-Fi/蜂窝/运营商）、机型与 Android 版本；设备侧完整异常堆栈；后端日志窗口；Android 握手分段实测；中间设备归属（此前亦未定）。

## 三、Android 请求链路与错误处理分析

1. `AccountRegisterActivity.submitRegister()`：客户端先校验邮箱格式/密码长度/两次一致 → `AccountDependencies.api().register(...)` → 失败时 `status.text = result.message`（原样显示）。
2. `AccountDependencies.DEFAULT_BASE_URL = BuildConfig.BACKEND_BASE_URL`；release 默认 `https://bookkeeper.windts.com`（构建脚本对 release 默认值有 https 强制校验；APK dex 内无 `:8443`、无 `10.0.2.2`）。
3. `HttpAccountApi.register()` → `post("/api/v1/auth/register", …)`：`HttpURLConnection`、`POST`、JSON、连接超时 5s、读超时 15s；捕获 `SocketTimeoutException` → “请求超时，请稍后再试”；捕获 `IOException` → `unavailable` + **原始 message**。
4. 注册页显示的 `Unable to parse TLS packet header` 因此只可能是底层（Android 平台 TLS 栈 = Conscrypt）抛出的 `SSLException/IOException` 原文；且文案唯一出处为 ConscryptEngine 的记录头解析路径——说明设备上确实运行到了“等待/读取服务器首条 TLS 记录”的握手步骤并失败。
5. 网络安全配置：`base-config cleartextTrafficPermitted="false"`，仅 127.0.0.1/localhost/10.0.2.2 允许明文（开发别名）；与本次无关（正式地址为 HTTPS）。

## 四、后端日志对应情况

- **本机无合法访问途径**（见 §二.6）→ 未能核对 `D:\bookkeeper-backend\logs\service-stdout.log`。
- 逻辑推断：若失败确在“读取服务器首条 TLS 记录”阶段，则 HTTP 请求尚未发出 → FastAPI/uvicorn 预期**无** `POST /api/v1/auth/register` 记录；但“无记录”只能作为支持性证据（TLS 层失败本就不会到应用层），不能单独证明是中间设备。
- 建议由 DSH 只读检索测试者失败时间窗 ±30 分钟：`service-stdout.log` 及同目录可用的 nginx/Caddy 访问日志（不做任何变更）；若出现 register 记录（4xx/5xx）→ 结论需改写为“请求曾到达”。

## 五、与此前明文 302 实验的一致性

- 既有实验（见 `BOOKKEEPER-8443-PATH-CONSISTENCY-REPORT.md`）：对“单 TCP 段 ClientHello（≤约 1.4KB）”注入 `HTTP/1.1 302 → http://211.154.155.17:809/…` 明文并 RST；跨段（≥约 1.42KB）放行；**443 与 8443 行为一致**；curl/Python 在各路径均复现；浏览器（约 1.8KB hello）通过。
- 本次使用 443，形态恰为“TLS 记录头非法” —— 与“注入明文 HTTP”完全同型；明文 `48 54 54 50 2f`（“HTTP/”）按 TLS 记录头解析即为非法 → 触发同一语义错误。
- 但“是否就是同一台设备”无交叉证据（无测试者侧抓包/网络信息）；Android 端握手实际字节未抓包验证。

## 六、排除项与证据缺口

已可排除/高度不可能：URL 或端口配置错误（A）；自定义网络层/证书处理缺陷（无自定义代码）；超时、DNS 失败、连接拒绝（这些场景的错误文案不同）；App 自带文案（全树无此字符串）。

证据缺口：测试者设备堆栈与网络信息；VM 日志；Android 握手分段实测；中间设备归属；测试者 APK 身份核验。

## 七、最小下一步验证（设计，未执行）

- **V0（零成本信息收集）**：请测试者提供——失败时间（±10 分钟）+ 网络类型（Wi-Fi/运营商）+ 手机型号/Android 版本 + 是否就是收到的那份 APK（应用内版本显示 0.1.2 亦可作弱佐证）。用途：为 V2/V3 对齐时间与路径。
- **V1（零账号风险，桌面只读对照）**：测试者在**其网络**里用电脑 `curl -v https://bookkeeper.windts.com/`（GET，无账号）并与浏览器对照。
  预期与解读：curl 出现 TLS 明文/记录错误而浏览器正常 → 其网络路径也存在同型注入层（且非我们本机特有）；两者都正常 → 其手机失败可能与其移动网络或其他中间层有关，转 V2/V3。
- **V2（一次性、需 Owner 同意）**：清空无关应用后做**单次**带 adb logcat 的复现，抓取完整堆栈（预期 `javax.net.ssl.SSLException: Unable to parse TLS packet header`，来源 Conscrypt）。不反复重试（避免限流）；使用占位信息；若意外注册成功，本身就是重要信息（将被记录）。注意：若 TLS 恢复正常，该次提交可能创建测试账号——是否接受由 Owner 决定。
- **V3（需 Owner 派发 DSH）**：按失败时间窗检索 VM 后端（及可用接入层）日志，确认有无 register 请求。预期“无记录”→ 支持 TLS 早期失败；若有记录 → 重开 E 类分析。

## 八、是否需要修改代码 / 服务器配置 / 网络环境

**当前证据不支持任何修改**：客户端配置与代码链路无缺陷证据；服务器对可完成握手的客户端一向正常（浏览器/境外/VM 均通过）；问题指向**访问路径上的中间设备**（归属未定，不能以“备案拦截”作为结论前提）。修复方向应待 V0–V3 完成后另行评估（网络/接入侧或产品层面），本次不执行。

## 附：最终四问

1. **是否有证据证明失败发生在 TLS 握手阶段？** —— 有强代码级间接证据（错误文本唯一出自 Conscrypt 的 TLS 记录读取路径；不在业务/HTTP 层）：**高置信但未“完全证明”**，物证需设备堆栈（V2）。
2. **请求有没有到达 FastAPI？** —— 未验证；按现有证据推断“未到达（HTTP 请求尚未发出）”，待 V3 日志复核。
3. **此前发现的中间设备注入，是否足以解释本次失败？** —— **机制上完全自洽，是当前最强解释**（与错误形态同型、443 已证存在该行为）；但“足以”需两个未验证前提（测试者路径确有此设备；Android 握手确触发该条件），故暂列为“高度疑似根因”而非已证实。
4. **目前最值得做的下一步？** —— 先做 **V0+V1**（零账号风险、当天可完成）并请 Owner 派发 **V3**（DSH 日志）；若仍不足，再征得同意做 **V2**（单次 logcat 复现）。

## 附：证据与产物位置

- 本文：`docs/reports/codex/BOOKKEEPER-ANDROID-REGISTER-TLS-DIAGNOSIS.md`
- 既有实验：`docs/reports/codex/BOOKKEEPER-8443-PATH-CONSISTENCY-REPORT.md`、`docs/reports/codex/BOOKKEEPER-8443-LINK-VERIFY-REPORT.md`；原始抓包 `%TEMP%\bk8443\relay_capture.log.conn8/12.*`（存续于本机临时目录）
- Conscrypt 源码核对：`%TEMP%\bk8443\conscrypt-src`（google/conscrypt 浅克隆，仅用于定位 `ConscryptEngine.java:720`）
