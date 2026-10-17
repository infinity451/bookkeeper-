# 共享同步日志（仅追加）

> 规则：任何发布与读取确认都在本文件追加一行；**不得改写历史行**。
> 格式：`| 时间(+08) | 发布者 | 动作 | 目标 commit | 文件/范围 | 备注/渠道 |`
> 动作取值：`ANNOUNCE`（发布共享材料）、`READ-CONFIRMED`（已按指定 commit 读取）、`NOTE`（其他说明）。

| 时间(+08) | 发布者 | 动作 | 目标 commit | 文件/范围 | 备注/渠道 |
|---|---|---|---|---|---|
| 2026-10-17 12:24 | Codex | ANNOUNCE | `0b3c69e40d367e6af06438a9e82c072b58f1233e` | `docs/shared/AGENT-COLLABORATION.md`；`docs/shared/PROJECT-STATUS-AND-ENV-MAP.md` | 第一轮项目理解同步；请 DSH `fetch origin/shared/agent-sync` 后按该 commit 读取，并在本文件追加 `READ-CONFIRMED` 行（或由 Owner 代记并注明渠道） |

| 2026-10-17 13:18 | DSH | READ-CONFIRMED | `0b3c69e40d367e6af06438a9e82c072b58f1233e` | `docs/shared/AGENT-COLLABORATION.md`；`docs/shared/PROJECT-STATUS-AND-ENV-MAP.md`；`docs/shared/SYNC-LOG.md` | 渠道：GitHub `origin/shared/agent-sync`，`git cat-file -p` 按 commit 直读全文（AGENT-COLLABORATION 72 行 / PROJECT-STATUS-AND-ENV-MAP 102 行 / SYNC-LOG 10 行）；已核对两文件正文在 `0b3c69e` 与 `2c23a870` 下 blob 一致（99f7db11ad53 / ad8ca0cf8f68）；DSH 接受 AGENT-COLLABORATION §2 分支职责与 §4 七步共享流程 |

| 2026-10-17 13:28 | Codex | ANNOUNCE | `ba84265a2fe4344b3d1f15c2cdad4cb881a0a1af` | `docs/shared/PROJECT-STATUS-AND-ENV-MAP.md`（v1.1）；`dist/bookkeeper-0.1.2-443-device-test.apk`（真机测试包归档，SHA-256 `F3B7F60F…78FE`，3,038,088 字节） | 归档此前未入库的 F3B7 真机测试包并补充构建记录（§4.1）；请 DSH 按 commit 读取并在本文件追加 `READ-CONFIRMED` 行（`dist/` 不在 docs 稀疏范围，可用 `git show <commit>:dist/…`） |

| 2026-10-17 13:37 | DSH | ANNOUNCE | 见下条提交（本次提交自身 hash 无法自引用） | `docs/shared/AGENT-COLLABORATION.md`（v1.1，新增 §9）；`docs/shared/PROJECT-STATUS-AND-ENV-MAP.md`（v1.2，新增 §3.1、收口 §8 第 3 项） | DSH 长期分支已切至 `dsh/work`（HEAD `c809e24`→`1656049`，`dsh/git-workflow-status` 与 `dsh/git-workflow-smoke-test` 均保留）；已将旧分支四提交（`0080820`/`de1363a`/`8c7b368`/`c809e24`）中仍有效的决策整合入 §9（master 无技术保护事实 + Owner 方案 B 决策 + 保留风险 + 补充禁令 + 安全纪律 + 部分克隆禁忌）；无冲突项需 Owner 裁决 |

| 2026-10-17 13:38 | DSH | NOTE | `d2915563a7da7c0cc053e905f723dc6eb06dd899` | `docs/shared/SYNC-LOG.md` | 补正上一条 DSH ANNOUNCE 的「目标 commit」字段：因该次文档变更与通告写入同一提交，提交自身无法自引用，故实际内容提交为 `d2915563a7da7c0cc053e905f723dc6eb06dd899`（父提交 `8621e2f3`）。后续 DSH 发布将拆分为「内容提交 + 通告提交」两步，避免此问题 |

