# Bookkeeper iOS：无 Mac 条件下的开发与自动化链路研究报告

> 性质：研究与方案决策报告（不含采购动作，不修改任何冻结内容）。
> 日期：2026-09-13 ｜ 基准：IOS-TASKBOOK.md v1.1、IOS-DEPENDENCIES.md、Android 0.1.0 / Web Stage 1-5 冻结基准。
> 取证环境：Windows 10.0.26200 / AMD64；本次仅使用只读网络抓取。
> 取证限制（重要）：本机无法访问 github.com、reddit、HN、Google/DuckDuckGo，OpenAI 官方文档域（developers.openai.com / platform.openai.com）返回 403。
> 因此：Apple / AWS / GitHub Docs / Anthropic 为**一手官方**；Codex 相关部分标注为**本会话可验证 + 推断**；社区经验明显不足，已逐条标注。

---

## 0. 结论摘要（TL;DR）

1. “不买 Mac 也能开始 iOS 开发”部分成立，但绕不开“必须有一台 macOS 环境参与构建/测试”这一硬约束：代码可以在 Windows 写，产物必须在 macOS + Xcode 上编译；苹果工具链不提供 Windows/Linux 版本（Apple 官方 + 微软官方文档均确认）。
2. macOS 也不能在 Windows PC 上合法、低成本地虚拟化：AWS 的云 Mac 之所以只能“整台 Mac mini 专供 + 24 小时起租”，就是 Apple 授权导致的（AWS 官方明示 24 小时最短分配期）。
3. 对你的开发模式（AI 代理高频构建→测试→修复循环），按分钟计费 CI 与“实体/包月 Mac”的总成本差会迅速反转：CI 适合当“门禁”，不适合当“开发机”。
4. 最省钱且不妨碍真实开发的方案：一台入门 Apple Silicon Mac mini（二手/官翻优先）作为构建测试节点，Windows 继续当唯一主控与 AI 编排端。一次性成本、零按分钟成本，还能同时当 self-hosted GitHub Actions runner（CI 免费无上限）。
5. Codex 主执行者 → 远程 Mac 的链路成立，实现方式是 SSH + git（本会话已验证 Codex 具备 shell/命令执行能力，可直接 ssh/git；OpenAI 官方页面本次未取到）。
6. Claude Code Reviewer 的“固定 session”成立：无头会话可用 claude --resume <session-id> 续接，--output-format json 返回结构化结果与 session id（Anthropic 官方文档）。
7. 做不到的事要提前认清：CI 无法交互调试；Claude 的 Computer Use（GUI 操控）只能交互式、不能用 -p，所以“无人值守的界面级点击验证”目前不可实现，只能做 CLI 级验证（xcodebuild + xcrun simctl 截图）。
8. Apple Developer Program 在模拟器开发阶段完全不需要；免费 Apple ID 就能真机调试（7 天过期、3 台设备、每台 3 个 App，Apple 官方）。TestFlight / Xcode Cloud 才需要 $99/年会员。

---

## 1. 硬约束：为什么绕不开 macOS

| 约束 | 说明 | 来源与可信度 |
|---|---|---|
| 编译 iOS 必须 Xcode | iOS SDK、代码签名、Simulator 只有 macOS 版 | Apple 官方（developer.apple.com/xcode/）；官方 |
| 连微软的跨平台工具也要 Mac | .NET MAUI 官方文档：“Building native iOS applications using .NET MAUI requires access to Apple's build tools, which only run on a Mac. Because of this, Visual Studio 2022 must connect to a network-accessible Mac to build .NET MAUI iOS apps.” | learn.microsoft.com/en-us/dotnet/maui/ios/pair-to-mac；官方（第三方印证） |
| 云 Mac 只能整台独占 | “Mac instances are available only as bare metal instances on Dedicated Hosts, with a minimum allocation period of 24 hours before you can release the Dedicated Host. You can launch one Mac instance per Dedicated Host.” | AWS EC2 Mac 用户指南；官方 |
| macOS 只能在 Apple 硬件上跑 | Apple 的 macOS 软件许可协议限制安装/虚拟化对象为 Apple 品牌硬件（云厂商均以“独占 Mac mini/Mac Studio”方式提供，即为该约束的直接后果） | Apple SLA 属官方范围，但本次未能抓到 SLA 原文（页面正文为空）；上一条 AWS 事实可作间接证据 |
| Windows 侧只剩“编辑器 + 编排器”角色 | 可以写 Swift、可做 Git、可做 AI 编排，但不能 build | 推断（结论明确） |

