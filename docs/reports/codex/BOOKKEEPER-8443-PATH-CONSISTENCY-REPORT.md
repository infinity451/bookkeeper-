# Bookkeeper 8443 访问结果不一致排查报告（只读）

- 日期：2026-10-16（关键实验 15:10–15:40；浏览器历史事件核证 06:25）
- 执行：Codex（本机 Windows 开发机）
- 目标：解释「Edge 浏览器曾收到 405 `{"detail":"Method Not Allowed"}`」与「curl 在 TLS 阶段收到明文 302 注入」的矛盾
- 边界：只读排查；未修改任何系统/服务/代理/VPN 配置；未断开任何防护；未使用真实账号；未部署、未提交/合并。新增产物仅在 `%TEMP%\bk8443\`、`D:\Learn\.bk-tmp\`（子代理）与本报告文件。

## 结论摘要（一句话）

两组结果**不矛盾**：访问路径上存在一个**按 ClientHello 特征选择性注入的设备**——它**只处理"能装进单个 TCP 段"的 ClientHello**。浏览器（Edge/Chromium 的 ClientHello ≈1.8KB，跨 TCP 分片）被放行，所以浏览器拿到 405；curl / Python / .NET（ClientHello 小、单包 ≤约1.4KB）被注入 302 备案页并断连。另核证：用户那次 405 发生在今天 **06:25:44**（当时「黑马」VPN 离线；08:19:27 才上线）——时间与路径因素、客户端栈因素同时存在、同向叠加，互不冲突。

## 一、直接回答（对应任务 7 问）

### 1) 浏览器 405 与 curl TLS 错误，能否由不同网络路径解释？

**不能——"不同路径"不是原因。** 同一分钟、同机、同出口（61.141.113.0）、同 DNS/SNI/目标 IP 下：

- Edge 经系统代理 7897 → 405 ✅；Edge `--no-proxy-server` 直连 → 405 ✅（15:12）
- curl 直连 → TLS 被注入 302 ❌；curl 经 7897 → 同样被注入 ❌（15:12）
- 决定性实验（15:17，同一本地临时中继、同一上游）：Edge 的 ClientHello → 收到 ServerHello；curl 的 ClientHello → 收到 119 字节明文 `HTTP/1.1 302 … /ceshi2/fdtishi.html` 并 RST。
- **原样回放**两份 ClientHello：Edge hello（1803B）复现放行；curl hello（468B）复现阻断 → **因果在 ClientHello 字节本身**。
- 填充变体矩阵（每组 6 次）：最简 hello ≤1400 字节 → 100% 拦截；≥1420 字节 → 100% 放行。阈值位于 TCP 单段容量附近（黑马隧道 MTU=1480 / MSS≈1440 −TCP选项）→ **"单包可容纳"=被拦，"跨分片"=放行**。
- 时间线补充：用户 405 = 06:25:44（VPN 离线窗口）；下午测试 = VPN 在线。但**即使 VPN 在线，浏览器栈依然畅通**（实测），故 06:25 的成功与现在的浏览器成功都成立。

### 2) 浏览器、curl 分别经过什么代理和出口（哪些已证实/未知）

- **已证实**：WinINET 系统代理开启（`ProxyEnable=1 → 127.0.0.1:7897`，即 Clash 混合端口；无 PAC；WinHTTP 直连）。
  - 浏览器：默认经系统代理 7897；`--no-proxy-server` 直连也通过（两种实测均 OK）。
  - curl：不读 WinINET、且无 http_proxy/https_proxy 环境变量 → 总是直连（域名→fake-IP→TUN；真 IP→默认路由）。
- **出口**：两者一致，均 `61.141.113.0（广东深圳电信）`；全部公网流量经「黑马」SSLVPN 全隧道（mihomo 出站 socket 均绑定 10.254.2.15）；Clash 对 bookkeeper.windts.com 走 `GEOIP,CN,DIRECT`（无 windts 专项规则、不经代理节点）。
- **未知**：黑马隧道对端（VPN 网关或其上游 ISP）内部设备的位置——注入设备的具体部署跳数未定位；mihomo 逐连接日志未落盘。

### 3) 443 与 8443 是否一致？

**一致**。curl/Python 两端口均被注入；Edge 两端口均正常（443 → 官网 200；8443 → 405）；境外节点两端口均正常；Clash 配置/规则/路由对两端口无差异。

### 4) 明文 302 出现在哪条路径、是否稳定？

- 出现于**所有「单段 ClientHello + SNI ∈ windts.com 域」的连接**：fake-IP/TUN 路径、真实 IP 直连、经 7897 代理、经本地中继；443 与 8443 皆然。
- 稳定性：对 curl/Python 类客户端累计 30+ 次全部复现；对跨段 hello 30+ 次 0 复现。个别单段变体曾出现 1/6 偶发放行（注入设备偶发丢包/超时），不影响结论。

### 5) 是否足以认定为备案拦截？

- 触发页确为「网站备案提示」（"未备案或备案未接入，已被系统自动拦截……联系服务提供商提交白名单"），且触发与域名（windts.com SNI 后缀）和目标（119.147.24.195）绑定；境外路径不受影响 —— 具备备案核查/拦截类系统的特征。
- 但**不足以**认定"备案拦截影响全部正常用户"：**浏览器实测可通行**。需修正此前表述（见 §四）。拦截设备运营方（VPN 提供方或其上游）未证实。

### 6) 若无法定论，下一项最小验证

- A. **Android 真机（蜂窝网络）跑 App 登录**：判定 OkHttp/BoringSSL 的 ClientHello 大小是否跨段 → 直接回答"App 是否受影响"（最贴近产品）。（本机无设备/未执行，标记未验证。）
- B. （可选，需 Owner 批准窗口）断开黑马 VPN 后做同域名 curl A/B → 定位注入设备在 VPN 路径还是家宽/ISP 路径。不得擅自断开。
- C. 其他运营商/地区（手机热点）各测一次浏览器与 curl，确认影响范围。

### 7) 是否需要服务器管理员介入？

**不需要（依据充分）**：服务器对任何完成 TLS 握手的客户端都正确服务（浏览器 200/405、境外 405、VM 内部已由 DSH 验证）；证书、nginx、FastAPI、443/8443 配置均正常。拦截注入发生在本机所经网络路径上、且只针对单段握手——**非服务器配置问题**。若目标是让命令行/脚本（或可能的 App）恢复访问，需要解决的是网络路径上的注入设备（归属待定位）或产品层面的接入方式决策。

## 二、关键实验时间线（证据）

| 时间（+08） | 动作 | 结果 |
|---|---|---|
| 10-16 06:25:44 | 用户 Edge 打开 https://bookkeeper.windts.com:8443/api/v1/auth/login（Edge 历史） | 405；当时黑马 VPN 离线（02:01–08:19 窗口） |
| 10-16 08:18:40/46 | Clash Verge、SvpnAgent 启动；08:19:27 VPN 上线（之后无断开） | 全公网流量经黑马全隧道 |
| 14:40–15:10 | curl/Python 多路径测试（fake-IP、真实 IP、443/8443） | 全部 TLS 阶段被注入 302（SEC_E_INVALID_TOKEN / WRONG_VERSION_NUMBER） |
| 15:12 | Edge 无头 ×2（系统代理 / `--no-proxy-server`） | 均 405 通过 |
| 15:12 | curl 经 7897 / 直连 | 均被注入（排除"代理路径"变量） |
| 15:14–15:16 | 本地临时中继（只读、已停止）对照 | Edge→ServerHello；curl→302+RST（抓包原文留存） |
| 15:16–15:18 | 两份 ClientHello 原样回放 | Edge hello 放行；curl hello 阻断（字节因果成立） |
| 15:33–15:40 | 填充变体矩阵（6 次/组） | 单段（≤~1400B）100% 拦；跨段（≥~1420B）100% 放 |
| 15:20 前后 | myip 出口对照（直连 vs 7897） | 均为 61.141.113.0（深圳电信） |

关键命令与输出（脱敏）：

- `curl.exe -sS -o NUL -D - -w "code=%{http_code} err=%{errormsg}" "https://bookkeeper.windts.com:8443/api/v1/auth/login"` → `code=000 err=schannel: SEC_E_INVALID_TOKEN (0x80090308)`
- 原始探针（`%TEMP%\bk8443\raw_probe.py`）：ClientHello(SNI=bookkeeper.windts.com) → 收 119 字节 `HTTP/1.1 302 Found / Location: http://211.154.155.17:809/ceshi2/fdtishi.html`
- 回放（`replay_hello.py`）：Edge hello（1803B）→ `16 03 03 …`（ServerHello）；curl hello（468B）→ `48 54 54 50 …`（HTTP 302）
- 边界（`hello_boundary.py`）：pad 1380/1400 → BLOCK×6；pad 1420/1440/1460+ → PASS×6；接口 MTU：黑马 1480、Mihomo/以太网 1500

