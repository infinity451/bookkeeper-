# 项目状态与环境对应表（第一轮同步）

| 字段 | 值 |
|---|---|
| 文档路径 | `docs/shared/PROJECT-STATUS-AND-ENV-MAP.md` |
| 文档版本 | v1.10（2026-10-19 账号 API 文档准确性核查与修正：expires_in/Retry-After/证据来源/Bearer 声明） |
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
| VM BookkeeperAPI 运行代码 | **旧基线 `5e725d1`（已由 DSH 逐文件哈希盘点证实）**：运行目录 64 个受控文件与 `5e725d1:server/` **100% 一致**，与 `1656049` 一致的文件数为 **0**；最新基线的 11 项 `server/` 改动**全部未部署**（详见 §1.1） | DSH 实测（`git hash-object` 逐文件比对，2026-10-17） |
| 代码等价性说明 | `ecb692c → 5e725d1` 仅 5 个 `docs/` 文件差异（+988 行） | Codex 仓库 diff 实测：代码层面等价，差异为文档 |
| 最新 master 的未部署改动 | `5e725d1 → 1656049` 含 `server/` 11 文件（+378，可信代理/限流/配置）与 `deploy/` Caddy 配置等 | Codex 仓库 diff 实测；是否/何时部署需 Owner 决策 |
| 站点分发 APK | Android 0.1.2（`AE43B417…`，3,010,332 字节） | `dist/apk-sha256.txt` 台账记录；**不含账号模块**（见 §4） |

### 1.1 VM 运行代码逐文件盘点（2026-10-17，DSH 实测）

**服务与进程证据**

| 项 | 值 |
|---|---|
| 服务名 / 状态 / 启动类型 | `BookkeeperAPI` / **Running** / Automatic |
| 进程 PID / 启动时间 | **12872** / `2026-10-15 14:30:55`（父 PID 8656） |
| 监听 | `0.0.0.0:8001` |
| 运行账户 | `NT Authority\LocalService` |
| ImagePath | `D:\nssm-installer\nssm-2.24\win64\nssm.exe` |
| Application | `D:\bookkeeper-backend\.venv\Scripts\python.exe` |
| AppParameters | `-m uvicorn app.main:app --host 0.0.0.0 --port 8001` |
| AppDirectory（实际工作目录） | `D:\bookkeeper-backend\server` |
| AppStdout | `D:\bookkeeper-backend\logs\service-stdout.log` |
| 进程 CommandLine | **不可读**（LocalService 权限限制；以上参数取自 NSSM 注册表配置） |

**逐文件哈希盘点方法**：对运行目录每个文件用 `git hash-object` 计算 Git blob 指纹（纯本地计算），分别与 `5e725d1:server/*`、`1656049:server/*` 的 blob 比对。

| 分类 | 文件数 | 说明 |
|---|---|---|
| 运行目录文件总数（排除 `__pycache__`/`.venv`/`*.pyc`） | **71** | — |
| **与旧基线 `5e725d1` 完全一致（A 类）** | **64** | 即 `5e725d1:server/` 的全部 64 个文件，逐一指纹相同 |
| **仅与最新基线 `1656049` 一致（B 类，已升级）** | **0** | 无任何文件升级到最新基线 |
| 两边都不一致/无法判定（C 类） | **7** | 均为**本就不入版本控制的运行时文件**：`.env`（生产配置）、`.pytest_cache/` 下 5 个、`logs/backend.log` |

**完整性核验**

| 检查 | 结果 |
|---|---|
| `5e725d1:server/` 文件数 | 64 |
| `1656049:server/` 文件数 | 66 |
| 运行目录受控文件数 | 64 |
| `5e725d1` 有而运行目录缺失的文件 | **无** ⇒ 完整覆盖旧基线 |
| 运行目录有而两基线均无的文件 | **无**（无额外/未跟踪业务文件） |
| `1656049` 有而运行目录缺失的文件 | **2 个**：`server/app/core/client_ip.py`、`server/tests/test_client_ip.py` |

**关键文件指纹三方对照**

| 文件 | `5e725d1` blob | `1656049` blob | 运行目录 blob | 判定 |
|---|---|---|---|---|
| `server/app/core/config.py` | `0b409202f9f4` | `089810d186fc` | **`0b409202f9f4`** | 等于旧基线 |
| `server/app/core/rate_limit.py` | `53f1fa61b6f8` | `0a0374785e3b` | **`53f1fa61b6f8`** | 等于旧基线 |
| `server/app/api/v1/auth.py` | `3ec38c39b603` | `bdf118f4ec45` | **`3ec38c39b603`** | 等于旧基线 |
| `server/app/core/client_ip.py` | （不存在） | `ed1c593dc705` | **（运行目录无此文件）** | 未部署 |

