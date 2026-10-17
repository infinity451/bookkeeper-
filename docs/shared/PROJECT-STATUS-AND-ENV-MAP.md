# 项目状态与环境对应表（第一轮同步）

| 字段 | 值 |
|---|---|
| 文档路径 | `docs/shared/PROJECT-STATUS-AND-ENV-MAP.md` |
| 文档版本 | v1.3（2026-10-17 修订：登记 Owner 决定——`dsh/git-workflow-smoke-test` 保留归档、Git 配置漂移检查纳入例行核对） |
| 来源环境 | Codex 开发机 `D:\Learn\bookkeeper`（Windows） |
| 来源分支 | `shared/agent-sync`（基于 `master` `165604906a17317e4311c5c8b25623e7f718a83c`；本分支提交见 `SYNC-LOG.md`） |
| 测试对象 | APK 指纹见 §4（C3A291…9A50A1 / F3B7F60F…78FE / AE43B417…8B4C8D） |
| 事实/推测/未知 | 见 §6（逐条标注来源） |
| 生成时间 | 2026-10-17 (+08)；精确时间以 git 提交记录为准 |

## 1. 版本与基线对应

| 对象 | 版本/基线 | 证据与说明 |
|---|---|---|
| 远端 `master`（本地已知） | `165604906a17317e4311c5c8b25623e7f718a83c` | Codex 本地 `origin/master` 与此一致（最近一次 fetch：2026-10-17 11:51 +08） |
| Codex 开发仓库 HEAD | `1656049…` | 与 `origin/master` 完全一致（ahead/behind = 0） |
| VM BookkeeperAPI 运行代码 | **旧基线 `5e725d1`**（DSH 文件比对，未部署最新 master） | 来源：DSH 报告/Owner 同步；Codex 本机未直连 VM 验证 |
| 代码等价性说明 | `ecb692c → 5e725d1` 仅 5 个 `docs/` 文件差异（+988 行） | Codex 仓库 diff 实测：代码层面等价，差异为文档 |
| 最新 master 的未部署改动 | `5e725d1 → 1656049` 含 `server/` 11 文件（+378，可信代理/限流/配置）与 `deploy/` Caddy 配置等 | Codex 仓库 diff 实测；是否/何时部署需 Owner 决策 |
| 站点分发 APK | Android 0.1.2（`AE43B417…`，3,010,332 字节） | `dist/apk-sha256.txt` 台账记录；**不含账号模块**（见 §4） |

## 2. 环境边界

| 环境 | 路径/地址 | 说明 |
|---|---|---|
| Codex 开发机仓库 | `D:\Learn\bookkeeper` | 完整 Git 仓库（当前分支 `codex/work`）；本机构建产物 ≠ 交付/部署事实 |
| Codex 构建产物 | `android/app/build/outputs/apk/…`、`dist/*.apk` | 均为本机文件；Git 跟踪状态见 §4 |
| DSH 核查仓库（VM 内） | shallow + `sparse-checkout=docs` + `blob:none` | 不能视为完整代码树；`dist/` 不在默认稀疏范围 |
| VM 实际后端 | `D:\bookkeeper-backend\server`，监听 8001，PID 12872 | 来源：DSH 报告；运行版本须以服务信息 + 文件证据确认 |
| 公网入口 | 443 / 8443（外部 nginx → VM 后端） | 具体行为与故障观察见 `docs/reports/codex/` 下 8443 相关报告；根因未定论 |

## 3. 分支清单与分类（2026-10-17 快照）

| 分支 | HEAD | 与 master 关系 | 分类 / 处置 |
|---|---|---|---|
| `master`（origin） | `1656049` | — | 正式基线（本地 `master` 指针 `5e725d1` 为陈旧本地指针，非远端状态） |
| `codex/work` | `1656049` | 分支起点 = master | **Codex 长期工作分支（本次新建并推送）** |
| `dsh/work` | `1656049` | 分支起点 = master | **DSH 长期工作分支（本次新建并推送）** |
| `shared/agent-sync` | 本次首版提交 | 分支起点 = master | **双方共享发布分支（本次新建并推送）** |
| `codex/caddy-8000-reuse` | `d508482` | 已完全合入 master（0 独立提交） | 已完成/已合入历史分支，保留 |
| `codex/docs-reorg` | `6752e02` | 已完全合入 master（0 独立提交） | 已完成/已合入历史分支，保留 |
| `codex/wechat-pay-research` | `1656049` | == master | 历史任务分支（已合入）；今后不再作为默认开发分支 |
| `dsh/git-workflow-status`（origin） | `c809e245` | **4 个独立提交**（`0080820`/`de1363a`/`8c7b368`/`c809e24`） | **保留**；内容（`docs/GIT-WORKFLOW-STATUS.md` 与 Owner 决策记录）建议由 DSH 迁入 `dsh/work` 或 `shared/agent-sync`；本地同名指针 `8c7b368` 为陈旧（落后 origin 1） |
| `dsh/git-workflow-smoke-test`（origin） | `d871cfc` | **1 个独立提交**（冒烟测试文件 397 字节） | **历史冒烟测试分支（Owner 已决定：保留归档）**——不删除、不合并、不改名、不重写历史；**不再作为日常工作分支**；相关决定无需反复请示 |

