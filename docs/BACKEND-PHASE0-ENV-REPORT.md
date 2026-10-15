# BACKEND-PHASE0-ENV-REPORT.md

**Bookkeeper Backend Foundation — Phase 0 环境核实报告**

| 项目 | 值 |
|---|---|
| 报告日期 | 2026-10-14 |
| VM 主机名 | DESKTOP-7I6UMLR |
| 执行者 | DSH Agent（会话 session-135bf5bb-a58e-4334-b5e2-5122d8eea705） |
| 执行账号 | DESKTOP-7I6UMLR\admin（Administrators 组成员，**当前会话未提权**） |
| 报告落盘路径 | `D:\project\BACKEND-PHASE0-ENV-REPORT.md` |
| 执行模式 | 全程只读；未安装、未变更、未提交任何内容 |

> **端口归属更新（2026-10-15 Owner 决策，覆盖本报告 §B1 与"端口规划"）**
>
> 静态网站**继续使用 8000**（不迁移）；**Bookkeeper Backend API 使用 8001**；Web 侧 `/api/ai/*`、`/api/gateway/*` 路由及其部署地址不变。
> 本报告记录的"方案 A：静态站点迁至 8080、8000 完整让给 API"**不再执行**——下文所有关于 8000 让位 / 8080 迁移 / 8000 入站放行的表述仅作为当时的历史记录保留。
> 现行执行口径见 `BACKEND-VM-PHASE0-DSH-PROMPT.md`（已同步更新为 8001）与 `BACKEND-FOUNDATION-FINAL-IMPLEMENTATION-REPORT.md`。
| 架构基线 | Backend Foundation v1.2（决策 D1–D6 冻结） |

---

## 一、主表：逐项检查结果