**结论**：VM 运行的后端代码 = **`5e725d1` 的 `server/` 完整快照**，无任何文件升级至 `1656049`。`1656049` 相对 `5e725d1` 的 11 项 `server/` 变更（9 修改 + 2 新增）**全部未部署**。

> 方法说明：按需只读取所需 tree/commit 对象，**未扩大 sparse-checkout**，**未把仓库 HEAD 当作运行版本**。

**磁盘文件 = 运行中代码 的补强验证（2026-10-17）**

原理：Python 在首次 `import` 时加载模块；若磁盘文件在进程启动后被修改，运行中的进程仍执行旧代码。

| 项 | 值 |
|---|---|
| 进程启动时间（PID 12872） | `2026-10-15 14:30:55` |
| 参与比对文件数（排除 `__pycache__`/`.venv`/`.pyc`/`.pytest_cache`/`logs`） | 65 |
| `mtime <= 启动时间`（安全，磁盘即运行代码） | **65（全部）** |
| `mtime > 启动时间`（可疑） | **0** |

⇒ **磁盘内容即进程启动时加载的内容**，无"磁盘已改、进程仍跑旧码"的错配风险。

佐证：`service-stderr.log` 中当前进程的启动记录为 `Started server process [12872]` + `backend started … 2026-10-15 14:30:57` + `Uvicorn running on http://0.0.0.0:8001`，此后无任何重启记录；`backend.log` 末条亦为该启动行。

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

### 4.2 F3B7 归档文件核验与 sparse 环境读取方式（2026-10-17，DSH 实测）

**在 `sparse-checkout=docs` 环境下读取 `dist/` 归档文件的标准做法**（不扩大稀疏范围、不下载多余对象）：

```powershell
# 1) 定位 blob（仅需 tree 对象，不下载文件内容）
git rev-parse <commit>:dist/bookkeeper-0.1.2-443-device-test.apk
# 2) 探测对象是否已缓存（不触发下载）
git cat-file -e <commit>:dist/bookkeeper-0.1.2-443-device-test.apk
# 3) 取大小
git cat-file -s <commit>:dist/bookkeeper-0.1.2-443-device-test.apk
# 4) 提取二进制：必须用 cmd 字节级重定向（PowerShell 的 > 会破坏二进制）
cmd /c "git cat-file blob <blob-hash> > <临时文件>"
# 5) 计算哈希后立即删除临时文件
```

**核验结果**

| 项 | 值 |
|---|---|
| 目标 commit | `9c65cdac8323b5e2c315d879f07a4e8db2e14046` |
| 路径 | `dist/bookkeeper-0.1.2-443-device-test.apk` |
| blob hash | `9b362e2a45a55db7fe3f8128a8d02b243554903b` |
| blob 大小 | **3,038,088 B** ✅ 与记载一致 |
| 提取后实测 SHA-256 | **`F3B7F60F4B68F9BB55055F8D1DBEF806A49EE8F9B3E1FB29DB65C1082CF478FE`** |
| 前缀 `F3B7F60F` / 后缀 `78FE` | ✅ 均符合 |
| 与文档记载是否完全一致 | ✅ 是 |
| 文件头 4 字节 | `50 4B 03 04`（`PK\x03\x04`）⇒ 合法 APK |
| 对象缓存状态 | 已缓存，本次读取**零网络下载** |

**⚠️ 该核验的效力边界（重要）**

- 归档哈希**只能证明**：commit `9c65cdac` 中该路径的文件就是这个 SHA-256 —— 即**归档文件身份已固定、可追溯**。
- **不能证明**：此前测试手机上安装的 APK 与该文件哈希相同（**手机端从未做过哈希核验**，见 §5 缺失信息）。
- **不得**因此把 `C3A291`（8443 测试包）的真机安装/运行状态改为"已完成"——它至今**无任何真机安装或运行证据**。
- 三个 APK（`C3A291` / `F3B7` / `AE43`）内容不同，区分以 SHA-256 与 dex 内 `BACKEND_BASE_URL` 为准（见 §4.1）。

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
| 9 | **VM 运行的后端代码 = `5e725d1` 的 `server/` 完整快照**：64 个受控文件逐一 blob 指纹与旧基线相同，与 `1656049` 一致的文件数为 0；`1656049` 的 11 项 `server/` 变更（含新增 `client_ip.py`）全部未部署 | **DSH 实测**（`git hash-object` 逐文件比对，2026-10-17，见 §1.1） |
| 10 | **443 / 8443 / 直连 8001 的后端日志证据行已完整保留**（7 条 `chainprobe` 记录，状态码/HTTP 版本/来源全部与原报告一致）；日志**无时间戳**，最后写入 `2026-10-17 11:50:48` | **DSH 实测**（`service-stdout.log` 182 行，见 §6.1） |
| 11 | F3B7 归档文件身份已固定（`9b362e2a` / 3,038,088 B / `F3B7F60F…78FE`），但**手机端安装的 APK 哈希仍未核验** | DSH 实测 + 手机端缺证（见 §4.2） |