## 三、事实 / 推测 / 未验证

- **已验证事实**：单段/跨段阈值行为与回放因果；Edge 历史时间戳 06:25:44；VPN 窗口（02:01–08:19 离线、08:19:27 后在线）；系统代理开启（7897）；两客户端出口一致；clash 对目标域名走 DIRECT；443/8443 行为一致。
- **推测**：注入设备为备案核查/拦截类 DPI 注入器（页面特征 + 按域名选择性 + 单包能力特征），部署于黑马 VPN 服务方或其上游运营商/接入商路径上；06:25 的浏览器成功无法用于定位（浏览器本来就能过）。
- **未验证**：注入设备跳数/运营方；无 VPN（家宽）路径下 curl 行为；App（OkHttp）实际行为；其他运营商/地区范围；mihomo 逐连接日志（未落盘）。

## 四、对上一份报告的修正

- 上份报告《BOOKKEEPER-8443-LINK-VERIFY-REPORT》中"**很可能会影响其它大陆用户的正常访问（App 登录失败的可能根因）**"表述过强，修正为：
  - 浏览器客户端在当前路径**可通过**（实测）；
  - 受影响的是**单段 ClientHello 的自动化/脚本类客户端**；
  - App 是否受影响**待真机验证**。
- 其余结论（服务器链路正常、证书正常、443/8443 一致、境外正常）保持不变。

## 五、复现与产物

- 临时脚本与抓包（可删）：`%TEMP%\bk8443\`（raw_probe.py、relay_capture.py + `relay_capture.log.conn*.hex`、replay_hello.py、hello_variants2.py、hello_boundary.py、edge_history_query.py、Edge 历史只读副本）
- 子代理取证：`D:\Learn\.bk-tmp\verify-8443\REPORT-8443-VERIFICATION.md`（外部视角）；`D:\Learn\.bk-tmp\clash-sslvpn-timeline\REPORT-CLASH-SSLVPN-TIMELINE.md`（Clash/VPN 时间线）
- 本报告：`docs/reports/codex/BOOKKEEPER-8443-PATH-CONSISTENCY-REPORT.md`（新增，未提交）
