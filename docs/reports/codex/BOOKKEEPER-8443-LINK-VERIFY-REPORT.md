# Bookkeeper 8443 链路验证报告（只读）

| 项目 | 内容 |
|---|---|
| 日期 | 2026-10-16（UTC+8） |
| 执行 | Codex（本机 Windows 开发机 D:\Learn） |
| 目标 | https://bookkeeper.windts.com:8443/api/v1/auth/login |
| 边界 | 全程只读：未修改任何服务器/本机配置、未停启服务、未部署、未提交、未合并；未使用真实账号；未执行真实登录/注册 |
| 关联 | 外部多节点补充取证（子代理）：D:\Learn\.bk-tmp\verify-8443\REPORT-8443-VERIFICATION.md |

## 一句话结论

8443 的「nginx → Bookkeeper FastAPI」链路**完全正常**（FastAPI 返回标准 422/401/405）；故障点在**访问路径上的「网站备案」拦截层**——它针对 `*.windts.com` 的 SNI/Host，在 TLS 握手阶段直接注入 HTTP 302（跳转备案提示页），导致从本机（大陆路径）以正常域名访问 443/8443 均失败。**境外路径访问同一地址完全正常**（6 国节点 + 境外抓取服务均通过）。

## 一、A–D 直接回答

### A. 8443 是否可从本地开发机访问？

**分层结论：TCP 可建立；HTTPS 不可正常使用；且非 8443 独有问题（443 同样被拦）。**

- TCP：`Test-NetConnection bookkeeper.windts.com -Port 8443` → `TcpTestSucceeded: True`（注意：本机流量先经本机代理/TUN，TCP 成功只到本机代理层）。
- HTTPS：执行任务指定命令
  `curl.exe -i --connect-timeout 5 -X POST -H "Content-Type: application/json" --data "{}" "https://bookkeeper.windts.com:8443/api/v1/auth/login"`
  → `curl: (35) schannel: SEC_E_INVALID_TOKEN (0x80090308)`，**未到达 HTTP 层，无任何状态码**。
- 同域名 443：`curl https://bookkeeper.windts.com/` → 同样 `(35) SEC_E_INVALID_TOKEN`。
- 结论：**不能正常访问（应用层被阻断）**。

### B. TLS 是否正常？

**服务器侧正常；会话被中间层破坏。**

- 服务器侧 TLS 正常：换任意非 windts.com 的 SNI（或无 SNI）即可与服务器完成 TLS（实测 TLSv1.3；证书链受信）。
- 服务器证书（旁路取得）：`CN=*.windts.com`；SAN=`*.windts.com, windts.com`；签发 Let's Encrypt；有效期至 2026-11-16。
- 被拦时：TLS ClientHello（SNI ∈ windts.com 域）收到 **明文 HTTP 302**（119 字节），不是证书问题、不是 TLS 版本问题。
- 无 SNI 时收到 7 字节 TLS alert（`15 03 03 00 02 02 28` = fatal handshake_failure），说明服务器 TLS 栈有正常应答。

### C. 登录 API 请求是否到达正确后端？

**后端链路正确无误；但正常发起的请求在 TLS 阶段就被拦，到不了应用层。**

- 旁路验证（`--resolve probe.local:8443:119.147.24.195` + `Host: bookkeeper.windts.com`，SNI=probe.local）：
  `POST /api/v1/auth/login`（空 JSON `{}`）→ `HTTP/1.1 422 Unprocessable Entity`，body 为 FastAPI 标准校验错误：
  `{"detail":[{"type":"missing","loc":["body","email"],...},{"type":"missing","loc":["body","password"],...}]}`
- 443 同样路径验证：同样 422（两端口对外行为一致：静态站 + `/api/v1/*` → FastAPI）。
- 补充取证（假值凭据）→ `401 invalid_credentials`；外部节点 GET 同 URL → `405 {"detail":"Method Not Allowed"}`（FastAPI 对仅 POST 路由的标准响应）。
- 结论：**8443 → nginx → FastAPI 全链路可达且逻辑正确；正常路径（真实 SNI）的请求未到达 HTTP 层。**

### D. 如果失败，具体卡在哪一层？下一步需要谁做什么？