由此得到的第一性结论：所谓“没有 Mac 的方案”，本质都是在别人的 Mac 上编译，区别只在“整台机器是否长期归你使用”。

---

## 2. 可行方案全景（共 10 类）

| # | 方案 | 形态 | 是否可当“开发机” | 备注 |
|---|---|---|---|---|
| 1 | 实体 Mac mini（自购） | 独占硬件 | 完整可用 | 一次性成本，零按分钟费用；可当 self-hosted runner |
| 2 | 云 Mac 包月（MacinCloud / MacStadium / Scaleway） | 独占虚拟机/裸机 | 基本完整 | MacinCloud 官网 “FROM $25/月”；MacStadium 企业向无公开价 |
| 3 | 云 Mac 按天/按小时（AWS EC2 Mac） | 独占裸机 | 完整可用 | 24 小时起租，$0.65–$5.00/小时 |
| 4 | GitHub Actions macOS runner | 每次新建 VM | 不可（一次性任务） | 公开仓库免费；私有仓库按量 $0.062/分钟 |
| 5 | Xcode Cloud | 托管 CI/CD | 不可 | 需 Apple Developer Program；必须在 Xcode（Mac）里配置 |
| 6 | Codemagic | 托管 CI/CD | 不可 | 免费 500 macOS M2 分钟/月；按量 $0.095/分钟 |
| 7 | Bitrise | 托管 CI/CD | 不可 | 团队向，月费 $99 起，macOS $0.0072–0.0293/分钟 |
| 8 | CircleCI | 托管 CI/CD | 不可 | 免费 6,000 构建分钟/月；macOS M4 Pro Medium = 200 credits/分钟 |
| 9 | 自托管 runner（Mac 当 CI 节点） | 独占硬件 + CI | 完整可用 | GitHub 官方：self-hosted runner 免 Actions 费用 |
| 10 | Hackintosh / macOS 跑在非 Apple 硬件 | — | 不推荐 | 违反 Apple 授权，且与“长期稳定可维护”目标冲突 |

---

## 3. 自动化链路逐环节可行性判定

目标链路（Windows → 远程 Mac/CI → Xcode/Simulator/XCTest → Claude Reviewer → 修复 → 再测）：

    [Windows]  Codex 主执行者（读代码 / 改代码 / 跑脚本 / 编排）
    [Windows]  Claude Code Reviewer（固定 session，--resume）
    [Windows]  Git 工作副本（真源 = 私有远端仓库）
                   |  ssh + git push/pull + scp 产物
                   v
    [Mac]      Xcode / xcodebuild / xcrun simctl / XCTest
    [Mac]      （可选）self-hosted GitHub Actions runner
    [Mac]      （可选）长驻 Claude Code session

### 3.1 逐环节判定表