| # | 检查项 | 当前状态 | 发现问题 | 建议方案 |
|---|---|---|---|---|
| 1 | **Windows 系统版本** | Windows 10 专业版 22H2，Build 19045.6466（x64），InstallDate 2024-08-11，LastBoot 2026-09-09 22:01 | ① 为**客户端版**而非 Windows Server，与"D1 Windows 原生部署"兼容但需注意 Windows 10 已于 2025-10-14 结束主流支持（本机已装 2026-09 补丁，应为 ESU 通道）；② 存在挂起文件重命名操作（PendingFileRenameOperations=True） | 保持现状可用。**建议在安装 PostgreSQL 前先重启一次**，清空挂起重命名队列，避免安装器被占用文件阻塞。ESU 到期时间需 Owner 侧确认 |
| 2 | **补丁/更新状态** | 近期补丁：KB5126256(2026-09-09)、KB5071982/KB5071959(2026-08-31)、KB5066790/KB5072653(2026-08-29)；wuauserv/BITS 均为 Manual/Stopped；无 CBS/WU 待重启标记 | 补丁较新（距报告日约 1 个月），状态健康；更新服务为手动触发（正常默认） | 无需动作。进入 Phase 1 后按季度核查即可 |
| 3 | **CPU** | Intel Xeon Gold 6133 @2.50GHz，**2 路 × 2 核 = 4 逻辑处理器**（NumberOfProcessors=2，NumberOfLogicalProcessors=4） | **物理核仅 2 核（每路 2 核）**，逻辑处理器数 4 与基线"4 vCPU"数值一致，但物理核数偏少，超线程/多路折算下单核性能余量有限 | 数值满足基线，可进入。建议后续把 API 与 Worker 的并发度限制在 2–4 进程量级，避免依赖高并发 |
| 4 | **内存** | 总 32.00 GB，当前可用 22.86 GB；两条 QEMU 16GB | 与基线 32GB **完全一致** | 满足基线。PostgreSQL 建议 `shared_buffers` 控制在 2–4GB 区间（约占 8–12%），为 API 与 Worker 留足余量 |
| 5 | **磁盘** | C: 119.35GB（可用 47.25GB / 39.6%）；D: 179.98GB（可用 154.36GB / 85.8%）；另有 E: UDF 只读 ISO 4.64GB；合计数据盘约 299.33GB | 总量≈300GB 与基线一致；但**系统盘 C: 仅剩 47.25GB**，而 PostgreSQL 默认安装与数据目录均落 C 盘，长期增长有压力 | **强烈建议**：PostgreSQL 程序装 C 盘、**数据目录指向 D 盘**（如 `D:\pgsql\data`）；venv 与仓库副本也放在 D 盘 |
| 6 | **Python 环境** | `python` → **Python 3.12.10**（`C:\Program Files\Python312\python.exe`）；`py -0p` → 3.12（默认，`*`）+ 3.9.13；`pip 25.0.1`（对应 3.12） | ① Python 3.12 **已存在**，满足 FastAPI 现代版本要求；② 存在双版本（3.12/3.9），`where python` 还含 `WindowsApps\python.exe`（Store 别名占位符），直接调用 `python` 存在歧义风险 | 后续所有命令**显式使用 `py -3.12`** 或绝对路径 `C:\Program Files\Python312\python.exe`，避免误用 3.9 或 Store 别名 |
| 7 | **venv 准备条件** | `venv` 模块 OK、`ensurepip` OK；D:\ 根与 D:\project 的 ACL 中 `Authenticated Users` 具 **Modify** 权限 → 非提权即可创建；D 盘可用 154.36GB | 无阻塞。唯一注意点：`python -m venv` 若指定到 C 盘受保护目录（如 `C:\Program Files`）会失败 | 推荐路径 **`D:\bookkeeper-backend\.venv`**（不在系统盘、ACL 允许、空间充裕）。Phase 1 执行命令见第四节「附录 D」 |
| 8 | **Git 状态** | `git version 2.50.1.windows.1`（`D:\Git\cmd\git.exe`），可用 | **该 VM 上不存在 Bookkeeper 后端仓库副本**。`C:\bookkeeper-site` 经核实**不是 Git 仓库**（无 `.git`，git 命令报 `not a git repository`），实为静态下载站点（`index.html` / `start-server.bat` / `assets` / `config` / `downloads` / `versions`）；`D:\project` 下仅有 arknights-auto、chat_bot、vm-ops、wxauto_logs、_session_extract | Phase 1 开始前需先克隆仓库。克隆与工作目录建议 `D:\bookkeeper-backend`（**本阶段未执行任何克隆/提交/分支操作**） |
| 9 | **PostgreSQL 状态** | **未安装**：`psql` 不在 PATH 且无匹配文件；`Get-Service *postgres*` 无任何服务；`C:\Program Files\PostgreSQL` 与 `(x86)` 目录均不存在；已安装程序清单中无 PostgreSQL | 属"计划内缺口"（本阶段禁止安装）。附带确认：VM 已装 **SSMS 20.2 / Microsoft ODBC Driver 17 / OLE DB Driver 18 / Integration Services 16.0** 等 SQL Server 客户端生态，但**无 MSSQL 引擎服务**，端口 1433 空闲 — 不构成冲突 | 推荐**官方 Windows 安装包（EDB PostgreSQL 16.x/17.x x64）**，安装时选择：数据目录放 `D:\pgsql\data`、端口 5432、以 **Windows 服务（postgresql-x64-16）** 方式自动启动、服务账号用专用低权本地账号（非 NetworkService）。安装需**提权**，等待 Owner 批准后于 Phase 1 执行 |
| 10 | **Windows 服务方案** | `sc.exe` 可用（`C:\Windows\System32\sc.exe`，成功枚举 270 个服务）；**NSSM 未安装**（PATH 与 C:\、D:\ 浅层递归均未找到）；**任务计划程序服务 Running/Automatic**，现有非 Microsoft 任务仅 Edge/OneDrive 更新类 | **当前 DSH 会话未提权**（token 中 `BUILTIN\Administrators` 标记 "Group used for deny only"，完整性级别 Medium），因此 `sc create`、服务安装、`nssm install` 在当前会话**均会失败**，必须经 UAC 提权 | **推荐方案**：NSSM（或 `sc.exe` + `pywin32` 的 `pythonservice.exe`）将 uvicorn 注册为 Windows 服务（开机自启、崩溃自拉、日志重定向）。**备选**：任务计划程序「计算机启动时」触发器 + 「无论用户是否登录都运行」+ 最高权限，实现零额外依赖的开机自启。**执行前提**：Owner 提供一次提权窗口 |
| 11 | **网络 / IP** | 以太网 `192.168.5.121/24`，掩码 255.255.255.0，网关 `192.168.5.254`，网络类别 **Private**；网关 ping 2/2 成功（0ms）；ARP 表见同网段多台主机（.72/.85/.100–.105/.108/.116/.118/.162–.194 等） | **IP 与基线 192.168.5.121 完全一致**，无差异。DHCP/静态未在本阶段判定（未改动） | 建议 Owner 侧确认该地址为**静态/保留租约**，避免重启后漂移导致 Android 端与开发机配置失效 |
| 12 | **防火墙现状** | 三个配置文件（Domain/Private/Public）**全部启用**；入站默认策略**均为 BlockInbound,AllowOutbound**；`Get-NetFirewallRule` 中**不存在** 8000/5432/python/postgres 相关入站规则 | **关键发现：8000 端口无任何入站放行规则** → 即使 API 启动，开发机与 Android 测试机也**无法从局域网访问**（仅本机 127.0.0.1 可通）。5432 同理 | Phase 1 需新增受限入站规则（需提权）：仅放行 8000/TCP 且**限定来源网段 192.168.5.0/24**，不要开放 Any。**5432 建议全程不对局域网开放**（仅本机回环），除非明确需要远程 DBA |
| 13 | **远程通道 / 连通性检查手段** | `sshd` Running/Automatic（22 端口 LISTEN）；`WinRM` Running/Automatic（5985）；`TermService` RDP Running（3389）；`adb` 存在于 `D:\leidian\LDPlayer14\adb.exe`（雷电模拟器自带，未加入 PATH），adb 服务进程在 5037 监听 | 无阻塞。检查手段齐备：SSH/WinRM/RDP 三条远程通道可用；**adb 不在 PATH** 会在联调 Android 测试机时踩坑 | 与开发机/Android 连通性验证方式：① 开发机 → `Test-NetConnection 192.168.5.121 -Port 8000`；② Android 测试机同网段 → 浏览器访问 `http://192.168.5.121:8000/api/v1/health`；③ 若走 USB/模拟器调试，把 `D:\leidian\LDPlayer14` 加入 PATH 或用绝对路径调用 adb |
| 14 | **端口规划** | 逐端口实测：**8000 = 占用**（PID 7848，`python.exe`，命令行 `python -m http.server 8000`，启动于 2026-10-14 21:14:41，本机访问返回 HTTP 200 / `Server: SimpleHTTP/0.6 Python/3.12.10`）；**5432 = 空闲**；**80 = 空闲**；**443 = 空闲**；3000/5000/5433/8080/8443/9000 均空闲 | **唯一实质冲突：8000 端口已被 Bookkeeper 静态下载站点占用**（对应 `C:\bookkeeper-site\start-server.bat`）。该进程为前台 `http.server`，**非 Windows 服务**，重启即消失，属"人为占用"而非系统占用 | 三选一（建议方案 A）：**A（推荐）** 将静态站点迁移到 8080（改 `start-server.bat` 端口），8000 完整让给 API；**B** API 改用 8001 并同步更新 D5 的对外文档（会偏离 `/api/v1/` 的既定对外端口约定）；**C** 静态站点仅在需要发布时临时启动。**本阶段未停止/重启任何进程** |
| 15 | **其他环境发现（非阻塞）** | 已安装：cloudflared 2026.9.1（`C:\Program Files (x86)\cloudflared\cloudflared.exe`，**无对应 Windows 服务**）、PyCharm 2025.1.3.1、Chrome/Edge、微信、QQ、雷电模拟器14、7-Zip、VC++ 运行库 | cloudflared 的存在意味着**后续 HTTPS/外网暴露有现成的隧道方案**，无需依赖 80/443 入站开放或公网 IP；此为意外利好，但也带来一个安全决策点 | 建议在 Phase 1 保持 cloudflared 不启用；待 D3（本版不上传账本数据）与 HTTPS 方案明确后，再决定是否用 Tunnel 暴露 API。**当前 80/443 保持空闲、不开放** |