### 6.1 后端日志证据行（2026-10-17 实测，供 TLS 调查引用）

来源：`D:\bookkeeper-backend\logs\service-stdout.log`（NSSM 捕获 uvicorn stdout；182 行 / 13,934 B / **无时间戳** / 最后写入 `2026-10-17 11:50:48`）

| 标记 | 来源 IP:端口 | 方法 / 路径 | HTTP | 状态码 | 原报告发起时间 |
|---|---|---|---|---|---|
| `443get` | `192.168.5.254:49872` | `GET /api/v1/auth/login?chainprobe=443get` | 1.0 | **405** | 2026-10-17 11:12:56.971 |
| `8443get` | `192.168.5.254:49888` | `GET /api/v1/auth/login?chainprobe=8443get` | 1.0 | **405** | 2026-10-17 11:12:58.099 |
| `443post` | `192.168.5.254:52872` | `POST /api/v1/auth/login?chainprobe=443post` | 1.0 | **422** | 2026-10-17 11:12:59.088 |
| `8443post` | `192.168.5.254:52886` | `POST /api/v1/auth/login?chainprobe=8443post` | 1.0 | **422** | 2026-10-17 11:13:00.437 |
| `direct8001`（对照） | **`127.0.0.1:65077`** | `POST /api/v1/auth/login?chainprobe=direct8001` | **1.1** | **422** | 直连对照 |
| `numcerts443` | `192.168.5.254:38326` | `GET /api/v1/auth/login?chainprobe=numcerts443` | 1.0 | **405** | （证书链探测轮） |
| `numcerts8443` | `192.168.5.254:38328` | `GET /api/v1/auth/login?chainprobe=numcerts8443` | 1.0 | **405** | （证书链探测轮） |

**核对结论**：7/7 条记录的状态码、HTTP 版本、来源 IP 与既有报告**完全一致**；日志原件存活、未被重造。

**判读规则（防止误读，强制）**

| 状态码 | 含义 | **不可**推得的结论 |
|---|---|---|
| **405** | Method Not Allowed —— GET 打到仅支持 POST 的登录路由 | ❌ 不是登录成功，❌ 不代表路由缺失（缺路由会是 404） |
| **422** | Unprocessable Entity —— POST 空 body，Pydantic 字段校验失败 | ❌ 不是登录成功，❌ 不代表凭据校验通过，❌ 不代表账号存在 |

⇒ 这两类状态码证明的是「**请求已到达后端并被正确处理/拒绝**」；它们**与 Android 真机注册失败（TLS 层）属于不同层面**，不可互相印证。

**时间边界事实**：日志最后写入 `11:50:48`，距本轮核查（`15:13`）约 **3.38 小时无任何新请求**到达 FastAPI —— 该时段内不存在可归因于 Android 真机的后端请求记录。

**`service-stderr.log` 中的一条待查线索（仅记录，本轮不分析）**

| 项 | 值 |
|---|---|
| 文件 | `D:\bookkeeper-backend\logs\service-stderr.log`（39 行 / 2,437 B / 最后写入 `2026-10-17 11:34:40`） |
| 唯一异常行 | `WARNING:  Invalid HTTP request received.`（位于文件最后一行，紧接当前进程的 `Uvicorn running on http://0.0.0.0:8001` 之后） |
| 含义 | uvicorn 收到**无法解析为合法 HTTP 请求**的数据时输出的警告 |

**⚠️ 效力边界（必须遵守）**

1. 该警告**无时间戳**，只能确定其写入不晚于 `11:34:40`。
2. **不能**据此认定它来自 Android 真机 —— DSH 在 2026-10-17 的核对中曾做过一次 `https://127.0.0.1:8001`（TLS 打纯 HTTP 端口）的对照测试，该测试会向 8001 发送 TLS ClientHello，**最可能正是该警告的来源**。
3. 本条**仅作为背景线索登记**，不构成任何 TLS 根因结论；后续调查须重新取证，不得引用为 Android 侧证据。

### 6.2 TLS Test A（F3B7 / 443）实机测试结果（2026-10-17）

> 完整取证报告：`docs/reports/dsh/BOOKKEEPER-TLS-TEST-A-T0T1-EVIDENCE.md`。本节仅为摘要，判读以该报告为准。