**卡在「访问路径上的备案拦截层」**：不卡 DNS、不卡端口、不卡服务器 nginx、不卡后端、不卡证书。

拦截特征（已验证）——当「目标=119.147.24.195」且「SNI/Host ∈ windts.com 域」时：

- TLS 握手：ClientHello 被直接回 `HTTP/1.1 302 Found / Location: http://211.154.155.17:809/ceshi2/fdtishi.html`，随后连接被断。
- HTTP（80 端口）：响应中经常同时出现拦截页 302 与真实 nginx 301（两种数据被织入同一连接，偶发 reset）。
- 拦截页原文要点（已抓取）：「网站备案提示 …… 您的网站未备案或存在违规内容，已被系统暂时屏蔽 …… 请联系服务提供商提交白名单申请。」

排除项：同 SNI 指向百度 IP（183.2.172.177:443）**不触发**拦截；`evilwindts.com`（相似但不属 windts.com 域）**不触发**；境外 6 国节点访问完整 URL **全部正常**；本机 Clash 无域名专项规则（CN IP 走 `GEOIP,CN,DIRECT`），拦截在经代理口的路径上同样出现——**本机 Clash 排除嫌疑**。

下一步（按优先级）：

1. **Owner（最高优先）**：核对 `windts.com` 备案状态（工信部备案系统）；未备案→补备案；已备案/备案未接入→联系服务器接入商，按拦截页指引「提交白名单申请」。这是境内按域名直连恢复的合规路径。
2. **Owner（范围确认）**：用手机蜂窝网络（或其它运营商宽带）复测 `https://bookkeeper.windts.com/` 与 `:8443` 登录接口，确认影响范围（当前路径 / 全部大陆线路）。
3. **DSH（可选补证）**：若 VM 所处网络与本次路径不同，在 VM 上对同 URL 做只读复测，提供第二个大陆 vantage。
4. **短期联调替代**：仅在调试中使用「IP+Host/自定义 SNI」方式；App 会因证书主机名不匹配而失败，**不可用于生产**。如需继续联调，建议使用不经此拦截路径的地址（内网地址/临时域名），涉及产品决策。
5. **备选路线（产品决策）**：若不计划备案，可评估更换已备案接入（域名/主机位置），涉及证书与 App 配置变更。

## 二、分层探测结果摘要

### 1) DNS

- 本机 `Resolve-DnsName bookkeeper.windts.com` → `198.18.0.111`（Clash fake-IP，TTL=1）。
- 公共 DNS（223.5.5.5 / 8.8.8.8）→ `119.147.24.195`（真实 A 记录）。
- 无 AAAA 记录。

### 2) TCP

- `Test-NetConnection bookkeeper.windts.com -Port 8443` → True；443 → True（经本机代理层）。

### 3) TLS 对照矩阵（原始字节级，重复多次结果稳定）

| SNI | 目标 | 结果 |
|---|---|---|
| bookkeeper.windts.com | 119.147.24.195:8443 / :443 | 收到 HTTP 302 备案页注入（阻断） |
| windts.com / www.windts.com | 同上 | 同上（阻断） |
| evilwindts.com | 同上 | 正常到达服务器 TLS（证书名不匹配报错） |
| www.baidu.com | 同上 | 正常到达服务器 TLS（握手成功，证书为 *.windts.com） |
| （无 SNI） | 同上 | 服务器 TLS alert（15 03 03 00 02 02 28） |
| bookkeeper.windts.com | 百度 IP 183.2.172.177:443 | 正常（未被拦） |

### 4) HTTP 明文

- `http://bookkeeper.windts.com/` → 拦截页 302 与真实 nginx 301 混合（竞争织入，偶发 reset）。
- `http://119.147.24.195:8443/`（直连）→ nginx/1.18.0 原生 `400 The plain HTTP request was sent to HTTPS port`（服务器 nginx 状态正常）。

### 5) API 路由（旁路验证）

- 见上文 C；`8443` 与 `443` 的 `/` 均返回同一官网静态页（26,451 字节；Last-Modified 2026-10-14）。
- `8443` 未暴露 `/health`（返回 404）。

### 6) 外部视角（独立取证）