---

## 二、阻塞项清单（含最小关闭路径）

> 结论：**不存在"不可进入 Phase 1"的硬阻塞**。以下 3 项为"必须先关闭的前置条件"，均可低成本关闭。

| 编号 | 阻塞项 | 严重度 | 影响 | 最小关闭路径 | 责任方 |
|---|---|---|---|---|---|
| **B1** | **8000 端口被 `python -m http.server 8000`（PID 7848，Bookkeeper 静态站点）占用** | **高**（阻断 Phase 1 联调） | API 无法绑定 8000，无法完成 `/api/v1/health` 联调；且与 D5 对外路径约定冲突 | **【Owner 已于 2026-10-14 选定方案 A】** 停掉该前台进程并把 `C:\bookkeeper-site\start-server.bat` 端口改为 8080，8000 完整让给 API（维持 D5 约定不变）。**1 条命令即可关闭，无需重启系统** | **决策已定；待 Phase 1 提权窗口内执行（本阶段未执行）** |
| **B2** | **缺少一次提权（Administrator）执行窗口** | **高**（阻断安装与服务化） | 当前 DSH 会话为 Medium 完整性、Administrators 组被 "deny only"，`sc create` / NSSM 安装 / PostgreSQL 安装 / 防火墙入站规则**全部无法在当前会话完成** | Owner 开通一次提权终端（或由 Owner 亲自执行安装步骤），Phase 1 的安装/服务/防火墙动作在该窗口内一次性完成；DSH 负责准备并逐步校验 | Owner（必须） |
| **B3** | **VM 上不存在 Bookkeeper 仓库副本**（`C:\bookkeeper-site` 为静态站点，非 Git 仓库） | **中**（阻断 D2"复用现有 `server/`"） | 无法落地 D2 决策（复用现有 `server/`，不新建 bookkeeper-backend），Phase 1 无代码基线 | Phase 1 首步克隆仓库到 `D:\bookkeeper-backend`（只读检出即可开始脚手架工作）；克隆需 Owner 提供仓库地址与凭据方式 | Phase 1 执行 |
| **B4** | 存在挂起文件重命名操作（PendingFileRenameOperations=True） | **低**（潜在安装干扰） | 个别安装器（含 PostgreSQL 安装包）可能因占用文件要求重启而中断 | 安装 PostgreSQL **前**重启一次 VM（顺带清空队列），约 2 分钟成本 | Phase 1 执行 |

**建议关闭顺序**：B2（开提权窗口）→ B4（重启）→ B1（让出 8000）→ B3（克隆仓库）→ 进入 Phase 1 脚手架。

---

## 三、与任务书环境基线的差异清单