| 项 | 结果 |
|---|---|
| 测试窗口 | 2026-10-17 **16:10–16:20（UTC+8）**，Owner 指定 |
| 执行次数 | **1 次**（未重试；未执行 Test B / 8443） |
| 手机端结果 | **失败**，页面原文 **`Unable to parse TLS packet header`** |
| T0 / T1 采集时刻 | `16:08:00.264` / `16:12:07.733`（服务器时钟） |
| 服务状态 | Running，PID **12872**，ProcStart `2026-10-15 14:30:55`——**窗口内未重启** |
| `stdout` | 13,934 B / 182 行，T0 = T1，SHA-256 `1937229e2b97f1d0eceb44fa9f9abb6063a23f4a25f7d5144ddf724c00bf04e3` **未变** |
| `stderr` | 2,437 B / 39 行，T0 = T1，SHA-256 `490e786d392f09ee05caccf0af900ffc76d46c69bdf0346ae784e4c0d6de89bf` **未变** |
| 日志增量 | **0 行**；新增 `auth/register` **0 条**、`chainprobe` **0 条**（无探测污染） |
| `logs/` 目录窗口内被写入文件数 | **0**（7 个文件 mtime 全未变） |
| **APK 身份** | **未验证**（未做手机端哈希核验） |

**判读（方案 v2 §9 场景 A-1）**

| 能支持 | 不能支持 |
|---|---|
| 该设备/环境**复现同一 TLS 记录层症状** | ❌ 失败发生在哪一层（手机侧 / 网络路径 / nginx TLS） |
| 该次尝试**未产生到达 FastAPI 的 HTTP 请求** | ❌ 请求是否到达外部 nginx（其日志不可达） |
| 服务未重启、日志无探测污染、增量可信 | ❌ 注入设备身份、Android 握手分段行为、运行包确为 F3B7 |

> ⚠️ **红线**:"日志无新增"**只证明 HTTP 请求未到达 FastAPI**，**不能单独作为根因结论**；它不能区分"未发出"与"发出但中途失败"。
> ⚠️ `stderr` 中既有的 `WARNING: Invalid HTTP request received.`（写入于 `11:34:40` 前，早于 T0）**不是**本次证据；`stdout` 中的 `chainprobe` 记录同理（写入于 `11:50:48` 前）。

**关键缺口**：外部 nginx 的 access/error log **不可达**——无法区分"未到达 nginx"与"到达 nginx 但 TLS 失败"。这是当前唯一能同时解释两种可能性的观测盲区。

## 7. 状态文档一致性待办（不在本分支自动修改主文档）

- `docs/notes/BLOCKED.md`：仍写“本机无真机（仅雷电模拟器）”，未记录 10 月真机失败尝试与账号功能测试状态。
- `docs/reports/codex/BACKEND-V1.2-STATUS.md`：仍写“Android 真机端到端联调未完成”——结论仍成立（无成功记录），但需区分“未尝试”与“尝试失败”。
- `PROGRESS.md`：未记录 8443/TLS/注册失败事件（该事件记录在新诊断报告中）。

## 8. 待 DSH 核实 / 迁移事项

1. ~~VM 运行态三重证据：服务信息、PID/启动时间、运行目录文件哈希~~ **（已收口，2026-10-17）**：服务 `BookkeeperAPI`/Running/PID 12872/启动 `2026-10-15 14:30:55`；运行目录 64 个受控文件与 `5e725d1` 100% 一致、与 `1656049` 一致数为 0（详见 §1.1）。
2. ~~443/8443 → FastAPI 的后端日志证据行并附入本共享分支~~ **（已收口，2026-10-17）**：7 条 `chainprobe` 记录已逐行附入 §6.1，状态码/HTTP 版本/来源与原报告完全一致；日志无时间戳，最后写入 `11:50:48`。
3. ~~`dsh/git-workflow-status` 的 4 个独立提交迁移决定~~ **（已处置，2026-10-17）**：经审计，四个提交均为同一文件 `docs/GIT-WORKFLOW-STATUS.md` 的迭代（228→267→291→341 行）；其中仍有效的决策已整合入 `AGENT-COLLABORATION.md` §9，**历史保留在旧分支、未合并**（详见 §3.1）。
4. ~~`dsh/git-workflow-smoke-test` 临时分支的归档/删除决定~~ **（已决定，2026-10-17）**：Owner 决定**保留归档**——不删除、不合并、不改名、不重写历史；定位为历史冒烟测试分支，不再作为日常工作分支（详见 §3.1.1）。
5. ~~DSH 读取 `dist/` 内 APK 的方式说明~~ **（已收口，2026-10-17）**：标准做法已写入 §4.2（`rev-parse` 定位 → `cat-file -e` 探测缓存 → `cmd /c cat-file blob >` 提取二进制）；**无需调整 sparse 范围**，实测零下载完成核验。

## 9. 下一步建议（供 Owner 决策）

