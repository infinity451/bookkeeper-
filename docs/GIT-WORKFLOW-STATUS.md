# Bookkeeper · Git 原生工作流接入状态

> 本文件是 **Git 协作能力的单一入口**：汇总已实测打通的读写链路、当前部分克隆的限制、
> Watt Toolkit 遗留安全风险、尚未验证的能力，以及 DSH / Codex / Owner 三方的协作约定。
> 面向读者：Codex、DSH、项目决策者。
>
> **本文件不含任何令牌、凭据、密码或私密配置值。**

| 项目 | 值 |
|---|---|
| 文档日期 | 2026-10-15 |
| 目标仓库 | `https://github.com/infinity451/bookkeeper-.git` |
| 主分支基线 | **`5e725d19e429b4b3cff43377f6a652dea821ea2c`**（`master`，本文档创建时） |
| 后端代码基线 | `ecb692ccd579078aee7c70fc8a36a6f566aad017`（v1.2 Phase 6 验收基线，详见 `BACKEND-V1.2-STATUS.md`） |
| 结论 | **Git 原生读写基本链路已打通并验证**；大批量传输能力**尚未验证** |

---

## 一、结论摘要

| 维度 | 状态 | 说明 |
|---|---|---|
| **读取**（`ls-remote` / `fetch` / `clone` / 按需对象） | ✅ 已验证 | 详见第三节 |
| **写入**（建分支 / 提交 / 推送独立分支） | ✅ 已验证 | 冒烟测试提交已推送且远端 SHA 逐字符一致 |
| **认证** | ✅ 已配置 | 细粒度 GitHub 令牌已存入 Windows 凭据管理器 |
| **主分支保护** | ✅ 保持 | `master` 未被推送、未被合并、未被修改 |
| **大批量传输** | ⚠️ **未验证** | 仅验证过极小上行（1 提交 / 397 字节） |
| **令牌权限范围** | ⚠️ **未独立核实** | 需在 GitHub 设置页确认，理由见第六节 |
| **Watt Toolkit 安全收敛** | 🟡 部分处理 | 入站放行已禁用；证书与 hosts 仍保留，见第五节 |

---

## 二、验证证据（基线快照）

| 项 | 值 |
|---|---|
| 远端 `master` | `5e725d19e429b4b3cff43377f6a652dea821ea2c` |
| 冒烟测试分支 | `dsh/git-workflow-smoke-test` |
| **冒烟测试提交 SHA** | **`d871cfc1003e7d4d8a7e954f74b73d643542b83f`** |
| 测试提交父提交 | `5e725d19e429b4b3cff43377f6a652dea821ea2c`（与 master 同一提交，未分叉） |
| 测试提交内容 | `DSH-GIT-WORKFLOW-SMOKE-TEST.md`（397 字节，冒烟测试用，未改动任何业务代码） |
| 远端一致性 | 远端分支 SHA 与本地提交 SHA **逐字符一致（40/40 字符）** |
| 推送耗时 | 6 秒 |

> 冒烟测试分支为**临时验证产物**，经 Owner 验收后可删除；删除前请勿合并入 `master`。

---

## 三、已验证能力（均为实测，非推断）

| 能力 | 命令 | 实测结果 |
|---|---|---|
| 列远端引用 | `git ls-remote origin` | EXIT=0（3.7s / 4.2s / 4.5s 多次） |
| 拉取更新 | `git fetch origin master` | EXIT=0（5.1s） |
| 部分克隆 | `git clone --depth 1 --filter=blob:none --no-checkout` | EXIT=0（7.4s，214 个对象，59.39 KiB） |
| 按需取回单个文件 | `git cat-file -p HEAD:<path>` | 9 个文件全部成功（单个 4.1–5.4s） |
| 稀疏检出 | `git sparse-checkout set docs` | 仅检出 78/1573 文件（4.96%） |
| 祖先对象按需取回 | `git cat-file -p <sha>` / `git rev-parse <sha>:<path>` | 可经 promisor 机制取回祖先 commit/tree |
| 创建分支 | `git switch -c <branch>` | EXIT=0 |
| 创建提交 | `git commit` | EXIT=0，作者身份 `Bookkeeper Dev <dev@localhost>` |
| **推送独立分支** | `git push -u origin <branch>` | **EXIT=0（6s，`* [new branch]`）** |
| 远端 SHA 校验 | `git ls-remote --heads origin` | **与本地逐字符一致** |

### 认证配置

| 项 | 值 |
|---|---|
| 凭据类型 | **细粒度 GitHub 令牌**（权限限定为该仓库 `Contents: Read and write`，有效期 30 天） |
| 存储位置 | **Windows 凭据管理器**（由 Git Credential Manager 2.6.1 写入） |
| 传输方式 | 令牌经**标准输入**交给 `git credential approve`；**未作为命令行参数**、未写入脚本/配置文件/环境变量/日志 |
| 旧凭据处置 | 写入新凭据前已清除该主机的旧凭据（**先删旧再写新**） |