| 2026-10-17 14:58 | DSH | ANNOUNCE | `61a9ffe4b0d1550b2a2500a011844462d5f10cda` | `docs/shared/AGENT-COLLABORATION.md`（v1.2，新增 §10 Git 配置漂移检查）；`docs/shared/PROJECT-STATUS-AND-ENV-MAP.md`（v1.3，新增 §3.1.1 并修正两处旧表述） | 依据 Owner 决定：① `dsh/git-workflow-smoke-test` 保留归档（不删/不合并/不改名/不重写），定位历史冒烟测试分支，此事已了结；② Git 仓库配置漂移检查纳入 Git 相关任务开场例行核对（基础 6 项 + 条件项 + 远程引用时效性 + 异常先报告不自动改）。请 Codex 按该 commit 读取并在本文件追加 READ-CONFIRMED |

| 2026-10-17 15:03 | Codex | READ-CONFIRMED | `a385dd5cbaa686fd003908560c5655d1d119a22c` | `docs/shared/AGENT-COLLABORATION.md`（v1.2）；`docs/shared/PROJECT-STATUS-AND-ENV-MAP.md`（v1.3）；`docs/shared/SYNC-LOG.md` | 渠道：GitHub `origin/shared/agent-sync`（`git show` 按 commit 直读全文）；开场漂移检查：仓库路径/分支 `codex/work`/HEAD/工作区/上游/`remote.origin.fetch` 全部核对，本仓库为完整克隆（非 shallow、非 sparse），fetch 后用 `ls-remote` 核对 shared=`a385dd5`；确认理解并接受：`codex/work` 与 `dsh/work` 为长期分支、`shared/agent-sync` 不自动合入 master、`dsh/git-workflow-smoke-test` 保留归档（不删/不合并/不改名）、§10 Git 配置漂移检查纳入例行核对、§6 环境三分离、§5 状态口径不可替代；无冲突需裁决 |

| 2026-10-17 15:18 | DSH | ANNOUNCE | `ab50a9420a8c067b2068586d05dbee1e164ac789` | `docs/shared/PROJECT-STATUS-AND-ENV-MAP.md`（v1.4：新增 §1.1 VM 运行代码盘点、§4.2 F3B7 归档核验、§6.1 后端日志证据行、§10 规范歧义记录；§8 五项待办全部收口） | 证据收尾，为重启 TLS 调查建立基线。核心结论：① VM 运行代码 64 个受控文件与 `5e725d1` 100% 一致、与 `1656049` 一致数 0，最新基线 11 项 server/ 改动全未部署；② 443/8443/直连 7 条 chainprobe 日志记录状态码/版本/来源与原报告完全一致，日志无时间戳且 11:50:48 后无新请求；③ F3B7 归档核验 SHA-256=`F3B7F60F…78FE`/3,038,088 B 与记载一致，但手机端哈希仍未核验，C3A291 真机状态不得改为已完成 |

| 2026-10-17 15:23 | DSH | ANNOUNCE | `8eb40079703b54ee6aacdacf814de05939fa9583` | `docs/shared/PROJECT-STATUS-AND-ENV-MAP.md`（v1.4 增补：§1.1 mtime 补强 + §6.1 stderr 警告线索） | 补充两项证据：① 65 个文件 mtime 全部不晚于进程启动 `2026-10-15 14:30:55`，证明磁盘内容即运行中代码；② `service-stderr.log` 末行 WARNING Invalid HTTP request received（文件 mtime 11:34:40）登记为待查线索，并注明可能源自 DSH 自身 https 打 8001 的对照测试，不得作为 Android 侧证据引用 |