- 指定 VM 的目标部署基线（最新 master 含 `server/` 变更，是否部署需另行评估与授权）。
- 指定状态文档更新负责人（BLOCKED/PROGRESS/后端状态），把真实真机测试历史与 APK 谱系写入正式记录。
- 由 DSH 在 `dsh/work` 与 `shared/agent-sync` 发布 VM 运行态与日志证据。
- 后续常规任务：Codex 在 `codex/work`，DSH 在 `dsh/work`；共享内容发布到 `shared/agent-sync` 并按 `SYNC-LOG.md` 确认读取。

## 10. 协作规范操作流程的歧义记录（仅记录，不扩大本轮范围）

| # | 歧义点 | 现象 | 本轮/既往处理 | 建议（待 Owner 决定） |
|---|---|---|---|---|
| 1 | `SYNC-LOG.md` 的 `ANNOUNCE` 行「目标 commit」字段 | 若文档变更与通告写入**同一提交**，该字段无法自引用自身 hash（提交 hash 在提交完成后才产生） | 2026-10-17 首次遇到时写成「见下条提交」并追加 `NOTE` 补正；此后 DSH 改为**两步提交**（先提交内容并记下 hash → 再提交通告引用该 hash）规避 | 建议在 `AGENT-COLLABORATION.md` §4 第 4 步明确写出「发布分两次提交」，避免后续再踩 |

> 本轮**仅记录**该歧义，未修改协作规范正文，未扩大工作范围。

## 11. 运维异常台账（与 TLS 调查**无关**，独立记录）

### 11.1 8000 端口失去监听（2026-10-17 发现）

| 项 | 值 |
|---|---|
| ~~现象~~ **（已证伪，见下方复测更正）** | ~~`Get-NetTCPConnection -State Listen -LocalPort 8000` 返回**无监听**~~ → **实际复测仍正常监听** |
| 历史状态 | 此前由 `python -m http.server 8000`（PID 16468）监听；该进程为**孤儿进程**（父 PID 6492 已退出），**无服务注册、无自启动**，属人工前台启动残留 |
| 影响面 | 静态站点 `C:\bookkeeper-site` 对外不可用（443/8443 页面会 502）；**不影响** `BookkeeperAPI`（8001） |
| 与 TLS Test A 的关系 | **无关**。Test A 的 API 走 8001，且测试窗口内 8000 已无监听。**不得**将其作为 Test A 证据或判读依据 |
| 可观测性 | `python -m http.server` 默认**不写访问日志到文件** ⇒ 无法从文件侧核验 8000 的历史访问 |
| 本轮处置 | **未做任何修复**——未启动 `http.server`、未注册服务、未改防火墙或配置。按 Owner 指示后续单独决定 |
| 待决事项 | 静态站是否恢复、以何种方式恢复（手工前台 / 计划任务 / 服务化）、是否需要访问日志 |

#### 2026-10-17 17:20 复测更正（原「失去监听」判断已被证伪）

| 项 | 复测结果 |
|---|---|
| 8000 监听状态 | **正常监听**（`0.0.0.0:8000` + `[::]:8000`，`netstat -ano` 交叉验证） |
| 进程 | `python -m http.server 8000`，PID **16468**，启动 `2026-10-14 23:47:15` |
| 进程性质 | **仍为孤儿进程**（父 PID 6492 已不存在）；**无服务注册、无自启动** |
| 响应验证 | `GET http://127.0.0.1:8000/` → **HTTP 200**，26,451 B |
| 采样可靠性 | 连续 3 次独立采样 + netstat 交叉验证，结果一致 |
| 原判断处置 | 2026-10-17 16:29 记录的「无监听」**不再成立**，视为单次观测误差 |

> **更正结论**：8000 端口**一直在正常监听**，此前「失去监听」的记录有误。
> **仍成立部分**：该进程确为**孤儿进程**、**无服务注册、无自启动**，重启 VM 或结束进程后不会自动恢复。
> **本轮未做任何修复**：未启动服务、未注册服务、未改配置、未重启。

## 12. 网站部署快照基线（2026-10-17）

> **来源基线**：`dsh/work` 分支 `website/` 目录，提交 **`175e81c06a30bc48cab19919ff913236c6653497`**
> **共享镜像**：本分支 `website/` 目录（20 个 Git 管理文件，逐文件内容与来源提交一致；APK 仍按 `.gitignore` 不入库）。
> 镜像目的：让 Codex 与 DSH 在同一共享引用上读取网站部署快照；不表示原始开发工程或生产部署。

### 12.1 快照性质（重要区分）

| 项 | 说明 |
|---|---|
| **这是** | **网站部署快照** —— 某一时刻 `C:\bookkeeper-site` 的实际文件集合 |
| **这不是** | 完整的原始开发源码 |
| 为何不是源码 | 该站点在 VM 上**无 Git 版本控制**（无 `.git`）；目录内**不含**构建脚本、源工程配置、依赖清单、发布历史 |
| 价值 | 线上误改/误删时，可**逐字节恢复**到采集时刻 |