| 基线项 | 任务书基线 | 实测值 | 是否一致 | 差异说明与影响 |
|---|---|---|---|---|
| **IP 地址** | 192.168.5.121 | **192.168.5.121**（/24，网关 192.168.5.254） | ✅ 一致 | 无差异。建议确认该 IP 为静态或 DHCP 保留 |
| **vCPU** | 4 vCPU | **4 逻辑处理器**（2 路 × 2 核） | ⚠️ 数值一致、口径不同 | 逻辑处理器数 = 4 符合基线；但**物理核仅 2 核**（Xeon Gold 6133，无超线程折算到 4 而是 2 路各 2 核）。单核性能与并行能力低于"4 物理核"机器，建议控制并发度 |
| **内存** | 32 GB | **32.00 GB**（可用 22.86 GB） | ✅ 一致 | 无差异 |
| **磁盘** | ~300 GB | **299.33 GB 合计**（C: 119.35GB + D: 179.98GB，另 E: 4.64GB 只读 ISO） | ⚠️ 总量一致、结构不同 | 基线未说明是否单盘 300GB。实际为**双盘分布**且**系统盘 C: 仅剩 47.25GB 可用**；数据目录/venv/仓库必须规划到 D 盘（154.36GB 可用） |
| **操作系统** | 只写"Windows 原生部署"（D1），未指定版本 | **Windows 10 专业版 22H2 / Build 19045.6466（客户端版）** | ⚠️ 基线未定义 | 属"基线未明确"而非冲突。风险点：① 客户端版无服务器级特性（无故障转移、连接数受客户端许可约束，本场景影响小）；② Windows 10 已于 2025-10-14 结束主流支持，本机靠 ESU 通道获得 2026-09 补丁 — **ESU 到期后存在安全补丁断供风险，需 Owner 侧确认续期或迁移计划** |
| **Python** | 任务书问"是否存在 Python 3.12" | **存在：3.12.10**（另有 3.9.13） | ✅ 满足 | 无阻塞。建议固定 `py -3.12` 调用以消除多版本歧义 |
| **PostgreSQL** | 检查是否已安装 | **未安装** | ⚠️ 计划内缺口 | 与"本阶段禁止安装"一致，非异常 |
| **8000 端口** | 规划为 API 端口 | **已被静态站点占用** | ❌ 冲突 | 见阻塞项 B1，必须先处置 |
| **5432 / 80 / 443** | 规划为 PostgreSQL / 后续 HTTPS | 三者**均空闲** | ✅ 一致 | 无冲突 |

---

## 四、进入 Phase 1 的结论建议

### 结论：**有条件进入 Phase 1（Backend Foundation 工程基础）**

**判定依据**

- 环境**硬指标全部达标或优于基线**：Python 3.12.10 已就位（venv/ensurepip 可用）、32GB 内存精确匹配、磁盘总量≈300GB 且 D 盘余量 154GB、IP 与基线逐字一致、Git 2.50.1 可用、git 与 pip 的下载通道（出网正常）。
- **不存在不可修复的硬阻塞**：唯一实质冲突（8000 端口）是一个可 1 条命令关闭的前台进程；权限缺口与仓库缺口都是"待执行动作"，不是环境缺陷。
- **风险集中在权限与规划，而非能力**：本机具备完整运行 FastAPI + PostgreSQL + Windows 服务的条件。

**放行条件（须全部满足后启动 Phase 1）**

1. ~~Owner 确认 8000 端口归属~~ → **已确认（2026-10-14）：静态站点迁至 8080，8000 保留给 API，维持 D5 约定不变**（属 Phase 1 执行动作，本阶段未执行）；
2. Owner 开通**一次提权执行窗口**（用于 PostgreSQL 安装、服务注册、防火墙规则）；
3. 安装前**重启 VM** 清空挂起文件重命名队列；
4. 提供 **Bookkeeper 仓库地址**以完成克隆（D2 落地前提）；
5. 确认 PostgreSQL **数据目录落 D 盘**、**5432 不对外开放**（仅回环）；
6. 确认 Windows 10 **ESU 续期或后续迁移计划**（非阻塞，但应在本季度内明确）。

**Owner 决策记录（2026-10-14）**

| 决策项 | Owner 选择 | 落地时机 |
|---|---|---|
| 8000 端口归属 | **方案 A**：静态站点迁至 8080，8000 完整让给 API（维持 D5 约定） | Phase 1（需提权窗口；本阶段未执行） |
| 本轮后续动作 | **仅回收报告**至仓库 `docs/`，其余安装/变更一律等待 Owner 批准 | 立即 |

**Phase 1 首个可交付里程碑建议**

环境就绪 → 克隆仓库至 `D:\bookkeeper-backend` → 创建 `D:\bookkeeper-backend\.venv`（Python 3.12）→ 在 `server/` 内落地 `/api/v1/health` 最小可运行骨架 → 以任务计划程序或 NSSM 注册为服务 → 仅放行内网 8000 入站 → 开发机与 Android 测试机验证 `/api/v1/health` 返回 200。

> 本阶段**未执行**上述任何写操作，全部为建议，等待 Owner 批准。

---

## 附录

### 附录 A：全部只读命令清单（按检查项分组）

