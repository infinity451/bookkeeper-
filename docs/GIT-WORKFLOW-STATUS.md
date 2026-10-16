# Bookkeeper · Git 原生工作流接入状态

> 本文件是 **Git 协作能力的单一入口**：汇总已实测打通的读写链路、当前部分克隆的限制、
> Watt Toolkit 遗留安全风险、尚未验证的能力，以及 DSH / Codex / Owner 三方的协作约定。
> 面向读者：Codex、DSH、项目决策者。
>
> **本文件不含任何令牌、凭据、密码或私密配置值。**

| 项目 | 值 |
|---|---|
| 文档日期 | 2026-10-16 |
| 目标仓库 | `https://github.com/infinity451/bookkeeper-.git` |
| 主分支基线 | **`5e725d19e429b4b3cff43377f6a652dea821ea2c`**（`master`，本文档创建时） |
| 后端代码基线 | `ecb692ccd579078aee7c70fc8a36a6f566aad017`（v1.2 Phase 6 验收基线，详见 `BACKEND-V1.2-STATUS.md`） |
| 结论 | **Git 原生读写基本链路已打通并验证**；大批量传输能力**未验证**；**GitHub 主分支保护状态已核实：`master` 当前未受保护**（该私有仓库的保护功能受当前计划限制，见 §2.1）。**Owner 已决策不启用技术保护并接受该事实**（见 §2.1.2），风险由协作纪律控制 |

---

## 一、结论摘要

| 维度 | 状态 | 说明 |
|---|---|---|
| **读取**（`ls-remote` / `fetch` / `clone` / 按需对象） | ✅ 已验证 | 详见第三节 |
| **写入**（建分支 / 提交 / 推送独立分支） | ✅ 已验证 | 冒烟测试提交已推送且远端 SHA 逐字符一致 |
| **认证** | ✅ 已配置 | 细粒度 GitHub 令牌已存入 Windows 凭据管理器 |
| **本次操作未触碰 `master`** | ✅ 已实测 | 冒烟测试与文档归档两次推送后，远端 `master` SHA 均为 `5e725d19…`，逐字符未变 |
| **GitHub 是否配置主分支保护规则** | ✅ **已核实：无任何规则（未保护）** | 2026-10-16 只读核实：REST `branches/master` → `protected=false`；GraphQL `branchProtectionRules.totalCount=0`；GraphQL `rulesets.totalCount=0`；详见 §2.1.1 |
| **保护规则能否阻止直接推送** | ✅ **已确认：不存在技术拦截** | 因**不存在任何保护规则**，没有任何机制会拦截对 `master` 的直接推送 / 强制推送 / 删除；结论来自规则枚举，**未**执行推送探测（按安全约束），见 §2.1.1 |
| **是否启用技术保护（Owner 决策）** | ✅ **已决策：不启用** | Owner 明确决定**不升级 GitHub Pro、不将仓库转为公开、接受 `master` 无技术保护**，暂时依靠协作纪律控制风险；系**已确认决策**而非默认选项，见 §2.1.2 |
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

### 2.1 关于「主分支保护」的核实结论（2026-10-16 收口：已确认未保护）

本节为后续核对追加，用于**更正**本文档初版中的一处过度表述。以下**三个层次必须严格区分**，不可互相替代：

| 层次 | 事实 | 证据状态 |
|---|---|---|
| **① 本次操作未改变 `master`** | 冒烟测试推送与文档归档推送后，远端 `master` 均为 `5e725d19e429b4b3cff43377f6a652dea821ea2c`，逐字符未变 | ✅ **已实测**（两次 `git ls-remote --heads origin` 比对） |
| **② GitHub 仓库是否配置了主分支保护规则** | **不存在任何规则 → `master` 未受保护** | ✅ **已核实（2026-10-16）**，见 §2.1.1 |
| **③ 是否存在可阻止直接推送的技术拦截** | **不存在**（无规则即无拦截；任何具备写权限的账号当前均可直接推送 / 强制推送 / 删除 `master`） | ✅ **已确认**（依据 ② 的规则枚举；**未**执行推送探测） |

> **更正说明**：本文档初版在结论摘要中使用「**主分支保护 → ✅ 保持**」，而其证据仅为「`master` 未被推送 / 合并 / 修改」。该表述**把"本次未触碰"等同于"保护机制有效"，属过度表述**，已在本版更正为上述三行分列。
>
> **层次 ① 为真不能推出层次 ② 或 ③** —— 本次未推送 `master` 完全可能只是因为**未执行**该操作，而非受到任何机制拦截。二者是不同的命题。