### 12.2 快照内容

| 项 | 值 |
|---|---|
| 采集来源 | VM `DESKTOP-7I6UMLR` / `192.168.5.121` 的 `C:\bookkeeper-site` |
| 采集时间 | 2026-10-17 17:21 (+08) |
| 文件总数 | **21**（20 入 Git + 1 个 APK 因 `.gitignore` 未入库） |
| 总大小 | **4.777 MB** |
| 未入 Git 的文件 | `downloads/bookkeeper-latest.apk`（`.gitignore` 第 42 行 `*.apk`） |
| 采集方式 | 只读复制 + 逐文件 SHA-256 校验（20/20 一致） |
| 线上是否改动 | **否**（未增删改任何文件，未重启服务） |

### 12.3 关键文件指纹

| 文件 | 大小(B) | SHA-256 |
|---|---|---|
| `index.html` | 26451 | `CCFE8481FAE9D85C259E0B8EFFB8ACCDE1B7EB1B2EEE8F91ADB2B47E75461791` |
| `downloads/bookkeeper-latest.apk` | 3010332 | `AE43B417E76787A5298B3D0CDA7BECE7DF3F4C554114F18DEB6702DBCC8B4C8D` |
| `versions/changelog.md` | 2479 | `346F1673625277B5268EDDE2B4C307DAC34DD14AAC3E47A5340B46FF38FBCBEC` |
| `assets/logo/bookkeeper-logo.png` | 180582 | `9FA7D0BC0EEB246FC0E6F8D1A3E2F8DEA3641E3003AEFE1A29996FB886682704` |
| `start-server.bat` | 2761 | `C6334D0C06379DC904D67D44B19E5C7CCC88555B03A69ADC00659839A51F3AAF` |
| `config/server-config.bat` | 843 | `5662468BD869B1E87C66B7297BFA35E5A140FF055A6D2CDDE68AE4EC3534D506` |
| `README.md` | 10574 | `8B9F9719727AF218C9802D204564E439D1C664D076F3895599D15DC01FA7DF49` |

### 12.4 目录结构

```
C:\bookkeeper-site
  index.html                       26,451 B
  README.md                        10,574 B
  start-server.bat                  2,761 B
  assets/logo/                      bookkeeper-logo.png(180,582) favicon-64.png(5,897)
  assets/screenshots/               14 张 PNG（ai/budget/home/ledger/profile/report × light|dark）
  config/server-config.bat            843 B  （set PORT=8000）
  downloads/bookkeeper-latest.apk   3,010,332 B  （未入 Git）
  versions/changelog.md             2,479 B
```

### 12.5 APK 恢复边界

| 项 | 值 |
|---|---|
| 是否在 Git | **否**（`.gitignore` 规则 `*.apk`） |
| 独立备份位置 | `D:\project\_site-backup-20261017-172117\downloads\bookkeeper-latest.apk` |
| **只从 Git 恢复的后果** | **缺少该 APK**，站点「下载」按钮将 404 |
| 完整恢复方式 | `website/`（`dsh/work@175e81c`）**+** 上述独立备份的 APK |

### 12.6 恢复方法

```powershell
# 1) 导出 website/ 到临时目录
git -C D:\git-work\mini-clone archive 175e81c:website | tar -x -C <临时目录>

# 2) 补回 APK（Git 中不存在）
Copy-Item D:\project\_site-backup-20261017-172117\downloads\bookkeeper-latest.apk <临时目录>\downloads\

# 3) 逐文件 SHA-256 校验，与 website/SNAPSHOT-MANIFEST.md 比对

# 4) 先备份线上目录再覆盖（恢复需 Owner 授权）
Copy-Item C:\bookkeeper-site C:\bookkeeper-site.bak.<时间戳> -Recurse
```

### 12.7 部署环境（仅供恢复参考）

| 项 | 值 |
|---|---|
| 线上目录 | `C:\bookkeeper-site`（ACL：Authenticated Users 可 Modify） |
| 服务方式 | `python -m http.server 8000`，手工前台进程，PID 16468，启动 `2026-10-14 23:47:15` |
| 进程性质 | **孤儿进程**（父 PID 6492 已不存在）；**无服务注册、无自启动** |
| 访问入口 | 域名 `bookkeeper.windts.com`（443，经外部 nginx 转发到 VM 8000） |

## 13. Android TLS 诊断版 · 登录测试 T0–T1 取证（2026-10-17）

> 完整报告：`docs/reports/dsh/BOOKKEEPER-TLS-DIAGTEST-T0T1-EVIDENCE.md`。本节为摘要。