> 审计说明：以上独立提交均**未**被合并进任何新分支；本任务未删除/改名/强推任何分支。

### 3.1 DSH 长期分支启用与旧分支处置（2026-10-17，v1.2 补充）

| 项 | 状态 |
|---|---|
| DSH 长期工作分支 | **已启用 `dsh/work`**（本地创建并跟踪 `origin/dsh/work` = `1656049`；切换时 HEAD 由 `c809e24` → `1656049`，切换后工作区干净、领先/落后上游 `0 0`） |
| 旧分支 `dsh/git-workflow-status` | **保留**（`c809e245`）；4 个独立提交 `0080820`/`de1363a`/`8c7b368`/`c809e24` **未合并进 `dsh/work`**，仍可通过该分支完整访问 |
| 旧分支 `dsh/git-workflow-smoke-test` | **保留归档**（`d871cfc1`）——Owner 已决定，见 §3.1.1；不再作为日常工作分支 |
| 旧分支有效决策去向 | 已整合入 `docs/shared/AGENT-COLLABORATION.md` **§9**（master 无技术保护的事实与 Owner 决策、保留风险、补充禁令、安全纪律、部分克隆禁忌）；来源提交已在该节逐项标注 |
| DSH 仓库 `remote.origin.fetch` | 原为 `+refs/heads/master:refs/remotes/origin/master`（**仅跟踪 master**，导致 `git switch -c --track origin/dsh/work` 报 `fatal: cannot set up tracking information; starting point … is not a branch`）；**已修正为** `+refs/heads/*:refs/remotes/origin/*` |

> 说明：修正 refspec 属 DSH **本地仓库配置**，不涉及任何远程分支变更；修正后 DSH 各分支均获得正确的 `origin/*` 上游映射（此前 `dsh/git-workflow-status` 与 `dsh/git-workflow-smoke-test` 亦缺上游跟踪）。
> 迁移原则：旧分支的四个提交**仅**提供「仍有效且需双方共同遵守」的决策，**不迁移其历史、不合并分支**；与现规范重复的内容不重述，已被现规范覆盖或过时的内容不迁移（详见 §3.1 末的对照说明）。

#### 3.1.1 Owner 决定：历史冒烟测试分支归档处置（2026-10-17，已生效）

| 项 | 决定 |
|---|---|
| 分支 | `dsh/git-workflow-smoke-test`（origin `d871cfc1003e7d4d8a7e954f74b73d643542b83f`） |
| 处置 | **保留归档**（不删除、不合并、不改名、不重写历史） |
| 保留内容 | 分支本身 + 其 397 字节冒烟测试文件（`DSH-GIT-WORKFLOW-SMOKE-TEST.md`） |
| 定位 | **历史冒烟测试分支，不再作为日常工作分支** |
| 后续 | 此事**已了结**，无需反复请求 Owner 决定 |

> 该分支记录了 2026-10-15 Git 原生写入链路的首次端到端验证（提交 → 推送 → 远端 SHA 逐字符一致），保留它即保留了该验证的可追溯证据。

## 4. APK 清单（本机实测哈希 + 内容核验）