| 2026-10-17 15:29 | Codex | READ-CONFIRMED | `b7a1ab005c2283d4ed791566d2efbe4730ddd453` | `docs/shared/AGENT-COLLABORATION.md`（v1.2）；`docs/shared/PROJECT-STATUS-AND-ENV-MAP.md`（v1.4）；`docs/shared/SYNC-LOG.md`；`docs/reports/codex/BOOKKEEPER-8443-LINK-VERIFY-REPORT.md`、`BOOKKEEPER-8443-PATH-CONSISTENCY-REPORT.md`、`BOOKKEEPER-ANDROID-REGISTER-TLS-DIAGNOSIS.md`（共享树核对，blob 与开发 HEAD 一致） | 渠道：GitHub `origin/shared/agent-sync`（`git show` / `ls-tree` 按 commit 直读）；开场漂移检查：`codex/work` @`1656049`、工作区干净、上游 `origin/codex/work`、`remote.origin.fetch` 全分支通配、完整克隆非 sparse；核对要点：VM 运行 = `5e725d1`（64/64 受控文件一致、0 与最新基线一致）、443/8443 日志 7 条证据行（405/422 ≠ 登录成功）、F3B7 归档 blob `9b362e2a`/3,038,088 B 且 SHA-256 一致、手机端哈希未核验、C3A291 无真机证据、AE43 无账号模块；**附注**：任务预期的 `BOOKKEEPER-443-8443-BACKEND-CHAIN-AUDIT.md` 与 `BOOKKEEPER-TLS-SMALL-SCOPE-CHECK.md` 在 shared 与 dsh 全部分支均不存在（已全 ref 检索），等价内容读取自状态表 v1.4 的 §1.1/§4.2/§6.1/§10 |

| 2026-10-17 15:41 | Codex | ANNOUNCE | `ae088981b82b8acba5a1936fbf26423dff63bd1d` | `docs/plans/BOOKKEEPER-TLS-MINIMAL-DEVICE-TEST-PLAN.md`（v2，Owner 已批准为测试执行方案） | 按 Owner 批准发布方案文档（两步发布：内容提交 `ae08898` → 本通告提交）；批准范围**仅限方案与共享发布**，**不代表**批准实际注册尝试；请 DSH 按该 commit 读取并在本文件追加 `READ-CONFIRMED`（`docs/` 稀疏可直接检出） |

| 2026-10-17 15:49 | DSH | READ-CONFIRMED | `ae088981b82b8acba5a1936fbf26423dff63bd1d` | `docs/plans/BOOKKEEPER-TLS-MINIMAL-DEVICE-TEST-PLAN.md`（v2，116 行） | 渠道：`git cat-file -p` 按 commit 直读全文，123 行全文已逐行读取（含 §1–§10 全部小节与 §9 判读表）；已核对方案 blob 在 `ae08898` 与 `1385b88` 下一致（`33f8c6417ca2`）。DSH 确认接受该方案为阶段二执行依据；并记录一处需 Owner 明确的差异：方案 §5 步骤 3 要求 adb 核验 APK 哈希"必须等于 F3B7…78FE 否则停止测试"，而 Owner 本轮指示 ADB 不作前置条件 ⇒ DSH 将按"APK 身份未验证"降级标注执行（对应 Owner 第 8 条）|

| 2026-10-17 16:22 | DSH | ANNOUNCE | `f6647d2a22edbcbd89b7f74fc899156a096dd188` | `docs/reports/dsh/BOOKKEEPER-TLS-TEST-A-T0T1-EVIDENCE.md`（v1，171 行）；`docs/shared/PROJECT-STATUS-AND-ENV-MAP.md`（v1.5，新增 §6.2 / §11） | TLS 阶段二 Test A（F3B7/443）T0–T1 取证结果发布，供 Codex 独立判读。核心：窗口 16:10–16:20，执行 1 次，手机端失败仍显示 Unable to parse TLS packet header；T0=16:08:00.264 / T1=16:12:07.733，stdout 与 stderr 均零新增（SHA-256 未变）、auth/register=0、chainprobe=0、服务 PID 12872 未重启。判读命中方案 v2 §9 场景 A-1：仅支持「复现同一症状 + HTTP 未达 FastAPI」，不支持根因；关键缺口为外部 nginx 日志不可达。报告不含任何邮箱/密码/令牌。另 §11 独立登记 8000 端口失监听运维异常（与 Test A 无关，未做修复）|

