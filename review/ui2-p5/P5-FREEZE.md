# P5 Freeze Record

> ## **本次 Freeze 仅冻结 P5 Review 证据，不代表 P5 已通过 Reviewer 或 Owner Acceptance。**

- Freeze 时间：2026-09-25
- 仓库：`D:\Learn\bookkeeper` ｜ 当前 Git HEAD：`1a272b608697fbdd225415d63d11da46c794b000`（**未执行** add / commit / push）
- Bundle 目录：`repo:review/ui2-p5`
- 上游：P4 证据包 `repo:review/ui2-p4`（Owner Acceptance 2026-09-25：**P4 = PASS / CLOSED**）

## 1. 冻结对象（P5 范围）

| 项 | 内容 |
|---|---|
| 批次 | **P5 · 状态补齐（A）+ 未覆盖真实页面（B）**（Owner 指令：P5 = A + B；整批推进，未拆小阶段） |
| 新增画板 | **32 板 = 16 组 × Light/Dark**，全部 390×784；画板总数 **32 → 64** |
| A 组（5 状态） | 首页 Home · 调整余额弹窗 ｜ 预算 Budget · 未设置 ｜ 预算 Budget · 已超支 ｜ AI 记账 · 规则命中 ｜ AI 记账 · 不可用 |
| B 组（11 页） | 查账 Ask ｜ 设置 · 首页显示内容 ｜ 设置 Settings ｜ 导入 / 导出 ｜ 隐私与安全 Security ｜ 账号 / 个人信息 ｜ 信息页 ·（权限管理 / 帮助与反馈 / 版本更新 / 关于）｜ 安全锁 Lock |
| 放置 | A 与 B1–B3：y=3600（Dark 4500）；B4–B11：y=5500（Dark 6400）—— 与 P3/P4 的 y=0/900/1800/2700 行**不重叠** |
| 未改动 | **P3/P4 的 32 板**（未改名、未移动、未修改）、Design System（未新增 Token / 组件）、底部导航结构 |
| 记录 | Penpot `04 · Notes` 追加《UI 2.0 · P5》章节（+29 文本对象，板高 8291 → 9464）；`repo:PROGRESS.md` 追加 P5 执行节与「P5 修正与验收」节 |

## 2. 证据清单（`review/ui2-p5/`）

| 目录 / 文件 | 内容 | 数量 |
|---|---|---|
| `evidence/boards/` | P5 全部画板导出 PNG（390×784） | **32** |
| `evidence/contact-sheets/` | 分组 Light/Dark 对照图：`p5-a-states-light-dark.png`、`p5-b1-b3-light-dark.png`、`p5-b4-b7-light-dark.png`、`p5-b8-b11-light-dark.png` | **4** |
| `evidence/p5-verify-raw.json` | `p5-verify.js` 的**原始输出**（板数、越界/重叠、16 组 Light-Dark 逐对象比对） | 1 |
| `evidence/PENPOT-NOTES-P5-TEXT.txt` | Penpot `04 · Notes` 的 **P5 章节只读导出全文**（y∈[8300,9464]） | 1 |
| `evidence/UI2-P5-KNOWN-ISSUES.md` | N-P5-1～N-P5-5（登记未处理）+ 预期内现象 + 沿用遗留 | 1 |
| `evidence/logs/` | 本轮执行/修正/导出/Notes 的原始日志（含导出中断与修正重跑） | **14** |
| `reference/scripts/` | 本轮实际执行的脚本（P5 构建、修正、验收、Notes、导出、运行器） | **11** |
| `reference/android/` | 8 个 Activity + 8 个 layout + `SettingRows.kt` + `strings.xml` + `themes.xml` 的只读副本 | **19** |
| `P5-MANIFEST.json` | 逐文件 SHA-256 + 聚合哈希（本文件与 manifest 自身为自引用排除项） | 1 |

## 3. 验收结论（Freeze 时实测）

| 校验项 | 结果 |
|---|---|
| 32 板存在、390×784、`clipContent` | ✅ 32/32 |
| **Light / Dark 逐对象对应**（type / name / 坐标 / 尺寸 / 文本） | ✅ **16/16 组差异 = 0** |
| 负坐标对象 | ✅ **0** |
| 页头 ∩ 状态栏重叠 | ✅ **0**（A1 弹窗遮罩除外，属真实对话框语义） |
| 文本溢出 | ✅ **0**（权限行、反馈渠道已折行修正） |
| 唯一保留「越界」 | `设置 Settings` 的 AI 设置卡按真实 `ScrollView` 裁切（预期，见 KNOWN-ISSUES B 表） |
| 导出 | ✅ **32/32 PNG**（含 `导入 / 导出`、`账号 / 个人信息` 的文件名全角 `／` 替代） |
| 目视 | ✅ 4 张对照图逐板检查通过（页头、折行、文案、Light/Dark 一致、真实初始态未绘制项） |
| P3/P4 板未变 | ✅ 板数 32（x/y 分区未动）；本轮仅新增板 |
| 上游证据 | `review/p0|p1|p2|ui2-p3|ui2-p4-0|ui2-p4` 未修改 |