| 环节 | 结论 | 证据 / 说明 | 可信度 |
|---|---|---|---|
| Codex 能否直接操作远程 Mac | 能 | Codex 具备 shell 命令执行能力（本会话可验证），可执行 ssh、scp、git；也可把 Codex CLI 直接装在 Mac 上远程运行 | 本会话验证 + 推断（OpenAI 官方页面本次 403，未能引用） |
| 远程 Mac 能否跑 Claude Code CLI | 能 | 系统要求：macOS 13.0+、4GB+ RAM、需联网；提供 curl / npm / 桌面版安装 | 官方（Claude Code setup） |
| Claude Code 现有 session 能否继续用 | 能 | claude --continue（当前目录最近一次）、claude --resume <session-id>；原文明确：用 -p 建立的会话不在选择器里但可用 session ID 恢复 | 官方（Manage sessions） |
| Reviewer 能否在固定 session 里持续工作 | 能（CLI 级） | 每次调用 claude -p --resume <id> --output-format json，JSON 内含 session_id；跨会话/跨机器消息需 v2.1.224+（Windows 原生 v2.1.234+） | 官方（headless / cross-session messaging） |
| SSH / Remote Desktop / MCP / API 哪个最合适 | SSH 为主（自动化）；VNC/远程桌面为辅（首次配置、看 UI）；MCP 用于把外部数据接进 agent；API 用于自建调度 | Apple 官方：Remote Login = SSH/SFTP；Screen Sharing app 是 Mac↔Mac。Windows→Mac 图形界面需 VNC 客户端或第三方工具 | Apple 官方；Windows→Mac GUI 为推断/社区 |
| 文件同步 / Git 同步怎么做 | 单一远端真源 + 双方 clone：Windows 与 Mac 都以同一个私有仓库为真源，用 feature 分支 + PR | 与现有 IOS-DEPENDENCIES.md 的“每阶段独立 commit”纪律一致 | 工程惯例 |
| Simulator 能否自动化 | 能，但有条件 | xcrun simctl（boot/install/launch/screenshot）+ xcodebuild test -destination ... 均为命令行能力 | 命令能力为官方；“纯 SSH 无图形登录会话时 Simulator 可能起不来”为社区经验，须实测 |
| xcodebuild / XCTest 能否非交互调用 | 能 | 这是 CI 的标准做法；GitHub 官方文档给出在 macos-latest 上安装证书/描述文件并构建 Xcode 应用的完整工作流 | 官方（Sign Xcode applications） |
| 构建产物如何回传 Windows | scp / rsync 取 .xcresult、.app、.ipa、日志；CI 侧用 artifacts | GitHub 官方有 artifacts 机制 | 常识 + 官方 artifacts |
| 编译错误能否自动进入修复循环 | 能 | 结构化日志（-resultBundlePath / xcresult JSON）→ Codex 读取 → 改代码 → 重跑 | 推断（工具链支持，需自建脚本） |
| Claude Reviewer 能在 CI 里跑吗 | 能 | 官方有 claude-code-action（GitHub Actions 集成）与多代理 PR 审查 | 官方（GitHub Actions / Code Review） |
| GUI 级自动化（点按钮验证） | 不能无人值守 | Claude Computer Use 是 macOS 研究预览、需 Pro/Max，且官方明示 “It requires an interactive session, so it is not available in non-interactive mode with the -p flag” | 官方（computer use） |
| Claude Desktop 的 iOS Simulator 面板 | 能，但需 Mac + Xcode 26.x | 官方：该面板在 macOS 公测，需要 Mac（Apple 的 iOS Simulator 只在 macOS 运行）+ Xcode；建议 Xcode 26.x（27 换成 Device Hub 不支持） | 官方（desktop iOS simulator） |

### 3.2 两种落地拓扑

拓扑 A（推荐）：Windows 主控 + Mac 执行（见上文示意图）。

拓扑 B：Mac 上双 agent —— 在 Mac 上同时装 Codex CLI 与 Claude Code CLI，Windows 只做“远程终端 + 评审看板”。

推荐 A：与现有 Android 工作流（Windows 单工作区 + 冻结基准 + 证据文件）一致，迁移成本最低；B 的优点是构建延迟低，但会把“单一事实来源”拆到两台机器上。

---

## 4. 成本对比

### 4.1 云 Mac（独占机器）