| 项 | 值 |
|---|---|
| 测试窗口 | 2026-10-17 **20:30–20:40（UTC+8）**，Owner 指定 |
| 客户端构建 | **`BK-TLSDIAG-20261017-A`**（`0.1.2-tlsdiag.1` / versionCode 4） |
| 目标 | `POST https://bookkeeper.windts.com/api/v1/auth/login` |
| 客户端结果 | **FAILURE** — `javax.net.ssl.SSLException` / `Unable to parse TLS packet header`，堆栈指向 **TLS 握手路径，未获得 HTTP 响应** |
| 执行次数 | **1 次**（未重试、未注册） |
| **正式 T0** | **`2026-10-17 20:29:50.894`** |
| **正式 T1** | **`2026-10-17 20:38:12.406`** |
| stdout | 206 行 / 15,780 B / SHA-256 `67df9af6857d9d6a697787a37f2cff132fe0733cea50e2bf6df76dcff9d60e89`，**T0 = T1** |
| stderr | 39 行 / 2,437 B / SHA-256 `490e786d392f09ee05caccf0af900ffc76d46c69bdf0346ae784e4c0d6de89bf`，**T0 = T1** |
| **日志增量** | **0 行 / 0 字节 / SHA-256 未变** |
| 服务 | Running，PID **12872**，启动 `2026-10-15 14:30:55`，**窗口内未重启** |
| 窗口污染 | **无**（`chainprobe` 新增 0） |
| 新增 `auth/login` / `auth/register` / `users/me` | **均 0** |

**结论**：**窗口内 FastAPI 后端未观察到任何 HTTP 请求。**

**⚠️ 证据边界（与结论同等重要）**

| # | 不能断言 | 原因 |
|---|---|---|
| 1 | 请求未到达外部 nginx | nginx 日志不可达；到达 nginx 但 TLS 握手被拒时，FastAPI 同样零记录 |
| 2 | 请求未离开手机 | 手机侧不可观测 |
| 3 | nginx 或中间设备是根因 | 无中间层可见性 |
| 4 | 已确定根因 | 本次仅证明"后端未观察到请求" |

**已排除（不得计入本轮证据）**：此前网站端成功登录记录（第 204–206 行，写入于 `19:12:38`，早于 T0）；`stderr` 既有 `WARNING: Invalid HTTP request received.`（写入于 `11:34:40` 之前）；历史 `chainprobe` 记录；`405` 类方法错误记录。

**待验证假设（三者本机均无法区分）**：A 请求到达 nginx 但 TLS 握手被拒；B 请求未离开手机；C 路径中间设备导致 TLS 记录异常。

**推进所需外部证据**：① 外部 nginx 在 `20:29:50`–`20:38:12` 的 access/error/TLS 日志片段（**优先级最高，只读**）；② 手机侧 `logcat` 完整日志；③ 真正外部网络对 443 的独立验证。

## 14. 账号 API 离线文档数据（2026-10-19）

> **不开放生产 Swagger**：`main.py` 中 `docs_url`/`redoc_url`/`openapi_url` 仍为 `None`（硬编码，无环境判断）。本节为**离线导出**的只读文档数据，不含 Try-it-out 能力。

| 项 | 值 |
|---|---|
| 数据来源 | 生产部署代码 **`5e725d1`** 的 `app.openapi()` 实际生成结果 |
| 生成环境 | VM `D:\bookkeeper-backend\server`（生产运行目录，用生产 `.venv` Python 3.12.10） |
| 生成方式 | 导入 `app.main:app` 并调用 `app.openapi()`，**未启动 uvicorn、未启动第二个服务实例** |
| 生成时间 | **2026-10-19 00:26:36（UTC+08:00）** |
| OpenAPI 版本 / 应用 | `3.1.0` / `bookkeeper-backend` `0.1.0-foundation` |
| **过滤后接口数** | **3**（原 10 路径 / 12 操作） |
| 交付文件① | `docs/api/bookkeeper-account-api.openapi.json`（8108 B / SHA-256 `F77F2F57A0E93B18076D3E492E68A0ABBBF46A0E8FE5E7872AA15B5F256B1826`） |
| 交付文件② | `docs/api/bookkeeper-account-api.md`（8503 B / SHA-256 `C0E450C28AF7594E58A2B580B202DD4B6AD698B80C5B8891B11D78D41EF975A9`） |
| 原始未过滤 JSON | 32,085 B / SHA-256 `FE03C7C9F74862E5623EBE3EC6B2EBD205A255BA1852FC0EC29ADDBC9671BAC8`（**不对外发布**） |

> **⚠️ 哈希口径说明（重要）**：上述两个 SHA-256 对应**工作区 CRLF 版本**（`git checkout` 后落盘的文件）。
> **Git blob 为 LF 版本**，字节数更小、哈希不同，但**内容等价**（仅换行符差异）：
>
> | 文件 | 工作区 CRLF | Git blob LF |
> |---|---|---|
> | JSON | 8,108 B / `F77F2F57…` | 7798 B / `04187C8B…` |
> | MD | 8,503 B / `C0E450C2…` | 8238 B / `005F2EAA…` |
>
> 校验时请按**同一口径**比对：从 Git 取用 `git cat-file -p`（LF）或 checkout 后按工作区（CRLF），两者不可混用。