**A1. 执行环境**
```powershell
hostname
whoami
(Get-Location).Path
Get-Date -Format "yyyy-MM-dd HH:mm:ss zzz"
```

**A2. Windows 系统与更新**
```powershell
Get-CimInstance Win32_OperatingSystem | Select-Object Caption,Version,BuildNumber,OSArchitecture,InstallDate,LastBootUpTime | Format-List
Get-ItemProperty "HKLM:\SOFTWARE\Microsoft\Windows NT\CurrentVersion" | Select-Object ProductName,DisplayVersion,ReleaseId,CurrentBuild,UBR,EditionID,InstallationType | Format-List
Get-HotFix | Sort-Object InstalledOn -Descending | Select-Object -First 10 HotFixID,Description,InstalledOn
Get-Service wuauserv,BITS | Select-Object Name,Status,StartType
Test-Path "HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Component Based Servicing\RebootPending"
Test-Path "HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\WindowsUpdate\Auto Update\RebootRequired"
Get-ItemProperty "HKLM:\SYSTEM\CurrentControlSet\Control\Session Manager" -Name PendingFileRenameOperations
```
> 说明：`winver` 为 GUI 程序，无法在无界面会话中取回文本输出，故以注册表 `CurrentVersion` + `Win32_OperatingSystem` 组合替代，信息等价（ProductName / DisplayVersion / Build / UBR / EditionID）。

**A3. CPU / 内存 / 磁盘**
```powershell
Get-CimInstance Win32_Processor | Select-Object Name,NumberOfCores,NumberOfLogicalProcessors,MaxClockSpeed,AddressWidth
Get-CimInstance Win32_ComputerSystem | Select-Object Manufacturer,Model,NumberOfProcessors,NumberOfLogicalProcessors,TotalPhysicalMemory,HypervisorPresent
$env:NUMBER_OF_PROCESSORS
Get-CimInstance Win32_PhysicalMemory | Select-Object BankLabel,Capacity,Speed,Manufacturer
Get-CimInstance Win32_OperatingSystem | Select-Object TotalVisibleMemorySize,FreePhysicalMemory
Get-CimInstance Win32_LogicalDisk -Filter "DriveType=3" | Select-Object DeviceID,VolumeName,Size,FreeSpace,FileSystem
Get-Volume | Where-Object DriveLetter | Select-Object DriveLetter,FileSystemLabel,FileSystem,Size,SizeRemaining,HealthStatus
```

**A4. Python 与 venv 条件**
```powershell
python --version
py -0p
py --list
pip --version
where.exe python
where.exe pip
python -c "import venv, sys; print('venv OK, python', sys.version)"
python -c "import ensurepip; print('ensurepip OK')"
python -c "import sys; print(sys.executable); print(sys.prefix)"
Get-Acl "C:\Program Files\Python312" | Select-Object -ExpandProperty Access | Select-Object IdentityReference,FileSystemRights,AccessControlType
$id=[Security.Principal.WindowsIdentity]::GetCurrent(); $p=New-Object Security.Principal.WindowsPrincipal($id); $p.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
Get-Acl "D:\" | Select-Object -ExpandProperty Access | Select-Object IdentityReference,FileSystemRights,AccessControlType
```

**A5. Git 与仓库副本**
```powershell
git --version
where.exe git
Get-ChildItem C:\,D:\ -Directory -Depth 2 | Where-Object { $_.Name -match "bookkeep" } | Select-Object -ExpandProperty FullName
Get-ChildItem "C:\bookkeeper-site" -Force | Select-Object Mode,Name,LastWriteTime
Test-Path "C:\bookkeeper-site\.git"
git -C "C:\bookkeeper-site" rev-parse --is-inside-work-tree
git -C "C:\bookkeeper-site" branch --show-current
git -C "C:\bookkeeper-site" log -1 --oneline
git -C "C:\bookkeeper-site" status --short
git -C "C:\bookkeeper-site" remote -v
Get-ChildItem "D:\project" -Force | Select-Object Mode,Name,LastWriteTime
```

**A6. PostgreSQL**
```powershell
psql --version
where.exe psql
Get-Service *postgres* -ErrorAction SilentlyContinue | Select-Object Name,DisplayName,Status,StartType
Test-Path "C:\Program Files\PostgreSQL"
Test-Path "C:\Program Files (x86)\PostgreSQL"
Get-ItemProperty "HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Uninstall\*","HKLM:\SOFTWARE\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall\*" | Where-Object DisplayName | Select-Object DisplayName,DisplayVersion
Get-Service | Where-Object { $_.Name -match "MSSQL|SQL" } | Select-Object Name,DisplayName,Status,StartType
Get-NetTCPConnection -State Listen -LocalPort 1433 -ErrorAction SilentlyContinue
```