| 方案 | 价格结构 | 免费额度 | 长期可用 | 信用卡 | 适合个人 | 来源 |
|---|---|---|---|---|---|---|
| AWS EC2 Mac（us-east-1，On-Demand Dedicated Host） | mac2(M1) $0.6500/小时；mac2-m2 $0.8780/小时；mac2-m2pro $1.5600/小时；mac2-m1ultra $5.0000/小时；mac1(Intel) $1.0830/小时。24 小时起租（≈$15.6–$21.1/天） | 无 | 可 | 需 | 贵，适合“短期高强度” | AWS 专用主机定价页（数据取自该页引用的 AWS 官方价格 JSON）+ 实例页 |
| MacinCloud | “FROM $25/月”，Managed Server Plan / Dedicated Server Plan 两档，8 个数据中心，macOS 26 Tahoe，Mac mini M4 | 官网未标明（价格表为前端渲染，本次未取到细项） | 可 | 需 | 对个人友好 | macincloud.com |
| MacStadium | 官网无公开价格（“Let's Talk / Book A Demo”），Orka 虚拟化 + bare metal，面向企业 | — | 可 | 需 | 偏企业 | macstadium.com/pricing |
| Scaleway Apple silicon | 有 Mac mini 产品线 | — | 可 | 需 | 待确认 | 本次 403 未能取价 |
| 实体 Mac mini（Apple 中国官网，2026 新款预购，9/22 发售） | M6 12/12 16GB+256GB ¥6,999 起；M5 Pro 15/16 24GB+512GB ¥12,999 起；M5 Pro 18/20 64GB+1TB ¥14,499 起（支持 24 期免息） | — | 可 | 需 | 长期最优 | apple.com.cn Mac mini |

### 4.2 按分钟 CI

| 方案 | 价格结构 | 免费额度 | 长期可用 | 信用卡 | Codex/Claude 自动化 | 来源 |
|---|---|---|---|---|---|---|
| GitHub Actions | macOS（3–4 核 M1/Intel）$0.062/分钟；larger：macOS 12 核 $0.077/分钟、macOS 5 核 M2 Pro $0.102/分钟。自托管 runner 免 Actions 费用 | 公开仓库标准 runner 免费；私有仓库：Free 2,000 分钟/月、Pro/Team 3,000、Enterprise 50,000 | 可 | 私有仓库需（否则超额即被阻断） | 官方 claude-code-action 可直接接入 | GitHub Docs：计费 / runner 费率 / self-hosted |
| Xcode Cloud | 会员含 25 计算小时/月；$49.99/100h、$99.99/250h、$399.99/1000h、$3,999.99/10000h | 25 h/月（随会员） | 可 | 需 | 必须在 Xcode 里配置 → 无 Mac 时第一次就卡住 | Apple：Xcode Cloud / 设置要求 |
| Codemagic | 按量：Mac mini M2 $0.095/分钟、M4 $0.114/分钟、Linux/Win $0.045/分钟；额外并发 $49/并发；固定价 $3,990/$5,400/$9,000 每年 | 500 macOS M2 分钟/月，1 并发 | 可 | 需 | CLI 可跑 headless agent | codemagic.io/pricing |
| Bitrise | 月费 $99/$199/$299（年付 $89/$179/$269）；macOS 机器按档 $0.0072–$0.0293/分钟 | 试用；AI/MCP 计费另计 | 可 | 需 | 偏团队 | bitrise.io/pricing |
| CircleCI | Free $0；Performance 起 $15/月含 30,000 credits；macOS M4 Pro Medium 200 credits/分钟 | Free 最高 6,000 构建分钟/月 | 可 | Performance 起需 | macOS 额度极贵 | circleci.com/pricing + resource classes |

### 4.3 苹果账号成本（与阶段强相关）

| 项 | 价格 | 说明 | 来源 |
|---|---|---|---|
| 免费 Apple ID | ¥0 | 真机调试：10 个 App ID + 3 台设备，均 7 天过期；每台设备最多 3 个 App；描述文件 7 天 | Apple compare-memberships（官方） |
| Apple Developer Program | $99/年 | 解锁 TestFlight、App Store 分发、Xcode Cloud 25 h/月、证书与 100 台设备注册 | Apple Developer Program（官方） |
| TestFlight | 含在会员内（无单独费用） | 内部测试者最多 100 人；最多共享 100 个 build；外部测试者需 Beta App Review | Apple TestFlight（官方） |