**保留的 3 个接口**：`POST /api/v1/auth/register`、`POST /api/v1/auth/login`、`GET /api/v1/users/me`

**已裁剪的 7 个路径**：`/api/v1/transactions`、`/api/v1/transactions/{transaction_id}`、`/api/v1/candidates`、`/api/v1/candidates/{candidate_id}`、`/api/v1/import-tasks`、`/api/v1/import-tasks/{task_id}`、`/health`

### 14.1 一致性核验（DSH 实测）

| 接口 | 只读 GET 实测 | 判定 |
|---|---|---|
| `/api/v1/auth/register` | **405 Method Not Allowed** | ✅ 路由存在（仅 POST） |
| `/api/v1/auth/login` | **405 Method Not Allowed** | ✅ 路由存在（仅 POST） |
| `/api/v1/users/me` | **401 `missing_token`** | ✅ 路由存在且要求认证 |

**结论**：**3/3 与生产实际路由一致**。

### 14.2 OpenAPI 与实际行为的三处差异（已在文档中补齐）

| # | 差异 | OpenAPI 声明 | 实测行为 |
|---|---|---|---|
| 1 | `/users/me` 的 `authorization` 参数 | `required: false` | **缺失时 401，实际必需** |
| 2 | 认证方案 | 全部 `security: (none)` | `/users/me` **实际要求 Bearer Token** |
| 3 | 错误码集合 | 仅 `201/200/422` | **另有 `401`/`409`/`429`** |

### 14.3 安全声明

- 两份交付文件经 7 类敏感模式检查（真实密码/真实邮箱域名/postgres 连接串/BK_TOKEN_SECRET/Bearer token/内网 IP/公网 IP），**全部 0 命中**
- **未开放公网 8001**：防火墙入站规则仍仅 `192.168.5.0/24`；**未启用生产 Swagger**；**未修改 docs_url/openapi_url**
- **未修改后端代码/配置、未重启、未部署、未执行任何注册/登录 POST**
- **Try-it-out 风险已规避**：离线 JSON 与 Markdown 均不能发起真实请求；生产 `/docs` 保持 404

### 14.4 准确性核查与修正（2026-10-19，DSH 实测 + 代码核查）

对本节交付的两份文档做了四项准确性修正。**逐项证据如下：**

| # | 修正项 | 原内容 | 修正为 | 证据 |
|---|---|---|---|---|
| 1 | `expires_in` 示例值 | `86400`（**臆测，无依据**） | `"<秒数，见下方说明>"` + 说明块 | `security.py` L61/L63/L71：`expires_in = token_ttl_minutes * 60`，单位为**秒**；但 `BK_TOKEN_TTL_MINUTES` 实际值属运行配置，**未读取** |
| 2 | `Retry-After` 是否设置 | 此前**未确认**（仅在文档中提及 429） | 明确写入：**已设置**，单位秒，计算 `int(window_seconds - elapsed) + 1`，最小 1 | `auth.py` L30 `headers={"Retry-After": str(retry_after)}`；`rate_limit.py` L35–36 |
| 3 | 错误码证据来源 | 未区分，易与实测混淆 | 新增 §6「错误码与证据来源对照」表，逐项标注 OpenAPI 声明/代码核查/历史记录/本轮实测，并明列**本轮未实测项** | 本轮核查 |
| 4 | OpenAPI 的 Bearer 声明 | **缺失**：无 `securitySchemes`，`/users/me` 的 `security=None`，`authorization` 参数 `required=false` | 补充 `BearerAuth`（`type=http, scheme=bearer, bearerFormat=JWT`）；`/users/me` 加 `security:[{BearerAuth:[]}]`；`authorization` 改为 `required=true` | FastAPI 原生生成未声明该 scheme，但实测 `GET /api/v1/users/me` 无 token 返回 `401 missing_token` |

**核查发现的生产代码事实（可作为后续依据）**

- `expires_in` 单位 = **秒**，值 = `BK_TOKEN_TTL_MINUTES × 60`（`app/core/security.py` `create_access_token`）
- 429 响应**确实携带 `Retry-After`**（秒），且**最小值 1**
- 限流的「按代理聚合」限制**由代码注释直接记载**（`rate_limit.py` L5–6），非推测
- `rate_limit.py` 在 `5e725d1` 为**进程内内存**实现（`dict` + `Lock` + `deque`），非外部存储

**仍未确认的值**：`BK_TOKEN_TTL_MINUTES` 的实际数值（属运行环境配置，本轮未读取，文档中不给出固定数字）。