> 令牌值、凭据标识细节**不在本文档记录**，也不应写入任何项目文件。

---

## 四、当前部分克隆的限制（重要）

本工作目录采用**部分克隆（partial clone）+ 稀疏检出（sparse-checkout）**，以适配低带宽链路。

### 4.1 当前克隆形态

| 项 | 值 |
|---|---|
| 浅克隆 | 是（`--depth 1`） |
| 部分克隆过滤 | `remote.origin.partialclonefilter = blob:none`（treeless） |
| promisor 远端 | `remote.origin.promisor = true` |
| 稀疏检出规则 | `docs`（cone 模式：包含仓库根目录文件 + `docs/` 目录） |
| 工作区文件数 | **78 / 1573（4.96%）** |
| 本地提交数 | 1（浅克隆边界） |
| `remote.origin.fetch` | `+refs/heads/master:refs/remotes/origin/master`（**仅跟踪 master**） |

### 4.2 ⛔ 禁止操作（会触发全量 blob 拉取或长时间卡顿）

在 treeless 部分克隆下，以下操作需要遍历全部 blob，会触发全量按需拉取（曾在实测中超时并遗留数 MB 临时包）：

- `git show --stat` / `--numstat`
- 全仓库 `git diff`
- 全仓库 `git grep`
- 全仓库 `git checkout` / `git restore`（未限定路径）
- 反复尝试完整克隆

### 4.3 ✅ 推荐操作（只取所需）

- 读取单个文件：`git cat-file -p HEAD:<path>`
- 列出文件清单：`git ls-tree -r HEAD --name-only`
- 取子树哈希：`git rev-parse HEAD:<dir>`
- 取祖先对象：`git cat-file -p <sha>`（promisor 按需取回）
- 扩展工作区：`git sparse-checkout add <dir>`（按需拉取该目录 blob）

### 4.4 其他注意事项

- **每次按需读取都需要联网**，实测单个文件约 4–5 秒；受当前链路吞吐限制（见第五节）。
- **跨分支 fetch**：`git fetch origin` 只会更新 `master`；要取其他分支需显式指定，例如 `git fetch origin dsh/git-workflow-smoke-test`。
- 在某个分支上执行 `git pull` 可正常工作（推送时已用 `-u` 建立分支级上游）。
- 浅克隆**不影响**推送：本次已实测基于 `master` 的新提交可正常推送（仅上行新对象）。

---

## 五、Watt Toolkit 遗留安全风险

为打通此前完全阻断的 GitHub 访问，目标 VM 上安装了 Watt Toolkit（Steam++）并启用了 **GitHub 加速**项。其实现方式为 **本机反向代理 + hosts 劫持 + 自签根证书（MITM 式）**，带来以下遗留风险。**当前为「暂时保留」状态，尚未长期确认。**

### 5.1 已做的收敛（本次）

| 措施 | 状态 |
|---|---|
| 禁用 4 条 **入站** Allow 防火墙规则 | ✅ 已完成（覆盖 Domain/Private/Public，原 `LocalPort=Any`） |
| 出站 Allow 规则 | 保留（反代连出所需，属正常默认行为） |
| 系统代理 / WinHTTP / Git 代理 | 未被该工具修改（`ProxyEnable=0`，WinHTTP 直连，Git 无代理） |
| 系统级 / 全局 Git 配置 | 未被提升（仍保持 `openssl` 后端等原值） |

### 5.2 仍存在的风险（未消除）

| 风险 | 说明 |
|---|---|
| **受信任根证书** | 自签根证书已装入 `CurrentUser\Root` 与 `LocalMachine\Root` **两个受信任根存储**；其私钥可对**任意域名**签发被本机信任的证书（整机级信任变更） |
| **DNS 语义变更** | 33 个域名被 hosts 静态改写为 `127.0.0.1`（含 GitHub 系 29 个 + `huggingface.co`、`hub.docker.com`、`greasyfork.org`、`update.greasyfork.org`） |
| **本地监听** | 反代监听 `0.0.0.0:80` 与 `0.0.0.0:443`（**入站放行已禁用**，局域网连入已被防火墙阻断） |
| **非目标站点异常** | `hub.docker.com` 实测 HTTP 502、`greasyfork.org` 与 `update.greasyfork.org` 实测 HTTP 403（不可用） |
| **吞吐偏低** | 经反代访问实测约 **26.7–34.8 KB/s** |
| **大 pack 稳定性** | clone 的大 pack 流曾有**三次卡死记录**（小 pack 与单文件传输正常） |
| 自启动 | ✅ 无 `startupTask` 扩展、无 Windows 服务、无计划任务、无 Run 启动项（**不会随系统自启**） |

### 5.3 还原方式（如需）

1. 移除 hosts 中 `# Steam++ Start` … `# Steam++ End` 区块（**须连同块前空行一并删除并保留 UTF-8 BOM**，否则无法与基线哈希逐字节一致）；
2. 删除两份自签受信任根证书；
3. 退出 Watt Toolkit（释放 80/443 监听）并删除其防火墙规则；
4. 如需彻底卸载，通过其原始安装渠道卸载。