### 4.4 “你的开发模式”下的总成本（关键判断）

AI 代理驱动的循环是高频小步的：一天 20–60 次 build/test 很常见，每次 1–4 分钟。

| 场景 | CI 按分钟计 | 独占 Mac |
|---|---|---|
| 每天 40 次 × 2 分钟 = 80 分钟/天 ≈ 1,700 分钟/月 | GitHub（私有）≈ $105/月；Codemagic M2 ≈ $114/月；CircleCI macOS 早爆额度 | 实体 Mac mini：¥0/月；MacinCloud：$25/月起 |

结论：只要 agent 是“高频跑构建”，按分钟计费在几周内就会超过包月/自购。这也正是本报告推荐“独占 Mac”的根本原因，而不是单纯比单价。

---

## 5. 方案能力矩阵（能做什么 / 做不到什么）

| 能力 | 实体 Mac mini | 云 Mac 包月 | AWS 按天 | GitHub Actions | Xcode Cloud | Codemagic |
|---|---|---|---|---|---|---|
| 编译 / 运行 App | 可以 | 可以 | 可以 | 可以 | 可以 | 可以 |
| 跑 XCTest（Simulator） | 可以 | 可以 | 可以 | 可以 | 可以 | 可以 |
| 交互式调试 | 可以 | 可以（需 GUI 通道） | 可以（需 GUI 通道） | 不能 | 不能 | 不能 |
| 装 Claude Code / Codex 长驻 | 可以 | 可以 | 可以 | 仅 CI 内 headless | 不能 | 受限 |
| 固定 session 的 Reviewer | 可以 | 可以 | 可以 | 每次新容器 | 不能 | 受限 |
| GUI 自动化（点击验证） | 可以（需交互会话） | 可以（若桌面可用） | 可以（若桌面可用） | 不能 | 不能 | 不能 |
| 真机签名 / 安装 | 可以 | 可以 | 可以 | 可以（官方签名工作流） | 可以 | 可以 |
| 无 Mac 时“零门槛首次配置” | — | 可以 | 可以 | 需先有仓库与工程 | 必须先有 Xcode | 可以 |
| 成本随构建次数增长 | 不增长 | 不增长 | 不增长 | 线性增长 | 按小时 | 线性增长 |

---

## 6. 最低可行方案（MVP）

目标：一个 App、SwiftUI、SQLite、零第三方依赖、主要是 CRUD/AI/报表/导入、AI Agent 尽可能自动执行、当前 0 台 Mac、0 台 iPhone。

### 6.1 推荐 MVP

Windows 保持唯一主控与 AI 编排端；引入“一台入门 Apple Silicon Mac mini”作为构建/测试节点。

为什么它同时是“最省”和“最不妨碍开发”：

1. 一次性成本 < 长期租金：即使按新机 ¥6,999 计，分摊也低于云 Mac 半年租金；二手/官翻会显著更低（具体行情本次无法联网核实，属推断）。
2. 零按分钟成本：AI 代理的高频构建循环不再有边际成本，这是本方案最大的隐性价值。
3. 一次投入换来三种角色：开发机 + Simulator 宿主机 + self-hosted GitHub Actions runner（GitHub 官方明确 self-hosted runner 免 Actions 费用），CI 从此免费且无额度上限。
4. GUI/SSH 双通道：既满足“全自动 SSH 流水线”，也保留“遇到疑难时远程看界面”的能力，以及 Claude Computer Use / Desktop iOS Simulator 面板的可用性（两者都要求 macOS）。
5. 不违反许可、可迁移：没有 Hackintosh 与授权灰区问题。