**初次核实过程（2026-10-15，当时未能得出结论；保留为历史记录，均未扩大任何权限）**：

| 检查路径 | 结果 | 能否作为判据 |
|---|---|---|
| `git` 协议（`ls-remote` 等） | 仅返回 ref（引用），**不暴露分支保护设置** | ❌ 不能 |
| `gh` CLI（GitHub 官方 CLI） | **未安装**（不在 PATH） | ❌ 不能 |
| 匿名 REST API（`GET /repos/…/branches/master/protection`） | HTTP **401 未授权** | ❌ 不能 —— 401 仅说明未认证，**无法区分**「无权限查看」与「未配置保护」 |
| 使用凭据管理器中的令牌调用 API | **未执行**（按安全约束，不读取、不使用凭据值） | —（有意不做） |
| `git push --dry-run origin master` 探测拦截 | **未执行**（属推送尝试，超出只读范围；且不得为查看设置而扩大权限） | —（有意不做） |

#### 2.1.1 收口核实（2026-10-16，只读；**未修改任何仓库设置**）

核实执行：Codex（开发机 `gh` CLI 2.98.0，登录账号 `infinity451`，对仓库权限 `admin=true`；全部为只读 GET / GraphQL 查询）。

| 检查路径 | 实测结果 |
|---|---|
| REST `GET /repos/…/branches/master` | `protected: false`；SHA = `5e725d19e429b4b3cff43377f6a652dea821ea2c` |
| REST `GET /repos/…/branches`（`master` / `dsh/git-workflow-status` / `dsh/git-workflow-smoke-test`） | **三条全部 `protected: false`** |
| **GraphQL `repository.branchProtectionRules`** | **`totalCount: 0`**（可直接读取，未受计划限制） |
| **GraphQL `repository.rulesets`** | **`totalCount: 0`**（可直接读取） |
| REST `…/branches/master/protection`、`…/rulesets`、`…/rules/branches/master` | 均 **HTTP 403**：`Upgrade to GitHub Pro or make this repository public to enable this feature` |
| 仓库属性 / 属主类型 | `private: true`；属主为**个人账号**（`User`，非组织）→ 无组织级 ruleset 来源 |
| 有意未做的检查 | **未**用 `git push` / `push --dry-run` 或任何写操作探测拦截；**未**新增权限、**未**修改仓库设置 |

**核实结论**：

1. **`master` 当前未受保护** —— 既无经典 Branch protection rule，也无 Repository ruleset，亦无其他实际适用的规则。
2. **GitHub 当前计划限制该私有仓库的保护功能** —— 上述 403 是**功能不可用**（提示"升级 GitHub Pro 或将仓库设为公开"），**不是权限不足**（核实身份为 `admin=true`）；即该仓库当前**无法启用**这些保护能力。
3. **本次核实为只读，未修改任何仓库设置**（未创建规则、未改套餐、未改可见性、未推送 `master`）。
4. **判据修正**：此前引用的"无保护规则时应返回 404"是**公开仓库 / 支持该功能的计划**下的通用行为；**本仓库实际返回 403（计划限制）**，故该 404 判据对本仓库**不适用** —— 本仓库的结论以 **GraphQL 直读**（`branchProtectionRules=0`、`rulesets=0`）为准。

#### 2.1.2 Owner 决策记录：选择方案 B —— 不启用技术保护（**已确认**，2026-10-16）

> **本节为已确认决策，非默认选项。** Owner 在知悉 §2.1.1 的核实结果与下列两个候选方案后，**主动选择**了方案 B。

**决策内容（Owner，2026-10-16，已生效）**：

| # | 决策 |
|---|---|
| 1 | **不升级 GitHub Pro** |
| 2 | **不将私有仓库改为公开** |
| 3 | **接受 `master` 当前无 GitHub 技术保护这一事实** |
| 4 | **暂时依靠协作纪律控制风险**（即 §7.1，而非技术机制） |

**决策依据**：§2.1.1 已核实 `master` 确无保护规则，且该私有仓库的保护功能受当前计划限制（相关 REST 接口返回 403，提示升级 Pro 或转公开）。Owner 在两个候选方案中选择**方案 B**。

以下为决策时的两个候选方案（保留备查）：