| APK | 路径 | 大小 | 修改时间 | SHA-256 | 版本 | dex 中 BACKEND URL / 账号模块 | Git 跟踪 | 状态/证据 |
|---|---|---|---|---|---|---|---|---|
| 8443 测试包 | `dist/bookkeeper-0.1.2-8443-test.apk` | 3,038,240 | 2026-10-17 10:02:15 | `C3A291DE54AF059255FE895CB9290B7A68EC79061D92E0D1078127F0BD9A50A1` | 0.1.2 / 3 | `https://bookkeeper.windts.com:8443`；账号模块有 | **已跟踪**（blob `2c6a0b58…`，含于 `1656049`） | 已随 master/分支推送；**无真机安装/运行证据**；构建参数= `backendBaseUrl` 覆盖（证据：会话记录，未入库） |
| 真机诊断对应包 | `android/app/build/outputs/apk/release/app-release.apk`（另有 `%TEMP%` 备份同哈希）；**归档**：`dist/bookkeeper-0.1.2-443-device-test.apk`（本共享分支） | 3,038,088 | 2026-10-16 10:24:14 | `F3B7F60F4B68F9BB55055F8D1DBEF806A49EE8F9B3E1FB29DB65C1082CF478FE` | 0.1.2 / 3 | `https://bookkeeper.windts.com`（dex 无 `:8443`、无 `10.0.2.2`）；账号模块有 | **已跟踪**（`shared/agent-sync`；`master` 未含） | 曾交付测试者并尝试注册失败（`Unable to parse TLS packet header`）；**手机文件哈希未验证**；构建参数=默认 release（见 §4.1） |
| 站点分发版 | `dist/bookkeeper-0.1.2.apk` | 3,010,332 | 2026-09-27 17:22:05 | `AE43B417E76787A5298B3D0CDA7BECE7DF3F4C554114F18DEB6702DBCC8B4C8D` | 0.1.2 / 3 | **无 backend URL；无账号模块**（早于账号功能） | 未跟踪 | 站点分发文件（`dist/apk-sha256.txt` 记录构建命令）；**不能用于注册/登录测试** |
| 0.1.1 历史包 | `dist/bookkeeper-0.1.1.apk` | 2,992,592 | 2026-09-19 08:54:52 | `8BD0E5AA3C2570FD29F96FA7D624494D86AE487D1608A8557E0F4AF214DBBE19` | 0.1.1 / 2 | 不适用（早于账号功能） | 未跟踪 | 历史版本 |
| 0.1.0 历史包 | `dist/bookkeeper-0.1.0.apk` | 2,898,244 | 2026-09-13 01:30:27 | `53979D98A6C1551919C9EF14546C21997C20F97A7CFAA1E45C80D3391E222E13` | 0.1.0 / 1 | 不适用 | 未跟踪 | 历史版本 |
| Debug 包 | `android/app/build/outputs/apk/debug/app-debug.apk` | 4,007,366 | 2026-10-15 11:29:41 | `4AA3393C275B9774566CFDA1B25B7DE523D683BFE40B9B2E14923944D41DCB24` | 0.1.2 / 3 | 含 `10.0.2.2`（debug 配置） | 未跟踪 | 调试构建产物 |

### 4.1 构建记录与可追溯性（2026-10-17 补充）

| APK | 构建时间（文件 mtime） | 构建命令 / 参数与证据 | 源码树对应 | 构建日志 |
|---|---|---|---|---|
| C3A291（8443 测试包） | 2026-10-17 10:02:15 | `gw.ps1 :app:assembleRelease`；`ORG_GRADLE_PROJECT_backendBaseUrl=https://bookkeeper.windts.com:8443`；JDK17 / `--no-daemon --max-workers=2`（证据：构建会话输出，**未归档**） | 构建时分支尖 `9cb1e38`；`android/` 与 `master@1656049` 相同（`5e725d1..HEAD` 的 android 变更仅来自 `c8de7b8`） | 未归档 |
| F3B7（真机测试包） | 2026-10-16 10:24:14 | 默认 release（无 `backendBaseUrl` 覆盖；dex 无 `:8443`/无 `10.0.2.2` 与该口径一致） | 构建发生在 `c8de7b8` 提交前约 90 秒，工作树已含其 `build.gradle.kts` 变更（release 默认 https）：与 `c8de7b8` 的 android 树一致，亦与 `master@1656049` 相同 | 未归档 |
| AE43（站点分发版） | 2026-09-27 17:22:05 | `cd android && ./gradlew :app:clean :app:assembleRelease --no-build-cache`（记录于 `dist/apk-sha256.txt`，默认 `aiMode=user_key`） | 0.1.2 Release 提交（`4c59965`/`0c61f10` 前后）；不含账号模块 | 见 `evidence/android-0.1.2/*.log`（0.1.2 期构建/测试日志） |

说明：
- 三个 APK 均为「同名 0.1.2 / versionCode 3」，但内容不同；区分以 SHA-256 与 dex 内 `BACKEND_BASE_URL` 为准。
- APK 非位级可复现（包含构建时间戳）；上述 SHA-256 用于标识**具体文件**。
- `dist/` 不在 DSH 的 `sparse-checkout=docs` 范围内：读取归档 APK 请使用 `git show <commit>:dist/…` 或经 Owner 批准调整 sparse（只读）。

## 5. 真机测试记录（截至本快照）