最低配置建议（Mac mini 为统一规格，关键是内存与硬盘）：

- 芯片：Apple Silicon（M 系列即可；不要 Intel Mac，Xcode 新版逐步放弃 Intel，且构建更慢）。
- 内存：16GB 起（Xcode + Simulator + 双 agent 同时跑会吃内存；能上 24GB 更从容）。
- 硬盘：512GB 更稳妥（Xcode + iOS SDK + Simulator 运行时通常占用 40–80GB 且持续增长）；256GB 可用但需勤清理。
- 显示：无显示器也能用（首次设置可用“无头 + VNC”，或临时接一次显示器）。

### 6.2 次低可行方案（完全不买硬件）

GitHub Actions（门禁）+ 按天云 Mac（交互/首次配置时的临时工）。

- 日常：git push → Actions 里跑 xcodebuild build/test → 结构化日志回传；
- 需要交互或首次 Xcode 配置时：按天开一台云 Mac（AWS mac2 最低 $0.65/小时 × 24 ≈ $15.6/天）；
- 缺点：CI 不能交互调试、Simulator 看不到界面、Reviewer session 不持久、每次云 Mac 都要重新配置环境（最容易被低估的隐性成本）。

---

## 7. 最终结论

### A. 最推荐方案

实体 Mac mini（Apple Silicon，16GB+，512GB 优先）作为构建/测试/CI 节点 + Windows 作为 Codex 主控与 Claude Reviewer 所在端，Git 私有仓库为唯一真源。

- 适合：长期开发、AI 高频构建、成本敏感、希望“少折腾”。
- 明确代价：需要一次性硬件支出；需要能物理接触该机器（或自建内网穿透）。

### B. 第二推荐方案

GitHub Actions macOS runner（私有仓库，$0.062/分钟）+ 按天云 Mac 兜底。

- 适合：现在就要开工、暂时不想买硬件。
- 明确代价：免费额度按分钟消耗、交互调试缺失、环境配置重复、成本随构建次数线性增长。

### C. 不推荐但可备用

1. Codemagic（免费 500 macOS M2 分钟/月）：想“只跑构建/测试门禁”时体验最好；但它是 CI，不是开发机。
2. Xcode Cloud（$99/年含 25 h/月）：将来已买 Mac、需要“提交即构建 + TestFlight”时是最省心的官方方案；但无 Mac 时无法完成首次配置，不适合作为起点。
3. Bitrise / CircleCI：团队向、月费或额度模型对单人项目不划算，仅作备选。
4. 明确不建议：Hackintosh / 非 Apple 硬件跑 macOS（授权与稳定性双风险）；把按分钟 CI 当“开发机”用。

### 12 个明确问题