## 4. 边界与限制

- **未修改**：Penpot 设计之外的一切（Android / iOS / Web / 数据库 / 业务逻辑 / Gold / BLIND / Baseline / 冻结资产）；**未修改 P0–P4 历史冻结证据**；**未执行 git 操作**。
- **N-P5-1～N-P5-5 为「登记未处理项」**（详见 `evidence/UI2-P5-KNOWN-ISSUES.md` A 表）：本轮**不处理**、不扩大范围。
- **技术限制（沿用 K9）**：Penpot 插件会话多次 `not ready`（挂起/断开），写入与导出需等待 60–90s 后重试；单次运行为 ~10 分钟后中止（B4 组因此中断过一次，已用分块导出补齐）。另有本轮新增实测限制：**Penpot 不接受空字符串文本**；导出文件名不能含 `/`。

## 5. 本 Freeze 的立场

- 本 Bundle **只提供事实与证据**，**不将 P5 标记为 PASS / CLOSED**；是否收口、是否送 Reviewer、是否需要最小修复，由 **Owner** 决定。
- 审查入口：本文件 + `evidence/UI2-P5-KNOWN-ISSUES.md` + `evidence/p5-verify-raw.json` + `evidence/PENPOT-NOTES-P5-TEXT.txt`。

## 6. 补充登记（2026-09-25 · P5 Owner 裁决后的最小证据收尾）

> 本轮**只补证据与登记**：未修改 Penpot、未修改 Android、未修改 P0–P4、未处理 N-P5-1～N-P5-5、**未重新导出 PNG**、未重新 Review、未执行 git 操作。

### 6.1 补入 Android 原文只读副本（`reference/android/`，+6）

| 文件 | 来源 | 用途 |
|---|---|---|
| `HomeActivity.kt` | `android/app/src/main/java/com/bookkeeper/app/ui/HomeActivity.kt` | A1 余额调整弹窗（`AlertDialog`）依据 |
| `BudgetActivity.kt` | 同上目录 | A2/A3（未设置 / 已超支 hero、超支色、汇总句）依据 |
| `AiEntryActivity.kt` | 同上目录 | A4/A5（`ai_status_success` / `ai_status_error` 分支与按钮可见性）依据 |
| `activity_home.xml` | `android/app/src/main/res/layout/` | Home 模块 2/3 结构与条件性控件依据 |
| `activity_budget.xml` | 同上 | Budget hero / 设置卡 / 建议卡结构与样式依据 |
| `activity_ai_entry.xml` | 同上 | AI 页控件与底部入口依据 |

> 这 6 个文件为**只读副本**（与既有的 `android__*.kt` / `android__*.xml` 命名并存，不改动原文件）。

### 6.2 F-P5-1 / F-P5-2 登记（Owner 裁决）

| # | 事实 | Owner 裁决 | 后续处理 |
|---|---|---|---|
| **F-P5-1** | Budget 页与 AI 记账页**当前 Android 未实现底部导航**（Penpot 板按既定设计方向保留底部导航） | **接受为既定设计方向** | **登记为后续 Android 实现缺口** —— Android 侧后续实现时需补底部导航（本轮不改 Android / 不改 Penpot） |
| **F-P5-2** | **A3「Budget · 已超支」内容与底部导航存在重叠**（内容按原版式延伸至导航区域之下） | **接受为后续实现约束** | 后续 Android 实现时处理**底部安全区域 / 内容避让**（safe area / inset）；本轮不改设计、不重导出 |

> 两项**不改变** §3 的验收结论；**N-P5-1～N-P5-5 仍为登记未处理项**（见 `evidence/UI2-P5-KNOWN-ISSUES.md` A 表）。

### 6.3 Bundle 清单更新与 Reviewer 报告排除

- 本轮新增 6 个 Android 只读副本后，Bundle 清单重算：**89 文件**（不含 2 个自引用文件与 Reviewer 报告）；逐文件 SHA-256 复核 **0 缺失 / 0 变化**；**聚合 SHA-256（权威，files 数组顺序口径）**：`BF607471B452B6810CF2653226119E6C3D703D803BBF773D3219CA8C362369A5`（前一版 83 文件聚合值为 `23D45869…`）。
- **Reviewer 报告排除项**：`P5-REVIEW-REPORT.md`（Reviewer 所有，11506 bytes）**不纳入 Executor Bundle 清单**（按 P4 惯例，避免与 Reviewer 后续更新冲突）；快照 SHA-256 = `0C6D950C845B524FD6EFE4F3A9824D085935D2BE9886497608CCC4030721A541`。**本轮未修改该报告**。
