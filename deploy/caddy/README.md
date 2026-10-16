# Bookkeeper · 8000 端口复用（Caddy：静态站 + 限定 API 反代）

> 状态：**本机开发与验证完成** —— 生产切换（目标 Windows VM 的 8000 端口）**尚未执行**，
> 须经 Owner 决策后由 DSH 按本文件执行。
> 对外网址保持 `https://bookkeeper.windts.com/`（TLS 由外部 nginx 终结，本机不处理证书/DNS）。

## 0. 目标链路与端口

```text
Internet
  ↓ HTTPS（证书/域名在外部 nginx，本次不改）
外部 nginx ──(转发到 VM 的 8000)──►  Caddy :8000
                                     ├── 静态站点（站点根目录，可用环境变量配置）
                                     └── 仅 3 个 API 路径 → 127.0.0.1:8001（uvicorn 后端）
PostgreSQL 5432：仅本机监听，不开放（本方案不涉及）
```

## 1. 文件清单

| 文件 | 用途 |
|---|---|
| `Caddyfile.staging` | **本机预验证**：只监听 `127.0.0.1:8899`，不对局域网暴露、不占用 8000 |
| `Caddyfile.production` | **生产模板**：监听 `:8000`（对外继续提供静态站 + 限定 API 反代） |
| `local_verify.py` | 本机可重复验证（仅标准库）：**socket 级监听范围** / 静态行为 / 拒绝清单 / API 白名单 / 透传 / XFF 对照实验 / 端到端限流身份 |
| `start-caddy.ps1` | 启动脚本（校验环境变量 → `caddy validate` → `caddy run`），默认跑 staging |
| 本文件 | 配置说明、校验与启停、生产切换与回滚、可信代理链说明 |

> Caddy 二进制**不入库**：需要时从官方渠道获取并核验（见 §5）。

## 2. 环境变量

| 变量 | 必填 | 说明 |
|---|---|---|
| `BOOKKEEPER_SITE_ROOT` | 是（staging） | 静态站点根目录。**VM 正式环境为 `C:\bookkeeper-site`**；production 模板默认即该值 |
| `BOOKKEEPER_API_UPSTREAM` | 否 | 后端上游，默认 `127.0.0.1:8001`。**仅本机测试时覆盖**；正式环境保持默认 |

> 未设置 `BOOKKEEPER_SITE_ROOT` 时，staging 会退化为自解释哨兵目录（静态请求全部 404，fail-closed）；
> `start-caddy.ps1` 会在启动前显式校验该目录存在。

## 3. 安全边界（配置中已落实）

1. **API 只代理 3 个路径**（显式白名单，**不使用** `/api/*` 通配）：
   `POST /api/v1/auth/register`、`POST /api/v1/auth/login`、`GET /api/v1/users/me`。
2. **未列入白名单的 `/api/*` 一律 404**，且**不会**到达后端（由 `local_verify.py` 断言 stub/后端未收到）。
3. **拒绝下载清单**：`README.md`、启动脚本（`*.bat/*.cmd/*.ps1/*.sh`）、`config/`、`.env*`、`.git/`、`.DS_Store`、`*.ini/*.log/*.bak/*.old`、`web.config`、`.htaccess`。
4. **不开启目录列表**（`file_server` 默认行为，已实测 `/assets/sub/` → 404 不列目录）。
5. **不开启 Caddy admin API**（`admin off`，无 2019 管理端点）；**不做 TLS**（`auto_https off`）。
6. staging **只监听回环** `127.0.0.1:8899` —— 由站点块内显式的 **`bind 127.0.0.1`** 保证（见下）；production 监听 `:8000`（**通配是生产设计**，该端口本身仍受 VM 防火墙与外部 nginx 约束）。

