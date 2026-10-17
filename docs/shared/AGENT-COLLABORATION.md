# Bookkeeper 双 Agent 协作规范（Codex + DSH）

| 字段 | 值 |
|---|---|
| 文档路径 | `docs/shared/AGENT-COLLABORATION.md` |
| 文档版本 | v1.1（2026-10-17 修订：新增 §9「master 保护策略与分支纪律」，迁移自 `dsh/git-workflow-status` 的有效决策） |
| 来源环境 | Codex 开发机 `D:\Learn\bookkeeper`（Windows） |
| 来源分支 | `shared/agent-sync`（基于 `master` `165604906a17317e4311c5c8b25623e7f718a83c`；本分支提交见 `docs/shared/SYNC-LOG.md`） |
| 测试对象 | 不适用（流程规范） |
| 事实/推测/未知 | 规范条款均为约定；涉及项目事实的引用见 `PROJECT-STATUS-AND-ENV-MAP.md` §6 |
| 生成时间 | 2026-10-17 (+08)；精确时间以 git 提交记录为准 |

## 1. 目标与适用范围

本规范约束 Codex（开发/构建/Android）与 DSH（VM/部署/服务器核查）的长期协作方式。两种角色对同一仓库、同一项目事实必须使用同一套分支职责、共享流程与证据口径。Owner 决策优先于本规范。

## 2. 分支职责（长期结构）

| 分支 | 职责 | 写入者 | 合并/部署规则 |
|---|---|---|---|
| `master` | 正式项目基线 | Owner 批准后由指定执行者合并 | 只有 Owner 明确批准才能合并成果或部署；任何 Agent 不得自行推送（除非 Owner 当场授权） |
| `codex/work` | Codex 长期工作分支：常规开发、测试、构建、开发侧文档 | Codex | 任务完成后合回本分支；成果进入 `master` 需 Owner 批准 |
| `dsh/work` | DSH 长期工作分支：服务器核查、运行环境证据、部署状态、协作记录 | DSH | 同上；不直接改业务代码之外的范围需符合任务授权 |
| `shared/agent-sync` | 双方共享发布分支：状态摘要、版本对应表、真机测试记录、调查报告、交接说明、协作规范 | Codex 与 DSH（分别提交，互不覆盖） | **不自动合入 `master`，不自动触发部署**；仅作为可引用的版本化证据 |

## 3. 分支使用纪律

1. 常规任务从各自的长期工作分支（`codex/work` / `dsh/work`）拉出临时分支（建议 `codex/task-<topic>`、`dsh/task-<topic>`），完成后合回长期分支；不再默认直接在 `master` 或历史任务分支上开发。
2. 现有分支一律**不删除、不改名、不强推**。历史分支清单与分类见 `PROJECT-STATUS-AND-ENV-MAP.md` §3。
3. 对他人分支**只读**。需要协作的材料发布到 `shared/agent-sync`，不通过合并他人工作分支传递。
4. 出现冲突（同时修改同一共享文件等）：先停止覆盖，保留双方修改，通过 Owner 协调后再合并。

## 4. 共享发布 / 读取流程（七步）

1. 发布者先 `git fetch origin`，核对 `origin/shared/agent-sync` 的最新状态。
2. 从最新 `shared/agent-sync` 拉出更新，在 `docs/shared/` 下新增/修改材料并提交。
3. 推送到 `origin/shared/agent-sync`。
4. 在 `docs/shared/SYNC-LOG.md` 追加一行 `ANNOUNCE`（时间、发布者、commit、文件路径、一句话摘要）。
5. 告知另一方（经 Owner 转达或直接消息）：**commit + 文件路径**。
6. 接收者 `fetch` 后，按**指定 commit** 读取文件，并在 `SYNC-LOG.md` 追加 `READ-CONFIRMED` 行（或由 Owner 代记并注明渠道）。
7. **未推送的本地文件不算共享成果；口头转述不能替代版本化证据。** 是否已读取以 `SYNC-LOG.md` 记录为准。