| # | 问题 | 结论 |
|---|---|---|
| 1 | 现在应该先租什么 | 严格说应该先“买”而不是“租”：一台入门 Apple Silicon Mac mini。若必须零硬件开工：先开 GitHub Actions（私有仓库），再按天租云 Mac 处理首次 Xcode 配置 |
| 2 | 最低配置 | Apple Silicon、16GB 内存、512GB 存储优先（256GB 可用）；不要 Intel Mac |
| 3 | 是否需要图形化远程桌面 | 自动化不需要；首次配置需要。建议：Mac 开启 SSH（Remote Login），同时保留一条 VNC/GUI 通道用于首次登录 Apple ID、证书、看 Simulator |
| 4 | 是否只需要 SSH | 日常流水线只需要 SSH（xcodebuild、xcrun simctl、git、agent CLI 全走 SSH）；但首次 Xcode/模拟器 GUI 会话建议不要省 |
| 5 | Codex 主项目应该在哪台机器运行 | Windows（保持单一工作区与冻结基准），通过 SSH 驱动 Mac |
| 6 | Claude Code Reviewer 应该在哪台机器运行 | 与代码仓库同机（Windows）最省事，用 claude -p --resume <session-id> --output-format json 固定 session；需要“贴着构建环境评审”时可改到 Mac 或 CI |
| 7 | Git 如何同步 | 单一私有远端仓库为真源；Windows 与 Mac 都以它为基准，feature 分支 + 阶段 commit（与 IOS-DEPENDENCIES.md 的“每阶段独立 commit”纪律一致） |
| 8 | Simulator 如何运行 | xcrun simctl boot/install/launch/io screenshot + xcodebuild test -destination 'platform=iOS Simulator,name=...'。风险：纯 SSH（无图形登录会话）时 Simulator 可能起不来 → 建议 Mac 开启自动登录，并在第一天就实测 |
| 9 | 真机什么时候再解决 | 在“模拟器 + XCTest + 跨端金标”跑通、且需要验证生物识别锁 / Keychain / 文件导入导出 / 深色模式等真实行为时。建议至少 1 台 iPhone = 真实用户测试阶段 |
| 10 | Apple Developer Program 什么时候购买 | 模拟器开发阶段不需要（免费 Apple ID 即可真机调试，但 7 天过期）。购买时点：需要 TestFlight、正式签名分发、App Store，或要用 Xcode Cloud 时 |
| 11 | 预计每月最低成本 | 方案 A：¥0/月（一次性硬件 + 电费）；方案 B：私有仓库免费额度内 ¥0，超出 $0.062/分钟；按天云 Mac $15.6–21.1/天 |
| 12 | 何时从云 Mac 转实体 Mac | 触发条件（任一）：① 连续使用 > 2–3 个月；② 每月构建次数 > 100；③ 每月云支出 > 一台 Mac mini 的月分摊；④ 出现“需要交互调试”的频率上升。按你的 AI 高频构建模式，建议直接选 A |

---

## 8. 落地路线（建议顺序，不含采购动作）

| 阶段 | 动作 | 产出 |
|---|---|---|
| D0 | 决定拓扑 A（Windows 主控 + Mac 执行）与仓库真源 | 一张拓扑图 + 仓库约定 |
| D1 | 在 Mac 上：装 Xcode（含 iOS platform）、命令行工具、开 Remote Login；建 iOS 工程骨架 | ios/ 骨架可 xcodebuild build |
| D2 | 打通 SSH 免密（Windows→Mac）与 scp 取产物；实测 xcrun simctl 在无 GUI 会话下的行为 | 一条可复跑的构建脚本 |
| D3 | 建 GitHub 私有仓库 + 阶段 commit 纪律；接入 Actions（build + test） | CI 门禁 |
| D4 | 接入 Claude Code Reviewer：固定 session + --output-format json，输入为构建日志 / xcresult 摘要 | 自动评审报告 |
| D5 | 形成“编译 → 测试 → 评审 → 修复 → 再测”闭环脚本 | 一个可重复执行的 run loop |
| D6 | 跨端金标比对（对齐 Web 冻结实现 / Android 0.1.0） | 一致性证据文件 |
| 后期 | 真机 + Apple Developer Program + TestFlight | 真实用户测试 |

---

## 9. 风险清单（务必先验证，不要假设可用）

| 风险 | 影响 | 验证方式 |
|---|---|---|
| Simulator 在纯 SSH 会话下无法启动 | 自动化测试中断 | 第一天在目标 Mac 上实测 xcrun simctl boot |
| GUI 自动化无法无头运行 | 无法“无人值守点按钮” | Claude Computer Use 官方明示不支持 -p；改为 CLI 级验证 |
| CI 环境每次重建 | 首次配置成本反复支付 | 用 self-hosted runner（Mac）或缓存脚本缓解 |
| 云 Mac 24 小时起租 | “临时用 1 小时”实际按 1 天计费 | 预算按天算，不按小时算 |
| 私有仓库免费额度折算规则不透明 | 账单超预期 | GitHub 已改为按 runner SKU 的每分钟费率；文档未给出倍率说明（旧版曾为 ×10），以账单为准 |
| macOS/Xcode 版本更新 | 构建突然失败 | Xcode Cloud 官方也提示版本会周期性更新并要求更新工作流 |
| 国内网络对 GitHub 的不稳定 | 同步与 CI 触发受阻 | 备用私有远端（自建 Gitea / 国内 Git 服务）+ 本地镜像 |

