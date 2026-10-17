# Bookkeeper 双 Agent 协作规范（Codex + DSH）

| 字段 | 值 |
|---|---|
| 文档路径 | `docs/shared/AGENT-COLLABORATION.md` |
| 文档版本 | v1.0（首版，2026-10-17） |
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