- check-host.net 6 节点（巴西/法国/匈牙利/伊朗/俄罗斯/乌克兰）对完整 URL 发起请求 → 全部 `405`。
- r.jina.ai 境外抓取同 URL → `405 {"detail":"Method Not Allowed"}`。
- 结论：**服务器/域名/证书从境外完全正常。**

## 三、已验证事实

1. DNS：真实 A 记录 119.147.24.195；本机 198.18.0.111 为 Clash fake-IP（非真实解析）。
2. 本机所有公网流量经「黑马」SSLVPN 全隧道（PPP 适配器 10.254.2.15，默认路由优先级 35；出口显示 61.141.113.0 深圳电信）。
3. TCP 到 8443/443 均可建立（经本机代理层）。
4. TLS：SNI ∈ windts.com 域时被注入 HTTP 302（备案页）破坏；其它 SNI/无 SNI 时可正常进行 TLS。
5. 服务器证书正常（*.windts.com，Let's Encrypt，有效期内）。
6. 登录 API 后端正常：422（空 JSON）/401（假值）/405（GET）均为预期行为。
7. 境外访问正常（6 国节点 + 境外抓取）。
8. 拦截页由 211.154.155.17:809 提供（Apache/PHP），标题「网站备案提示」。

## 四、推测（未完全证实）

- 拦截设备为「备案核查/未备案拦截系统」，位于大陆侧访问路径上（服务器接入侧或路径中间）；当前仅证实「本机所经路径」被拦，**是否影响全部大陆用户需复测**。
- 本机「黑马」SSLVPN 全隧道增加了排查复杂度；无证据显示其主动参与过滤，但**建议在无第三方 VPN 的环境复测一次**再下最终结论。
- 该拦截大概率是 App/浏览器登录失败的真实根因（凡走真实域名的连接都会被拦）。

## 五、未验证 / 待办

- `windts.com` 备案状态的事实核查（第三方查询接口本次失败，未完成）。
- 211.154.155.17 拦截设备的运营方归属。
- 其它运营商/地区是否同样被拦（建议手机蜂窝复测）。
- VM 内网 8000/8001 状态（本机不可达 VM：192.168.5.121 ping 超时、无路由；未做内网结论，不以内网结果代替公网结论）。
- Android 真机端到端（本轮未执行）。

## 六、复现命令（关键片段）

```powershell
# DNS / 路由
Resolve-DnsName bookkeeper.windts.com -Type A
Resolve-DnsName bookkeeper.windts.com -Type A -Server 223.5.5.5
Test-NetConnection bookkeeper.windts.com -Port 8443
Find-NetRoute -RemoteIPAddress 119.147.24.195

# 任务指定 POST（预期 (35) TLS 失败）
curl.exe -i --connect-timeout 5 -X POST -H "Content-Type: application/json" --data "{}" "https://bookkeeper.windts.com:8443/api/v1/auth/login"

# 原始字节探针（只读；脚本在 %TEMP%\bk8443\raw_probe.py）
# 用法: python raw_probe.py <ip> <port> <label> [sni|-]
python "$env:TEMP\bk8443\raw_probe.py" 119.147.24.195 8443 realIP-8443 bookkeeper.windts.com

# 旁路验证（证明 API 正常；仅限调试）
curl.exe -sS -k -i --resolve probe.local:8443:119.147.24.195 -X POST -H "Content-Type: application/json" -H "Host: bookkeeper.windts.com" --data "{}" "https://probe.local:8443/api/v1/auth/login"
```

## 七、本机环境说明与边界

- 本机存在两层隧道：Clash/Mihomo（fake-IP 198.18.0.111）+ 第三方 SSLVPN「黑马」（全隧道；`C:\SSLVPN CLIENT\SvpnAgent.exe`）。所有本机公网访问均经该路径。
- 仓库内不存在 8443 配置（唯一相关记录：DSH Phase 0 报告曾记录 VM 本机 8443 当时空闲）→ 8443 入口配置在本仓库之外（服务器/入口侧）。
- 本次未修改任何配置/服务，未提交/推送/合并；临时探测脚本位于 `%TEMP%\bk8443\`（只读，可复跑、可删）。
- 本报告为新增文档，未纳入 Git 提交；如需收录/提交请 Owner 指示。