| 选项 | 说明 | 约束 |
|---|---|---|
| **A. 保持私有 + 升级到支持保护功能的计划**（GitHub Pro 及以上） | 升级后可在 Settings → Branches / Rules 配置针对 `master` 的保护（要求 PR、必需状态检查、禁止强推 / 删除、禁止绕过等） | 由 Owner 决策并执行升级；自动化流程**不得**擅自变更套餐 |
| **B. 暂时依靠协作纪律**（当前默认） | 维持现状：以 §7.1「只推 `dsh/*`、`master` 合并由 Owner 决定」等纪律约束代替技术拦截 | 明确承认**不存在技术兜底**：任何写权限账号的误操作都无法被 GitHub 阻止 |

> **红线（仍然有效）**：**不得**为启用保护而擅自把仓库改为公开（会改变数据暴露面）；如需改变可见性或套餐，必须由 Owner 明确决策。

**现状态（Owner 已确认）**：**确定无技术保护** —— 一切对 `master` 的变更仅依赖 §7.1 的纪律约束，**不存在可依赖的技术拦截**。

##### 2.1.2.1 保留风险（已登记，未消除）

**GitHub 不会技术性地阻止持有写权限的凭据对 `master` 执行以下操作**（依据 §2.1.1 的规则枚举结论）：

| 操作 | 命令示例 | 服务端是否拦截 |
|---|---|---|
| **直接推送** | `git push origin master` | ❌ **不会** |
| **强制推送** | `git push --force` / `--force-with-lease` | ❌ **不会** |
| **删除分支** | `git push origin --delete master` | ❌ **不会** |

即：**当前 `master` 的保护完全依赖操作者遵守 §7.1 的协作纪律，不存在任何服务端兜底。** 一次误操作即可直接改写或删除主分支，且**无技术手段可事后阻断**（只能依靠 §二 的基线 SHA 比对发现非预期变更）。

**缓解措施**（均为流程性，非技术性）：见 §7.1 A / B / C。

> **本决策的长期效力**：在 Owner 未明确改变决策之前，**一律假定 `master` 无任何技术保护**。任何依赖"服务端会拦下误操作"的假设均不成立。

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
| 2 | ~~GitHub 主分支保护规则是否生效~~ **（已收口，2026-10-16）** | **已核实：`master` 当前未受保护**（GraphQL `branchProtectionRules=0`、`rulesets=0`；REST `protected=false`）；该私有仓库的保护功能受当前计划限制。**仍不得认为 `master` 受机制保护**，详见 §2.1。 |
| 3 | **令牌权限范围** | `Contents: Read and write` 系 Owner 声明；GitHub REST API 的 `permissions` 字段反映的是**认证用户**对仓库的权限，**不反映**细粒度令牌的实际 scope（实测细粒度令牌同样返回 `admin=true`），故无法从 API 侧独立核实。**建议在 GitHub 设置页核对。** |
| 4 | **加速关闭后的行为** | 关闭 Watt Toolkit 后 hosts 恢复、Git 是否可直接访问 GitHub（走真实证书）尚未实测。 |
| 5 | **Android 真机端到端联调** | 未完成：缺 Android SDK、未设 `JAVA_HOME`、无 `android/local.properties`、无已构建 APK、无连接设备；另有明文白名单待补 `192.168.5.121`。详见 `BACKEND-V1.2-STATUS.md` §3.1。 |
| 6 | 后端保留风险 R-1 ～ R-7 | 含 I-6 注册接口枚举面、限流单进程、`pool_pre_ping` 因果未实证等，详见 `BACKEND-V1.2-STATUS.md` §3.2。 |

---

## 七、协作约定

为降低误操作风险，三方按以下约定协作：

| 角色 | 职责 |
|---|---|
| **Owner** | 重要合并决策；令牌与凭据的创建与轮换；安全策略与长期保留决策 |
| **Codex** | **业务代码开发** |
| **DSH** | **部署与验证**；Git 工作流操作与证据留痕 |

### 7.1 分支与推送纪律（**强制**）

> 本节规则为**强制约束**，面向 Codex 与 DSH。
> **由于 `master` 无 GitHub 技术保护（§2.1.2 Owner 已确认不启用），这些纪律是主分支唯一的安全屏障** —— 不存在服务端兜底。

#### A. 分支工作制