**A7. Windows 服务方案**
```powershell
where.exe nssm
Get-ChildItem C:\,D:\ -Filter "nssm*" -Recurse -Depth 2 -ErrorAction SilentlyContinue
where.exe sc.exe
sc.exe query type= service state= all | Select-String "SERVICE_NAME" | Measure-Object
sc.exe query sshd
sc.exe sdshow sshd
Get-ScheduledTask | Where-Object { $_.TaskPath -notlike "\Microsoft\*" } | Select-Object TaskName,State,TaskPath
Get-Service Schedule | Select-Object Name,Status,StartType
net user admin
whoami /groups | Select-String "Administrators|Mandatory Label"
whoami /priv
Get-Service | Where-Object { $_.Name -match "book|fastapi|uvicorn|api" } | Select-Object Name,DisplayName,Status
```

**A8. 网络与防火墙**
```powershell
ipconfig
Get-NetIPAddress -AddressFamily IPv4 | Select-Object InterfaceAlias,IPAddress,PrefixLength,AddressState
Get-NetConnectionProfile | Select-Object InterfaceAlias,Name,NetworkCategory,IPv4Connectivity
Test-Connection -ComputerName 192.168.5.254 -Count 2
Get-NetFirewallProfile | Select-Object Name,Enabled,DefaultInboundAction,DefaultOutboundAction
netsh advfirewall show allprofiles state
netsh advfirewall show allprofiles firewallpolicy
Get-NetFirewallRule -Direction Inbound -Enabled True | Where-Object { $_.DisplayName -match "8000|python|postgres|PostgreSQL|Bookkeeper" }
Get-NetFirewallPortFilter | Where-Object { $_.LocalPort -eq "8000" -or $_.LocalPort -eq "5432" }
Get-Service sshd,TermService,WinRM | Select-Object Name,DisplayName,Status,StartType
arp -a
Get-DnsClientServerAddress -AddressFamily IPv4
Get-NetRoute -DestinationPrefix "0.0.0.0/0"
Get-ChildItem C:\,D:\ -Filter "adb.exe" -Recurse -Depth 3 -ErrorAction SilentlyContinue
```

**A9. 端口规划**
```powershell
netstat -ano | Select-String ":8000|:5432|:80\s|:443\s|:8080|:3000"
Get-NetTCPConnection -State Listen | Select-Object LocalAddress,LocalPort,OwningProcess
Get-NetTCPConnection | Where-Object State -ne "Listen" | Select-Object LocalAddress,LocalPort,RemoteAddress,RemotePort,State,OwningProcess
foreach ($p in 80,443,3000,5000,5432,5433,8000,8080,8443,9000) { Get-NetTCPConnection -State Listen -LocalPort $p -ErrorAction SilentlyContinue }
Get-CimInstance Win32_Process -Filter "ProcessId=7848" | Select-Object ProcessId,Name,ExecutablePath,CommandLine,CreationDate
Get-CimInstance Win32_Process -Filter "Name like '%python%'" | Select-Object ProcessId,Name,ExecutablePath,CommandLine
```

**A10. 只读连通性验证（本机回环，不修改任何状态）**
```powershell
Invoke-WebRequest -Uri "http://127.0.0.1:8000/" -UseBasicParsing -TimeoutSec 5
```

---

### 附录 B：关键原始输出（节选，未改写）

**B1. 系统与虚拟化**
```
Caption        : Microsoft Windows 10 专业版
Version        : 10.0.19045
BuildNumber    : 19045
OSArchitecture : 64 位
InstallDate    : 2024/8/11 19:43:27
LastBootUpTime : 2026/9/9 22:01:22

ProductName      : Windows 10 Pro
DisplayVersion   : 22H2
ReleaseId        : 2009
CurrentBuild     : 19045
UBR              : 6466
EditionID        : Professional
InstallationType : Client

Manufacturer              : QEMU
Model                     : Standard PC (i440FX + PIIX, 1996)
NumberOfProcessors        : 2
NumberOfLogicalProcessors : 4
TotalPhysicalMemory       : 34359193600
HypervisorPresent         : True
NUMBER_OF_PROCESSORS=4
```

**B2. 资源**
```
Name                      : Intel(R) Xeon(R) Gold 6133 CPU @ 2.50GHz
NumberOfCores             : 2
NumberOfLogicalProcessors : 2
MaxClockSpeed             : 2500
（该条目出现 2 次，对应 2 路 CPU）

TotalGB : 32
FreeGB  : 22.86

DeviceID VolumeName SizeGB FreeGB FreePct FileSystem
C:                  119.35  47.25    39.6 NTFS
D:                  179.98 154.36    85.8 NTFS

DriveLetter FileSystemLabel FileSystem SizeGB FreeGB HealthStatus
          C                 NTFS       119.35  47.25 Healthy
          E ESD-ISO         UDF          4.64      0 Healthy
          D                 NTFS       179.98 154.36 Healthy
```