> ⚠️ **`bind` 不能省略**：Caddyfile 站点地址（`http://127.0.0.1:8899`）里的主机名只是 **Host 匹配器**，
> 并不限制监听接口；实测（含真实 Windows VM 复现）不写 `bind` 时 Caddy 会监听 **`:8899`（`0.0.0.0` / `::`，全接口）**，
> 非回环 IP 也能访问。因此 staging 站点块内显式写明 `bind 127.0.0.1`，且验证脚本改为**读取 socket 监听表**判定监听范围
> （不能只靠 HTTP 响应——通配监听同样会对回环请求返回 200）。
> production 的 `http://:8000` **有意保持通配**（外部 nginx/隧道需从本机之外访问），请勿添加 `bind`。

> ⚠️ **上线前必须做**：`Caddyfile.staging` 与 `Caddyfile.production` 的拒绝清单是**同一份正则**，两处修改须保持同步；
> 并请按 `C:\bookkeeper-site` 的**真实文件清单**复核该清单（本次开发机无法看到该目录内容）。

## 4. 校验与启停

### 4.1 配置校验（官方工具）

```powershell
$env:BOOKKEEPER_SITE_ROOT = 'D:\bookkeeper-backend\site'   # 本机示例；VM 正式为 C:\bookkeeper-site
caddy validate --config deploy\caddy\Caddyfile.staging --adapter caddyfile
caddy validate --config deploy\caddy\Caddyfile.production --adapter caddyfile
```

### 4.2 本机可重复验证（推荐）

```powershell
# 基本项（静态 / 拒绝清单 / API 白名单 / 透传）——需要 caddy.exe
python deploy\caddy\local_verify.py --caddy <caddy.exe>

# 追加：Caddy trusted_proxies 对照实验
python deploy\caddy\local_verify.py --caddy <caddy.exe> --research-trusted-proxies

# 追加：三段链路端到端（客户端→nginx 模拟→Caddy→真实后端，使用临时 SQLite 库）
# --python 指向 server venv（如 D:\bookkeeper-backend\.venv\Scripts\python.exe）
python deploy\caddy\local_verify.py --caddy <caddy.exe> --backend-e2e --python <venv python>
```

验证脚本的边界：站点根目录与 stub 后端都在**临时目录/回环地址**，结束时清理；不触碰生产库、不注册真实用户。

其中「监听范围」一项为 **socket 级证据**（Windows 读 `netstat -ano`，POSIX 读 `/proc/net/tcp*`）并附第二重判据
（尝试经本机**非回环**地址连接，必须不可达）；若把 staging 的 `bind` 去掉，这两项会立即失败（已用修复前配置做过反证）。

### 4.3 启动 / 停止（staging）

```powershell
# 启动（前台运行，Ctrl+C 停止）
.\deploy\caddy\start-caddy.ps1 -SiteRoot D:\bookkeeper-backend\site

# 或手动
$env:BOOKKEEPER_SITE_ROOT='D:\bookkeeper-backend\site'
caddy run --config deploy\caddy\Caddyfile.staging --adapter caddyfile

# 停止：前台窗口 Ctrl+C；若后台启动，按监听端口找进程后停止
Get-NetTCPConnection -State Listen -LocalPort 8899 | Select-Object OwningProcess
Stop-Process -Id <PID>
```

## 5. 生产切换与回滚（**须 Owner 批准；由 DSH 在 VM 执行**）

> 本仓库只提供配置与脚本；**切换 8000 尚未执行**。切换涉及停用现有静态站服务，属生产变更。

**切换前检查**

1. 按 `C:\bookkeeper-site` 真实文件清单复核拒绝清单（§3 第 3 条）；
2. 确认后端已按 §6 配置 `BK_TRUSTED_PROXIES` 并以 `--no-proxy-headers` 运行；
3. 确认 8000 端口当前占用者（现有静态站进程）与停止方式，并记录**回滚命令**（重启原静态站）。

**切换步骤（建议顺序）**

1. 用**备用端口**先跑一遍 production 配置：`caddy run --config deploy\caddy\Caddyfile.production` 之前，
   可先把监听地址临时改为 `127.0.0.1:8898`（或直接用 staging 配置）完成本机/内网验证；