1. **Codex 与 DSH 默认一律在独立分支上工作**，不在 `master` 上直接开发、提交或推送。
2. **DSH 的分支统一使用 `dsh/<topic>` 命名**（例如 `dsh/git-workflow-status`、`dsh/git-workflow-smoke-test`），便于识别与后续清理。
3. 业务代码改动由 Codex 负责；DSH 不在未经要求的情况下修改 `server/`、`android/` 等业务目录。

#### B. `master` 保护（流程性）

4. **禁止直接推送 `master`**（`git push origin master`）。
5. **禁止强制推送**（`git push --force` / `--force-with-lease`）。
6. **禁止删除 `master`**（`git push origin --delete master`）。
7. **任何合并到 `master` 的操作，必须事先获得 Owner 明确批准**。批准前不得执行合并、变基，或任何改写 `master` 历史的操作；亦不得以 Pull Request 已创建为由视为已获批准。
   > **注意**：上述禁止事项**均无技术拦截**（§2.1.2.1）—— GitHub 不会阻止它们，违反即直接生效，且无法撤销。

#### C. 状态同步与冲突处理

8. **每次任务开始时，先读取最新项目状态文档**（本文件，以及与任务相关的 `docs/` 下状态 / 验收文档），确认当前约束、未验证项与待办，再开始操作。
9. **任务要求与上述规则冲突时，暂停操作并向 Owner 确认**，不得以"任务要求"为由绕过本节纪律。
   > **实务示例**：若目标分支已被他人推进（远端存在本地没有的提交），**不得**擅自 `push --force`、`reset` 或丢弃他人提交；应先 `fetch` 核实，再按快进流程处理，必要时向 Owner 确认。
10. 部署验证由 DSH 执行，验证结论以**实测证据**为准，不以推断宣布通过。

### 7.2 安全纪律

1. 令牌、凭据、密码、私密配置**绝不写入**仓库文件、脚本、文档或日志。
2. 令牌输入使用交互式安全流程（不粘贴到聊天、任务文本或普通脚本）。
3. 停止生产服务使用 `Stop-Service`；**勿强杀 NSSM 包装进程**（会留下孤儿进程占用端口）。
4. 生产目录 `D:\bookkeeper-backend` 与 Git 工作目录分离，互不混用。

### 7.3 当前待办

| 优先级 | 事项 | 归属 |
|---|---|---|
| 高 | 大批量传输能力验证（真实规模代码推送） | DSH |
| ✅ **已决策** | ~~决定 `master` 保护策略（A/B）~~ → **Owner 已确认采用方案 B**：不升级 GitHub Pro、不转公开、接受 `master` 无技术保护、暂时依靠协作纪律；已转为**长期约束**「始终假定 `master` 无保护，仅依赖 §7.1 纪律」（见 §2.1.2） | Owner |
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
| 2026-10-15 | **更正过度表述**：将「主分支保护 → ✅ 保持」拆分为三个独立层次（① 本次未触碰 `master` 已实测 / ② 保护规则**待 Owner 核实** / ③ 拦截能力**未验证**）；新增 §2.1 记录核实方法、被排除的检查路径与局限；§六、§7.1、§7.3 同步补充相应限定 | `dsh/git-workflow-status` |
| 2026-10-16 | **收口主分支保护核实**：确认 `master` **未受保护**（REST `protected=false`；GraphQL `branchProtectionRules=0`、`rulesets=0`）；记录该私有仓库的保护功能受当前计划限制（相关 REST 接口 403，需升级 Pro 或转公开，后者为红线）；修正「无保护时返回 404」判据说明（本仓库实际 403）；登记 §2.1.2 两个选项；本次核实**只读、未修改任何仓库设置**；§一、§六、§7.1、§7.3 同步收口 | `dsh/git-workflow-status` |
| 2026-10-16 | **收口 Owner 决策**（在 Codex 提交 `8c7b368` 之上叠加）：将 §2.1.2 由「**供 Owner 决策**的选项 A/B」改为「**已确认决策：方案 B（不启用技术保护）**」；新增 §2.1.2.1 保留风险（GitHub **不会**拦截对 `master` 的直接推送 / 强制推送 / 删除）；**§7.1 扩充为强制纪律**（A 分支工作制 / B `master` 保护 / C 状态同步与冲突处理，共 10 条）；§7.3 对应待办转为已决策 + 长期约束；§一 表格与头部结论同步更新 | `dsh/git-workflow-status` |

---

**维护约定**：本文件描述的是**工作流能力与约束**，不记录每次操作日志。当读写能力边界、安全状态或协作约定发生变化时更新本文件，并在变更记录中登记。