---

## 10. 来源清单

### 官方（一手）

- Apple：Xcode Cloud（developer.apple.com/xcode-cloud/）、Xcode Cloud 设置要求（developer.apple.com/documentation/xcode/setting-up-your-project-to-use-xcode-cloud）、Apple Developer Program（developer.apple.com/programs/）、TestFlight（developer.apple.com/testflight/）、会员对比与免费账号 7 天限制（developer.apple.com/support/compare-memberships/）、Remote Login / SSH（support.apple.com/guide/mac-help/allow-a-remote-computer-to-access-your-mac-mchlp1066/mac）、Screen Sharing（support.apple.com/guide/mac-help/share-the-screen-of-another-mac-mh14066/mac）、Mac mini 中国价格（apple.com.cn/shop/buy-mac/mac-mini）
- AWS：EC2 Mac 实例页（aws.amazon.com/ec2/instance-types/mac/）、专用主机定价页（aws.amazon.com/ec2/dedicated-hosts/pricing/）、EC2 Mac 用户指南 24 小时最短分配（docs.aws.amazon.com/AWSEC2/latest/UserGuide/ec2-mac-instances.html）
- GitHub：[Actions 计费](https://docs.github.com/en/billing/concepts/product-billing/github-actions)、[runner 费率](https://docs.github.com/en/billing/reference/actions-minute-multipliers)、[GitHub-hosted runners](https://docs.github.com/en/actions/concepts/runners/github-hosted-runners)、[self-hosted runners](https://docs.github.com/en/actions/concepts/runners/self-hosted-runners)、[为 Xcode 应用签名](https://docs.github.com/en/actions/how-tos/deploy/deploy-to-third-party-platforms/sign-xcode-applications)
- Anthropic：[Claude Code setup](https://code.claude.com/docs/en/setup)、[sessions（--resume/--continue）](https://code.claude.com/docs/en/sessions)、[headless / Agent SDK](https://code.claude.com/docs/en/headless)、[computer use](https://code.claude.com/docs/en/computer-use)、[GitHub Actions](https://code.claude.com/docs/en/github-actions)、[Code Review](https://code.claude.com/docs/en/code-review)、[桌面版 iOS Simulator 面板](https://code.claude.com/docs/en/desktop-ios-simulator)、[跨机器会话消息](https://code.claude.com/docs/en/cross-session-messaging)、[平台与集成](https://code.claude.com/docs/en/platforms)
- Microsoft：[Pair to Mac（iOS 构建必须连 Mac）](https://learn.microsoft.com/en-us/dotnet/maui/ios/pair-to-mac)
- 商业方案：[Codemagic 定价](https://codemagic.io/pricing/)、[Bitrise 定价](https://bitrise.io/pricing/)、[CircleCI 定价](https://circleci.com/pricing/)、[MacStadium 定价](https://www.macstadium.com/pricing)、[MacinCloud](https://www.macincloud.com/)

### 未能验证（明确标注）

- Apple macOS 软件许可协议原文（页面正文抓取为空）—— “macOS 只能在 Apple 硬件上运行”的结论以 AWS 官方“独占 Mac 硬件 + 24 小时起租”为间接证据。
- Scaleway Apple silicon 价格（Cloudflare 403）。
- MacinCloud / MacStadium 的细分价格档位（前端动态渲染 / 企业询价）。
- OpenAI 官方 Codex 文档（developers.openai.com 与 platform.openai.com 本次均 403）—— Codex 相关能力标注为“本会话可验证 + 推断”。
- 社区经验（GitHub / Reddit / HN / 搜索引擎在本环境不可达），因此社区证据密度低，相关判断已统一标注。