2. 停止占用 8000 的现有静态站进程；
3. 启动 Caddy（production）：`caddy run --config deploy\caddy\Caddyfile.production`（或注册为服务，另行决策）；
4. 验证：首页/changelog/APK 下载、3 个 API 路径、`/api/v1/others` → 404、README/脚本 → 404；
5. 观察外部 nginx 侧与后端日志，确认登录/注册可用。

**回滚**：停止 Caddy，重新启动原静态站进程（恢复 8000 原状）。Caddy 不修改站点文件，回滚无需数据恢复。

## 6. 限流与可信代理链（**关键，当前 BLOCKED**）

后端限流按客户端 IP 计数（登录 10 次/分/IP、注册 5 次/分/IP）。经 Caddy 反代后，必须让"真实客户端 IP"穿过代理链，
否则**所有用户会共享一个限流桶**（本机已验证该故障场景）。实测结论（`local_verify.py --research-trusted-proxies`）：

| Caddy 配置 | 客户端发送 XFF | 后端收到 XFF |
|---|---|---|
| 未配置 `trusted_proxies` | `198.51.100.7` | `127.0.0.1`（**替换**为直连对端；真实客户端丢失） |
| 配置 `trusted_proxies static <外部代理 IP>` | `198.51.100.7` | `198.51.100.7, 127.0.0.1`（**保留链 + 追加直连对端**） |

因此正确的生产配置需要**三处同时正确**：

1. **Caddy（:8000）**：在全局块加入（`trusted_proxies` 只能写在 `servers` 里）：
   ```
   {
       admin off
       auto_https off
       servers {
           trusted_proxies static <外部 nginx 的源 IP 或隧道源 IP>
       }
   }
   ```
   —— 该 IP **目前未知**（外部 nginx 真实 IP / 转发方式未确认）→ **BLOCKED**，不得用 `*` 或私网段猜测。
2. **后端（127.0.0.1:8001）**：`BK_TRUSTED_PROXIES=127.0.0.1,<外部 nginx 的源 IP>`，并以
   `--no-proxy-headers` 运行 uvicorn（让应用层成为唯一解析口径；即使忘加该参数，uvicorn 内置算法同样是
   "从右向左取首个不可信地址"，结果一致，但**推荐显式关闭**以免两处口径混淆）。
3. **不要把** `forwarded-allow-ips=*`、整个私网段或"XFF 第一个地址"当作真实客户端。

**BLOCKED 清单（需 Owner/DSH 提供后才能定稿）**
- 外部 nginx 的源 IP（VM 上观察到的连接来源）与其 XFF 行为（追加还是替换）；
- 据此在 Caddy production 模板中加入 `trusted_proxies`（本仓库暂不写入未知 IP）。

## 7. Caddy 二进制获取与校验（不入库）

```powershell
# 1) 下载官方发布（示例：v2.11.7 windows_amd64）与官方校验和
curl.exe -sL -o caddy.zip       https://github.com/caddyserver/caddy/releases/download/v2.11.7/caddy_2.11.7_windows_amd64.zip
curl.exe -sL -o checksums.txt   https://github.com/caddyserver/caddy/releases/download/v2.11.7/caddy_2.11.7_checksums.txt

# 2) 校验（SHA512 必须与官方 checksums 中该文件行一致）
(Get-FileHash .\caddy.zip -Algorithm SHA512).Hash.ToLower()
Select-String checksums.txt -Pattern 'caddy_2\.11\.7_windows_amd64\.zip'

# 3) 解压后确认版本
Expand-Archive .\caddy.zip -DestinationPath .\caddy
.\caddy\caddy.exe version
```

> 本机验证时使用 v2.11.7（zip 的 SHA512 已与官方 `checksums.txt` 逐字符比对通过）。
> Caddy 二进制、zip 与校验和文件均**不提交进 Git**（`.toolchain/` 已在 `.gitignore` 中忽略）。