补充：共享文档统一放在 `docs/shared/`，以确保 DSH 的 `sparse-checkout=docs` 能直接检出；`dist/` 等路径不在其稀疏范围内，若需读取请用 `git show <commit>:<path>` 或经 Owner 批准调整 sparse（只读）。

## 5. 证据与状态口径（必须区分）

- 状态分级：**已开发 / 已提交 / 已推送 / 已构建 / 已交付 / 已安装 / 已测试 / 已部署** —— 两两不可替代，不得用前一状态推断后一状态。
- 测试 APK 记录必须包含：SHA-256、文件大小、版本（versionName/versionCode）、**实际 `BACKEND_BASE_URL`**（建议用 dex 扫描验证）、构建参数（如 `backendBaseUrl` 覆盖、`aiMode`、`gatewayBaseUrl`）、构建时间、安装与测试结果、设备信息（型号/Android 版本/网络/时间）。
- 服务器探测（443/8443 的 HTTP 请求、422/405 等）**不等于** Android 真机注册成功；构建成功不等于安装成功或测试通过。
- 每份共享材料必须带元数据：文件路径、来源环境、来源分支与 commit、测试对象及其 SHA-256（如适用）、已证实事实 / 推测 / 未知、生成时间。

## 6. 环境边界

- **Codex 开发仓库**（`D:\Learn\bookkeeper`）不是 VM 的实际运行目录；本机构建产物不是交付/部署事实。
- **DSH 的核查仓库**（shallow + `sparse-checkout=docs` + `blob:none`）不是 VM 实际后端代码目录，也不能视为完整代码树。
- **VM 实际运行版本**必须由服务信息（服务名、PID、启动时间）+ 运行目录文件证据（commit/文件哈希）确认，不能仅凭分支名或 `git ls-remote` 推断。
- 任何服务重启、部署、配置变更必须由 Owner 授权；本规范不授权部署动作。

## 7. 角色分工

| 角色 | 负责 | 输出到 `shared/agent-sync` 的内容 |
|---|---|---|
| Codex | Android 源码、构建与测试、开发侧文档、构建产物哈希与参数记录 | 开发状态、APK 记录、诊断/调查报告、版本对应更新 |
| DSH | VM 运行态、后端日志、部署与网络边界证据、服务器核查 | 运行版本证据、日志摘录（含时间戳）、部署状态、网络核查结论 |
| Owner | 批准 `master` 合并、部署、权限与例外 | 决策记录（可由执行者代录并标注“Owner 决策”） |

## 8. 关联文档

- `docs/shared/PROJECT-STATUS-AND-ENV-MAP.md` — 项目状态与环境对应表（第一轮同步）。
- `docs/shared/SYNC-LOG.md` — 共享发布与读取确认日志（仅追加）。
- `dsh/git-workflow-status@c809e245` 中的 `docs/GIT-WORKFLOW-STATUS.md` — 既有 Git 工作流事实与 Owner 决策记录（未入 `master`；建议由 DSH 迁入 `dsh/work` 或 `shared/agent-sync`）。

## 9. master 保护策略与分支纪律（迁移自 `dsh/git-workflow-status`）

> **迁移说明**：本节内容源自 DSH 旧分支 `dsh/git-workflow-status` 的 `docs/GIT-WORKFLOW-STATUS.md`（最终版 341 行，commit `c809e245d2cfac99d138207718cb41415cf3ef90`）。该文件从未进入 `master`；为避免有效约束随分支沉没，经 DSH 逐条核验后整合于此。
> **来源提交**：`0080820`（新增初版）/ `de1363a`（更正主分支保护表述为三层事实）/ `8c7b368`（收口核实 `master` 未受保护）/ `c809e24`（收口 Owner 决策并扩充强制纪律）。
> 与 §2 / §3 / §4 重复的部分不再重述，本节只保留**新增且仍有效**的约束。

### 9.1 事实前提：`master` 无任何技术保护（已核实，2026-10-16）