**B3. Python 与权限**
```
Python 3.12.10
 -V:3.12 *        C:\Program Files\Python312\python.exe
 -V:3.9           C:\Users\admin\AppData\Local\Programs\Python\Python39\python.exe
 -V:3.12 *        Python 3.12 (64-bit)
 -V:3.9           Python 3.9 (64-bit)
pip 25.0.1 from C:\Program Files\Python312\Lib\site-packages\pip (python 3.12)
where python → C:\Program Files\Python312\python.exe
               C:\Users\admin\AppData\Local\Microsoft\WindowsApps\python.exe   ← Store 别名占位符
where pip    → C:\Program Files\Python312\Scripts\pip.exe
venv OK, python 3.12.10 (tags/v3.12.10:0cc8128, Apr  8 2025, 12:21:36) [MSC v.1943 64 bit (AMD64)]
ensurepip OK
sys.executable = C:\Program Files\Python312\python.exe
sys.prefix     = C:\Program Files\Python312

IsAdmin=False
User=DESKTOP-7I6UMLR\admin

net user admin → Local Group Memberships  *Administrators
whoami /groups → BUILTIN\Administrators  ... Group used for deny only
                 Mandatory Label\Medium Mandatory Level  S-1-16-8192
```

**B4. Git 与仓库**
```
git version 2.50.1.windows.1
where git → D:\Git\cmd\git.exe

搜索 bookkeep 目录 → C:\bookkeeper-site
Test-Path "C:\bookkeeper-site\.git" → False
git -C "C:\bookkeeper-site" rev-parse --is-inside-work-tree
  → fatal: not a git repository (or any of the parent directories): .git
（branch / log / status / remote 均返回同一 fatal，仓库不存在）

C:\bookkeeper-site 内容：
  d----- assets     2026/10/14 11:52:43
  d----- config     2026/10/14 15:12:47
  d----- downloads  2026/10/14 15:12:47
  d----- versions   2026/10/14 15:12:47
  ------ index.html       2026/10/14 15:01:56
  ------ README.md        2026/10/14 11:37:44
  ------ start-server.bat 2026/10/14 11:17:16

D:\project 内容：
  arknights-auto / chat_bot / vm-ops / wxauto_logs / _session_extract
```

**B5. PostgreSQL**
```
psql --version → （psql 不是可识别的命令）
where psql      → INFO: Could not find files for the given pattern(s).
Get-Service *postgres* → （无任何返回）
Test-Path "C:\Program Files\PostgreSQL"      → NOT FOUND
Test-Path "C:\Program Files (x86)\PostgreSQL" → NOT FOUND
已安装程序清单（节选，无 PostgreSQL）：
  Microsoft SQL Server Management Studio - 20.2     20.2.30.0
  Microsoft ODBC Driver 17 for SQL Server           17.10.6.1
  Microsoft OLE DB Driver for SQL Server            18.7.4.0
  Integration Services                              16.0.5491.7
  Python 3.12.10 Core Interpreter (64-bit)          3.12.10150.0
  Git 2.50.1 / cloudflared 2026.9.1 / PyCharm 2025.1.3.1
  HMS Core 6.9.0.300 / 雷电模拟器14 14.0.31.0 / 微信 4.1.8.107 / QQ 9.9.35.52892
MSSQL 引擎服务 → （无）；端口 1433 → 空闲
```

**B6. 服务方案**
```
where.exe nssm → （未找到）
C:\、D:\ 浅层递归搜索 nssm* → （无结果）
where.exe sc.exe → C:\Windows\System32\sc.exe
sc.exe query type= service state= all | SERVICE_NAME 计数 → 270
sc.exe query sshd → STATE : 4  RUNNING
sc.exe sdshow sshd → D:(A;;CCLCSWRPWPDTLOCRRC;;;SY)(A;;CCDCLCSWRPWPDTLOCRSDRCWDWO;;;BA)(A;;CCLCSWLOCRRC;;;IU)(A;;CCLCSWLOCRRC;;;SU)
非 Microsoft 计划任务（共 5 项，均为 Edge/OneDrive 更新类，State=Ready）
Get-Service Schedule → Running / Automatic
（无 book/fastapi/uvicorn/api 相关服务）
```

**B7. 网络与防火墙**
```
Ethernet adapter 以太网:
   IPv4 Address  : 192.168.5.121
   Subnet Mask   : 255.255.255.0
   Default Gateway : 192.168.5.254

以太网   192.168.5.121  24  Preferred
Loopback 127.0.0.1       8  Preferred

NetworkCategory : Private      IPv4Connectivity : Internet

Test-Connection 192.168.5.254 → 2/2 成功（ResponseTime 0）
Get-NetRoute 0.0.0.0/0 → NextHop 192.168.5.254, 以太网, Metric 0
DNS 服务器 → 192.168.5.254, 8.8.8.8

Firewall Profiles：Domain/Private/Public 三者 Enabled=True
netsh advfirewall show allprofiles state → 三者 State ON
netsh advfirewall show allprofiles firewallpolicy → 三者 BlockInbound,AllowOutbound
8000/5432 相关入站规则 → （无任何匹配，规则为空）

sshd        OpenSSH SSH Server          Running  Automatic
TermService Remote Desktop Services     Running  Manual
WinRM       Windows Remote Management   Running  Automatic

arp -a（同网段部分）: 192.168.5.72 / .85 / .100 / .101 / .102 / .103 / .105 / .108 / .116 / .118 / .162 / .163 / .180 / .181 / .182 / .185 / .186 / .188 / .190 / .191 / .192 / .194
adb → not on PATH；实际位置 D:\leidian\LDPlayer14\adb.exe（PID 11680，监听 5037）
```