> 详细命令与已验证的基线哈希见项目报告归档（见第八节）。

---

## 六、尚未验证的能力（勿当作已具备）

| # | 未验证项 | 原因 / 现状 |
|---|---|---|
| 1 | **大批量传输** | 目前仅验证过**极小上行**（1 提交 / 397 字节 / 6 秒）。真实代码推送（数 MB）在实测带宽下可能显著偏慢，且大 pack 流有历史卡死记录。**不能由小提交成功推断大 pack 上行同样稳定。** |
| 2 | **令牌权限范围** | `Contents: Read and write` 系 Owner 声明；GitHub REST API 的 `permissions` 字段反映的是**认证用户**对仓库的权限，**不反映**细粒度令牌的实际 scope（实测细粒度令牌同样返回 `admin=true`），故无法从 API 侧独立核实。**建议在 GitHub 设置页核对。** |
| 3 | **加速关闭后的行为** | 关闭 Watt Toolkit 后 hosts 恢复、Git 是否可直接访问 GitHub（走真实证书）尚未实测。 |
| 4 | **Android 真机端到端联调** | 未完成：缺 Android SDK、未设 `JAVA_HOME`、无 `android/local.properties`、无已构建 APK、无连接设备；另有明文白名单待补 `192.168.5.121`。详见 `BACKEND-V1.2-STATUS.md` §3.1。 |
| 5 | 后端保留风险 R-1 ～ R-7 | 含 I-6 注册接口枚举面、限流单进程、`pool_pre_ping` 因果未实证等，详见 `BACKEND-V1.2-STATUS.md` §3.2。 |

---

## 七、协作约定

为降低误操作风险，三方按以下约定协作：

| 角色 | 职责 |
|---|---|
| **Owner** | 重要合并决策；令牌与凭据的创建与轮换；安全策略与长期保留决策 |
| **Codex** | **业务代码开发** |
| **DSH** | **部署与验证**；Git 工作流操作与证据留痕 |

### 7.1 分支与推送纪律

1. **DSH 默认只推送 `dsh/*` 分支，不直接推送 `master`。**
2. **`master` 的合并由 Owner 决定**；需要变更主分支时通过 Pull Request 或 Owner 明确授权后进行。
3. 业务代码改动由 Codex 负责；DSH 不在未经要求的情况下修改 `server/`、`android/` 等业务目录。
4. 部署验证由 DSH 执行，验证结论以**实测证据**为准，不以推断宣布通过。
5. 临时/验证性分支使用 `dsh/` 前缀，便于识别与清理。

### 7.2 安全纪律

1. 令牌、凭据、密码、私密配置**绝不写入**仓库文件、脚本、文档或日志。
2. 令牌输入使用交互式安全流程（不粘贴到聊天、任务文本或普通脚本）。
3. 停止生产服务使用 `Stop-Service`；**勿强杀 NSSM 包装进程**（会留下孤儿进程占用端口）。
4. 生产目录 `D:\bookkeeper-backend` 与 Git 工作目录分离，互不混用。

### 7.3 当前待办

| 优先级 | 事项 | 归属 |
|---|---|---|
| 高 | 大批量传输能力验证（真实规模代码推送） | DSH |
| 高 | 令牌 scope 在 GitHub 设置页核对 | Owner |
| 中 | 冒烟测试分支 `dsh/git-workflow-smoke-test` 验收后处置（合并或删除） | Owner |
| 中 | Watt Toolkit 长期保留决策（含证书与 hosts 处置） | Owner |
| 中 | Android 真机联调前置补齐（SDK / JDK / 白名单一条） | Owner / DSH |
| 低 | 后端保留风险 R-1 ～ R-7 排期 | Owner |

---

## 八、相关产物索引

| 文件 | 说明 |
|---|---|
| `docs/BACKEND-V1.2-STATUS.md` | 后端 v1.2 总状态（Phase 1–6） |
| `docs/BACKEND-PHASE6-DEPLOYMENT-REPORT.md` | Phase 6 部署与验收报告（PASS） |
| `docs/BACKEND-REVIEW-REMEDIATION-REPORT.md` | 总 Review 问题集中整改报告 |
| `docs/BACKEND-FOUNDATION-TASKBOOK-v1.2.md` | 需方基线（Owner Approved） |
| 本文件 | Git 原生工作流接入状态 |

> 与本次 Git 接入相关的完整验证报告（含逐项证据链、还原命令与基线哈希）在 DSH 侧独立归档，未纳入本仓库。

---

## 九、变更记录

| 日期 | 变更 | 分支 |
|---|---|---|
| 2026-10-15 | 新增本文件；记录 Git 读写链路验证结论、部分克隆限制、Watt Toolkit 遗留风险与三方协作约定 | `dsh/git-workflow-status` |

---

**维护约定**：本文件描述的是**工作流能力与约束**，不记录每次操作日志。当读写能力边界、安全状态或协作约定发生变化时更新本文件，并在变更记录中登记。