| 层次 | 事实 | 证据状态 |
|---|---|---|
| ① 操作上未改变 `master` | 两次推送后远端 `master` 均为 `5e725d19…`，逐字符未变 | ✅ 已实测 |
| ② GitHub 是否配置保护规则 | **不存在任何规则 → 未受保护**（REST `protected=false`；GraphQL `branchProtectionRules=0`、`rulesets=0`） | ✅ 已核实 |
| ③ 是否存在技术拦截 | **不存在**（无规则即无拦截） | ✅ 已确认（依据 ② 的规则枚举；**未**执行推送探测） |

> **关键区分**：层次 ① 为真**不能**推出 ② 或 ③。"本次未推送 `master`"不等于"存在机制拦截"，二者是不同命题。
> 该私有仓库的保护功能受当前计划限制（相关 REST 接口返回 **403**，提示升级 GitHub Pro 或将仓库转为公开）。

### 9.2 Owner 决策：方案 B —— 不启用技术保护（已确认，2026-10-16）

| # | 决策 |
|---|---|
| 1 | **不升级 GitHub Pro** |
| 2 | **不将私有仓库改为公开**（红线：不得为启用保护而改变数据暴露面） |
| 3 | **接受 `master` 当前无技术保护这一事实** |
| 4 | **依靠协作纪律控制风险**（即 §3 与 §9.4） |

> **长期效力**：在 Owner 明确改变决策之前，**一律假定 `master` 无任何技术保护**。任何"服务端会拦下误操作"的假设均不成立。

### 9.3 保留风险（已登记，未消除）

GitHub **不会**技术性阻止持有写权限的凭据执行以下操作：

| 操作 | 命令示例 | 服务端是否拦截 |
|---|---|---|
| 直接推送 | `git push origin master` | ❌ **不会** |
| 强制推送 | `git push --force` / `--force-with-lease` | ❌ **不会** |
| 删除分支 | `git push origin --delete master` | ❌ **不会** |

一次误操作即可直接改写或删除主分支，且**无技术手段事后阻断**；只能依靠基线 SHA 比对发现非预期变更。

### 9.4 补充禁令（在 §3 之上的显式条款）

1. **禁止删除 `master`**（`git push origin --delete master`）。
2. **"PR 已创建"不构成 Owner 批准**；合并 `master` 必须获得 Owner **明确的、事前的**批准，不得以流程已启动为由推定获准。
3. **每次任务开始时先读取最新共享状态文档**（本节 + `PROJECT-STATUS-AND-ENV-MAP.md`），确认约束、未验证项与待办后再操作。
4. **任务要求与本节冲突时暂停并请求 Owner 确认**，不得以"任务要求"为由绕过纪律。
5. **目标分支已被他人推进时**（远端存在本地没有的提交）：**不得**擅自 `push --force`、`reset` 或丢弃他人提交；应先 `fetch` 核实、按快进流程处理，必要时向 Owner 确认。
6. **DSH 不修改 `server/`、`android/` 等业务目录**（除任务明确要求外）。

### 9.5 安全纪律（补充）

1. 令牌、凭据、密码、私密配置**绝不写入**仓库文件、脚本、文档或日志。
2. 令牌输入使用交互式安全流程，不粘贴到聊天、任务文本或普通脚本。
3. **停止生产服务使用 `Stop-Service`**；**勿强杀 NSSM 包装进程**——会留下孤儿进程占用端口（此前已实际发生：`python -m http.server` 曾成为孤儿进程长期占用 8000 端口）。
4. 生产目录 `D:\bookkeeper-backend` 与 Git 工作目录**分离**，互不混用。

### 9.6 部分克隆环境下的操作禁忌（DSH 核查仓库专用）

DSH 仓库为 `--depth 1` + `--filter=blob:none` + `sparse-checkout=docs`。以下操作需遍历全部 blob，会触发全量按需拉取（实测曾超时并遗留数 MB 临时包）：

- ⛔ `git show --stat` / `--numstat`
- ⛔ 全仓库 `git diff` / `git grep`
- ⛔ 未限定路径的 `git checkout` / `git restore`

✅ 推荐：`git cat-file -p <commit>:<path>`、`git ls-tree -r <commit>`、`git rev-parse <commit>:<path>`、`git sparse-checkout add <dir>`。