**B8. 端口**
```
netstat -ano 关键行：
  TCP    0.0.0.0:8000    0.0.0.0:0    LISTENING    7848
  TCP    [::]:8000       [::]:0       LISTENING    7848

逐端口判定：
  PORT 80    = FREE
  PORT 443   = FREE
  PORT 3000  = FREE
  PORT 5000  = FREE
  PORT 5432  = FREE
  PORT 5433  = FREE
  PORT 8000  = IN USE by PID 7848 (python)
  PORT 8080  = FREE
  PORT 8443  = FREE
  PORT 9000  = FREE

占用者详情：
  ProcessId      : 7848
  Name           : python.exe
  ExecutablePath : C:\Program Files\Python312\python.exe
  CommandLine    : python  -m http.server 8000
  CreationDate   : 2026/10/14 21:14:41

本机回环验证：
  Invoke-WebRequest http://127.0.0.1:8000/ → HTTP 200
  length=26451, Server=SimpleHTTP/0.6 Python/3.12.10

本机全部 LISTEN 端口（节选）：
  22(sshd) / 135 / 139 / 445 / 3080(node, DSH Web GUI, 127.0.0.1) / 3389(RDP)
  4001,4301,4310,5283,9210(QQ) / 5037(adb) / 5040 / 5357 / 5985(WinRM)
  7680 / 8000(python) / 10086(kvipgui) / 15721(cc-switch) / 47001
```

---

### 附录 C：脱敏声明与执行边界

- 本报告**不含**任何密码、密钥、令牌、连接串或凭据信息；已安装程序清单与进程命令行均为非敏感元数据。
- 全程**未接触**任何真实账单数据、用户数据或生产库。
- 全程**未执行**任何写操作：未安装软件、未创建 venv、未创建数据库、未修改注册表、未改防火墙、未启停服务、未 `git` 提交/推送/建分支、未改动任何仓库文件。
- 唯一的状态改变性动作仅为**只读探测**（如端口连通性查询、本机 HTTP GET）；`python -m http.server 8000` 进程为**任务开始前已存在**，本报告未启动、未停止该进程。
- 本报告为 Phase 0 交付物，等待 Owner 审阅；**其后的任何安装/变更动作均需 Owner 明确批准**。

---

### 附录 D：Phase 1 将使用的命令示例（本阶段**未执行**，仅备案）

```powershell
# D-1 克隆仓库（B3 关闭后执行，需 Owner 提供仓库地址）
git clone <REPO_URL> D:\bookkeeper-backend
git -C D:\bookkeeper-backend rev-parse --abbrev-ref HEAD

# D-2 创建并激活 venv（推荐路径 D:\bookkeeper-backend\.venv）
py -3.12 -m venv D:\bookkeeper-backend\.venv
D:\bookkeeper-backend\.venv\Scripts\Activate.ps1
D:\bookkeeper-backend\.venv\Scripts\python.exe --version
D:\bookkeeper-backend\.venv\Scripts\python.exe -m pip install --upgrade pip

# D-3 安装依赖（Phase 1 批准后）
D:\bookkeeper-backend\.venv\Scripts\python.exe -m pip install fastapi "uvicorn[standard]"

# D-4 PostgreSQL 安装后自检（Phase 1 批准后）
& "C:\Program Files\PostgreSQL\16\bin\psql.exe" --version
Get-Service postgresql*          # 期望 Running / Automatic

# D-5 8000 入站放行（限定内网来源；需提权）
New-NetFirewallRule -DisplayName "Bookkeeper API 8000 (LAN)" `
  -Direction Inbound -Protocol TCP -LocalPort 8000 `
  -RemoteAddress 192.168.5.0/24 -Action Allow -Profile Private

# D-6 注册 Windows 服务（二选一）
#  方案一 NSSM（推荐，需先装 NSSM）
#    nssm install BookkeeperAPI "D:\bookkeeper-backend\.venv\Scripts\python.exe" "-m uvicorn app.main:app --host 0.0.0.0 --port 8000"
#    nssm set BookkeeperAPI AppDirectory "D:\bookkeeper-backend"
#    nssm set BookkeeperAPI Start SERVICE_AUTO_START
#  方案二 任务计划程序（零额外依赖）
#    schtasks /create /tn "BookkeeperAPI" /tr "D:\bookkeeper-backend\.venv\Scripts\python.exe -m uvicorn app.main:app --host 0.0.0.0 --port 8000" /sc onstart /ru SYSTEM /rl highest

# D-7 联调验证（开发机执行）
Test-NetConnection 192.168.5.121 -Port 8000
Invoke-WebRequest http://192.168.5.121:8000/api/v1/health -UseBasicParsing
```

---

**报告结束** — 执行者：DSH Agent ｜ 主机：DESKTOP-7I6UMLR ｜ 日期：2026-10-14 ｜ 状态：待 Owner 审阅
