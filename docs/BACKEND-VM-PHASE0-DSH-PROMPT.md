# BACKEND-VM-PHASE0-DSH-PROMPT.md

**用途**：交给目标 Windows VM（DESKTOP-7I6UMLR / 192.168.5.121）上的 DSH Agent，**一次性完成"环境准备"**（拉取最新已推送项目 + 配置后端运行环境）。
**状态**：Executable / Owner 已确认（2026-10-14）
**说明**：本提示词只做一次性环境准备；完成后 VM **不参与日常开发阶段的验证**，保持待命，等待最终部署测试阶段。
**输出**：`BACKEND-PHASE0-ENV-REPORT.md`（VM 上生成，由执行者回收为仓库 `docs/BACKEND-PHASE0-ENV-REPORT.md`；取代此前的只读核查报告）。

---

## 提示词正文（复制以下全部内容给 DSH Agent）

【背景】
你是目标 Windows VM（DESKTOP-7I6UMLR，192.168.5.121）上的 DSH Agent。Bookkeeper 后端将在这台 VM 上于**最终运行测试阶段**运行。你的任务只有一件：**一次性完成环境准备**——从 GitHub 拉取最新项目，并配置后端所需的运行环境。完成后你不参与日常开发阶段的验证，等待最终部署测试。
（参考：本 VM 的上一轮只读核查结论为 Python 3.12.10 已装、Git 2.50.1 可用、PostgreSQL 未安装、NSSM 未安装、8000 被静态站点占用、防火墙未放行；以本次实际检查为准。**端口口径（2026-10-15 Owner 更新）：静态网站继续使用 8000（不要迁移、不要停它的进程）；Bookkeeper Backend API 使用 8001**。）

【禁止事项】
1. 不修改业务代码；不提交、不推送、不建分支；不自行改变技术选型（D1–D6 已冻结）。
2. 不创建业务数据库表、不运行任何数据库迁移、不导入账本数据。
3. 不接触真实账单数据；不把密码/密钥/令牌写入报告或日志。
4. 不将 5432 端口暴露给不必要的外部网络（仅本机使用）。
5. 安装过程如需管理员授权或人工输入：**明确报告并等待操作，不绕过权限控制**。

【要完成的工作】
1. **拉取项目（最新已审核并推送的版本）**
   - 仓库：`https://github.com/infinity451/bookkeeper-.git`（默认分支 `master`）
   - 目录：`D:\bookkeeper-backend`（不存在则 clone；已存在则 `git pull`，不要删除目录）
   - 确认并报告：项目路径 / 分支 / commit hash；确认包含 `server/` 与 `deploy/`
   - 只拉取，不改动任何仓库文件。
2. **Python 与依赖（按任务书 D1：Python 3.12 + venv）**
   - 使用 `C:\Program Files\Python312\python.exe` 或 `py -3.12`（避免误用 3.9 或 WindowsApps 别名）
   - 创建 venv：`D:\bookkeeper-backend\.venv`
   - 安装 `D:\bookkeeper-backend\server\requirements.txt`；自检 fastapi / uvicorn 可导入并记录版本
3. **PostgreSQL 服务环境（Windows 原生，按 D1）**
   - 如未安装：安装官方 EDB PostgreSQL 16/17 x64；**数据目录 `D:\pgsql\data`**；端口 5432；以 **Windows 服务（自动启动）** 运行；服务账号用专用低权本地账号（不要 NetworkService）
   - 如当前无法获得管理员授权：完成其余步骤，明确报告"需要管理员授权"的安装动作与最小关闭方式，等待人工处理（不要绕过）
   - **不创建业务库/业务表、不执行迁移**；只做服务级自检（服务状态、`psql --version`、本地连接）
4. **Windows 服务托管 / 日志 / 配置 / 网络条件核实**
   - 服务托管：NSSM 是否存在、`sc.exe` 可用性、计划任务可行性 → 给出推荐与待安装清单（本阶段可不安装）
   - 日志目录：规划并核实可写路径（建议 `D:\bookkeeper-backend\logs`）
   - 配置：确认后端配置方式（环境变量/本地配置；仓库内不得出现密钥）
   - 网络：确认 IP/网关/防火墙现状；确认 5432 未对局域网开放；为 **8001** 准备**受限**入站规则（来源限定 `192.168.5.0/24`）——无提权时列入待办
   - 端口：**静态网站继续使用 8000——不要迁移、不要停止/重启它的进程**；确认 **8001 空闲**（若被占用，只报告占用者 PID 与命令行，不要自行结束进程）；Backend API 规划绑定 8001
5. **一次性冒烟自检**
   - venv 内以 uvicorn 启动 `app.main:app --port 8001`，本机访问 `http://127.0.0.1:8001/health` 应返回 `{"status":"ok"}`（API 路径不变：`/health` 与 `/api/v1/*`）
   - 验证后停止该临时进程，保持环境干净

【输出要求（一次性汇报）】
生成 `BACKEND-PHASE0-ENV-REPORT.md`（先保存在 VM 工作目录，供回收为 `docs/BACKEND-PHASE0-ENV-REPORT.md`），包含：
1. 环境准备结果：**已完成项 / 阻塞项 / 需要人工处理的事项**（逐项列明原因与最小关闭方式）；
2. 关键信息：仓库路径/分支/commit；venv 路径与版本；依赖版本；PostgreSQL 状态；端口与防火墙状态；服务托管建议；
3. 本次执行过的完整命令清单（供审计）；
4. 脱敏声明（无密码/密钥/令牌/账本数据）。

不需要逐阶段验证、不需要长篇报告；环境配好即止。完成后保持待命，等待最终部署测试阶段。

---

## 执行者回收要求（提示词之外，给 Owner/执行者）

1. DSH 完成后，把 `BACKEND-PHASE0-ENV-REPORT.md` 回收并落盘为仓库 `docs/BACKEND-PHASE0-ENV-REPORT.md`（取代旧的只读核查版）；
2. 是否提交由 Owner 决定（本提示词不授权自动提交）；
3. 若存在阻塞项（如缺管理员授权、PostgreSQL 未安装、8001 不可用），按报告中的"最小关闭方式"处理后再复核。