| 项目 | 内容 |
|---|---|
| 已知尝试 | 0.1.2（`F3B7F60F…78FE`）安装于测试者手机，注册失败，页面显示 `Unable to parse TLS packet header` |
| 证据来源 | Owner/测试者转述 + Codex 诊断报告（`docs/reports/codex/BOOKKEEPER-ANDROID-REGISTER-TLS-DIAGNOSIS.md`） |
| 缺失信息 | 测试设备型号、Android 版本、失败时间、网络类型、完整堆栈、手机端文件与哈希一致性核验 |
| 其他 APK | `C3A291`（8443）无安装/运行记录；站点版 `AE43` 不含账号模块，不适用于注册登录测试 |

## 6. 已证实事实 / 推测 / 未知（含来源）

| # | 陈述 | 来源/状态 |
|---|---|---|
| 1 | 最新已知 master 为 `165604906a17317e4311c5c8b25623e7f718a83c` | Codex 实测（本地 origin/master 一致） |
| 2 | VM 后端仍对应旧基线 `5e725d1`，尚未部署最新 master 的服务端改动 | DSH 文件比对/Owner 同步；Codex 未直连验证 |
| 3 | 真机诊断包 `F3B7F60F…78FE` 曾出现 `Unable to parse TLS packet header`；该 APK 未入 `master`，现已归档至 `shared/agent-sync`（`dist/bookkeeper-0.1.2-443-device-test.apk`）；手机文件与哈希一致性仍无法独立确认 | Owner 转述 + Codex 文件实测（本机磁盘 + 共享分支归档） |
| 4 | 仓库中的 8443 测试 APK `C3A291DE…9A50A1` 已入库并推送；无充分证据证明已真机安装运行 | Codex 实测（git blob/推送/无设备记录） |
| 5 | 站点分发包 `AE43B417…` 不含账号模块，不能作为注册登录测试包 | Codex 实测（dex 无 auth/register、无 AccountDependencies） |
| 6 | 公网 443 与 8443 的探测请求均已通过后端日志证实能到达同一个 FastAPI 实例 | 来源：DSH 报告/Owner 同步；**具体日志行证据待 DSH 附入共享文档**（Codex 本机无法验证） |
| 7 | TLS 根因尚未确定；“短 ClientHello 被中间设备注入明文 HTTP 响应”仍只是待验证假设 | 既有 8443 报告（Codex）；本阶段不重新调查 |
| 8 | `BLOCKED.md`、`PROGRESS.md` 与后端状态文档尚需按真实真机测试历史做一致性核对 | Codex 实测（文档仍表述“本机无真机/真机联调未完成”，未记录 10 月真机失败尝试） |

## 7. 状态文档一致性待办（不在本分支自动修改主文档）

- `docs/notes/BLOCKED.md`：仍写“本机无真机（仅雷电模拟器）”，未记录 10 月真机失败尝试与账号功能测试状态。
- `docs/reports/codex/BACKEND-V1.2-STATUS.md`：仍写“Android 真机端到端联调未完成”——结论仍成立（无成功记录），但需区分“未尝试”与“尝试失败”。
- `PROGRESS.md`：未记录 8443/TLS/注册失败事件（该事件记录在新诊断报告中）。

## 8. 待 DSH 核实 / 迁移事项

1. VM 运行态三重证据：服务信息、PID/启动时间、运行目录文件哈希（与 `5e725d1`、`1656049` 对比）。
2. 443/8443 → FastAPI 的后端日志证据行（时间窗、请求、状态码）并附入本共享分支。
3. ~~`dsh/git-workflow-status` 的 4 个独立提交迁移决定~~ **（已处置，2026-10-17）**：经审计，四个提交均为同一文件 `docs/GIT-WORKFLOW-STATUS.md` 的迭代（228→267→291→341 行）；其中仍有效的决策已整合入 `AGENT-COLLABORATION.md` §9，**历史保留在旧分支、未合并**（详见 §3.1）。
4. ~~`dsh/git-workflow-smoke-test` 临时分支的归档/删除决定~~ **（已决定，2026-10-17）**：Owner 决定**保留归档**——不删除、不合并、不改名、不重写历史；定位为历史冒烟测试分支，不再作为日常工作分支（详见 §3.1.1）。
5. DSH 读取 `dist/` 内 APK 的方式说明（`git show` 或调整 sparse 范围）。

## 9. 下一步建议（供 Owner 决策）

- 指定 VM 的目标部署基线（最新 master 含 `server/` 变更，是否部署需另行评估与授权）。
- 指定状态文档更新负责人（BLOCKED/PROGRESS/后端状态），把真实真机测试历史与 APK 谱系写入正式记录。
- 由 DSH 在 `dsh/work` 与 `shared/agent-sync` 发布 VM 运行态与日志证据。
- 后续常规任务：Codex 在 `codex/work`，DSH 在 `dsh/work`；共享内容发布到 `shared/agent-sync` 并按 `SYNC-LOG.md` 确认读取。