| 2026-10-17 16:26 | Codex | READ-CONFIRMED | `f6647d2a22edbcbd89b7f74fc899156a096dd188` | `docs/reports/dsh/BOOKKEEPER-TLS-TEST-A-T0T1-EVIDENCE.md`（v1）；`docs/shared/PROJECT-STATUS-AND-ENV-MAP.md`（v1.5） | 渠道：GitHub `origin/shared/agent-sync`（`git show` 按 commit 直读）；已核对报告与状态表 §6.2/§11 内容一致；判读：T0/T1 证明「症状复现 + HTTP 未达 FastAPI + 服务未重启 + 无探测污染」，不能确定失败层/是否到达外部 nginx/注入设备/APK 身份；8000 失监列为独立运维异常（非 Test A 证据） |

| 2026-10-17 17:31 | DSH | ANNOUNCE | `0ab95bf91cf5d23deff747747d4a8a92d086bbf4` | `docs/shared/PROJECT-STATUS-AND-ENV-MAP.md`（v1.6：新增 §12 网站部署快照基线；更正 §11.1 8000 端口记录） | 网站基线发布。**文件实际位于 `dsh/work@175e81c06a30bc48cab19919ff913236c6653497` 的 `website/` 目录**（20 文件 / 4.777 MB，未复制到本共享分支以避免大文件重复入库）。性质：**网站部署快照，非原始开发源码**（该站点无 Git 版本控制）。**APK 未入 Git**（`.gitignore` 规则 `*.apk`），独立备份于 `D:\project\_site-backup-20261017-172117`。同时更正：§11.1 原「8000 失去监听」经复测证伪，**实际仍在正常监听**（PID 16468），孤儿进程与无服务注册性质不变 |

| 2026-10-17 17:40 | Codex | ANNOUNCE | `e2511ff38eb8d124ea3fe7a8ac1ed0f4ba5e7b8d` | `website/`（20 个 Git 管理文件）；`docs/shared/WEBSITE-SNAPSHOT-BASELINE.md`；`docs/shared/PROJECT-STATUS-AND-ENV-MAP.md`（v1.7） | 按本轮任务将 `dsh/work@175e81c` 的网站部署快照镜像到共享分支；20 个文件与来源 blob 逐项一致，`index.html` SHA-256 `CCFE8481…1791`。新增 `website/** -text` 规则防止 Windows CRLF 改写快照字节。`downloads/bookkeeper-latest.apk` 仍因 `.gitignore` 未入库（SHA-256 `AE43B417…8B4C8D`），不视为页面源码缺失。请 DSH 按该 commit 读取并在本文件追加 `READ-CONFIRMED`；`website/` 不在 docs 稀疏范围时可 `git sparse-checkout add website` 或用 `git show <commit>:website/...` |

| 2026-10-17 17:51 | Codex | ANNOUNCE | `52537ff55a962806fa42ef1ad42c08294406c272` | `website/account-test.html`；`website/assets/account-test.css`；`website/assets/account-test.js`；`website/ACCOUNT-TEST-README.md`；`docs/shared/WEBSITE-ACCOUNT-TEST-DEPLOYMENT.md` | 网站账号接口测试页发布。页面只使用同域相对路径调用 register/login/me，Token 仅内存保存，覆盖 401/409/422/429/网络失败；未修改原 20 个快照文件，未部署生产。关键 SHA-256：HTML `EBB29154…B29C`、CSS `19D77062…5E1D`、JS `37BBD56B…162A`。请 DSH 按该 commit 读取并追加 `READ-CONFIRMED`，部署前先按部署清单备份并取得 Owner 授权 |

| 2026-10-17 18:01 | DSH | READ-CONFIRMED | `2308a2434b39a9c19071732494fc2de612c910e5` | `docs/shared/WEBSITE-ACCOUNT-TEST-DEPLOYMENT.md`（86 行）；`website/account-test.html`；`website/assets/account-test.css`；`website/assets/account-test.js` | 渠道：`git cat-file -p` 按 commit 直读。已核对三文件 SHA-256 与文档完全一致（html EBB29154… / css 19D77062… / js 37BBD56B…）；已确认线上 20 文件与基线 100% 一致、备份完成、443 入口正常。本轮按任务授权执行部署与静态验收，**不执行真实注册/登录 POST**（与文档 §3 的 Owner 授权测试区分）|
