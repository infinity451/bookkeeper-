# Bookkeeper · UI 2.0 P5 Freeze 独立审查报告

> **审查对象**：`UI 2.0 P5 · 状态补齐（A）+ 未覆盖真实页面（B）`（32 板 = 16 组 × Light/Dark）
> **审查基线**：`repo:review/ui2-p5/`（Freeze 2026-09-25）；仓库 HEAD `1a272b608697fbdd225415d63d11da46c794b000`；未执行 git 操作
> **审查时间**：2026-09-25 ｜ **审查者**：独立 Reviewer（无 Penpot 会话上下文）
>
> **方法**：**未采信 Executor 结论** —— 独立复算 manifest 哈希与聚合值、独立读 PNG 尺寸、独立做 Light/Dark 结构比对、独立像素探针、回到 Android 仓库原文逐项核对。
> **未修改**任何项目文件（Penpot / Android / iOS / Web / 数据库 / `PROGRESS.md` / `Reviewer.md` / 任何既有 Freeze Bundle）；本报告为 `review/ui2-p5/` 内**新增文件**，写入前后已对既有 **85** 个文件做 SHA-256 快照比对，**确认 0 改动、0 缺失**。
> **本报告不将 P5 标记为 PASS / CLOSED**。

---

## 1. Reviewer 独立结论

> ## **Freeze 作为「证据记录」成立；但 P5 的「与 Android 一致」目标存在 1 项未登记的 Major。**
>
> **Blocker：0** ｜ **Major：1（F-P5-1）** ｜ **Minor：2（F-P5-2、F-P5-6）** ｜ **Observation：1（F-P5-7）** ｜ **Evidence Gap：3（F-P5-3、F-P5-4、F-P5-5）**
>
> **当前状态：Freeze 证据成立，等待 Owner 对 F-P5-1 / F-P5-2 的裁决。**

Freeze 自身的声明（32 板 / 390×784 / L/D 16 组差异 0 / 越界仅 Settings / manifest 完整）**经独立验证全部成立**，证据内部自洽。但 Freeze §3 的校验维度**未覆盖「内容与底部导航的关系」**，而该维度上存在一处实质性不一致（F-P5-1）。

### 1.1 独立验证通过项（未采信 Executor）

| 项 | 我的验证 |
|---|---|
| 32 板 390×784 | 独立读 PNG 尺寸 → **32/32** ✅ |
| 16 组 Light/Dark 配对 | **独立**做 polarity-neutral 结构掩码比对（autocontrast + 阈值 `\|v−128\|>55`）：16/16 失配 ≤ **1.3%**；自比对控制 = **0** ✅ |
| Manifest 完整性 | 逐文件重算 SHA-256 → **83/83** 一致，0 缺失 / 0 变化；`counts` 与磁盘吻合 ✅ |
| 聚合值可复现 | 按 `files` 数组顺序重算 = 声明值 `23D458690ACF7231194D6786306344FFB525F158E49C1CAA979BC91C471C3C30` ✅ |
| 范围完整 | A1–A5 + B1–B11 = **16 组 / 32 板** 齐备 ✅ |
| B 组对应真实页面 | 8 个 Activity + `SettingRows.kt` + 8 个 layout 齐备 ✅ |
| A2 文案 | `budget_no_total`「总预算：未设置」/ `home_budget_unset`「未设置预算」/ `budget_no_categories`「（未设置分类预算）」逐字吻合 ✅ |
| A4 / A5 状态 | `ai_status_success`「规则命中，可直接记账」、`ai_status_error`「AI 暂不可用」吻合；ERROR 态 `canManual = amount != null && amount > 0`（`AiEntryActivity.kt:239`）→ 手动选类目 / 确认记账仍可见，**板面正确** ✅ |
| A1 弹窗初值 `12480.00` | **并非缺陷** —— `HomeActivity.kt:448-450` 用 `toPlainString()`（非 `money()`），真机初值确为 `12480.00`；板面**忠实还原** ✅ |
| 唯一 overflow | 仅 `设置 Settings`（11 项，`overflowAbove = card-AI设置@516`）与登记一致 ✅ |

---

## 2. Findings 表

| ID | 问题 | 级别 | 证据 | 是否影响 Freeze |
|---|---|---|---|---|
| **F-P5-1** | **底部导航与 Android 不一致（且 P5 内部不一致）**：A2 / A3（预算）与 A4 / A5（AI 记账）共 **8 板**绘制 5 项底部导航；但 Android 中该导航**仅存在于首页** | **Major** | ① `res/layout/` 中定义导航 id 的**只有 `activity_home.xml`**（`home_nav_report` / `ledger` / `record` / `budget` / `profile`）；`activity_budget.xml`、`activity_ai_entry.xml` **均无**（`ai_nav_ledger` 属 3 项操作行「流水 / 手动选类目 / 确认记账」）② 全 `res/layout/` **无 `<include>`** ③ `BudgetActivity` 等直接继承 `AppCompatActivity`，无基类注入 ④ 像素探针：**仅 8 板**在「记」FAB 位置（x∈[180,212], y∈[728,758]）有绿像素（AI×4、Budget×4），**B 组 22 板为 0** | **不否定 Freeze 证据自洽性**；但影响 8 板与 Android 的一致性，且 Freeze §3 未覆盖该维度，**未登记** |
| **F-P5-2** | **A3「已超支」的 `card-AI预算建议 ∩ 导航 / 底部导航栏（设计稿）` 重叠未登记** | **Minor** | `evidence/p5-verify-raw.json`：`预算 Budget · 已超支 · Light` 与 `· Dark` 的 overlaps 各含该项；`evidence/UI2-P5-KNOWN-ISSUES.md` B 表与 Freeze §3 **均未提及**（§3 仅声明「页头 ∩ 状态栏重叠 = 0」） | 否（但应登记） |
| **F-P5-3** | **A 组 5 板无对应 Android 只读依据** | **Evidence Gap** | `reference/android/` 仅含 **B 组** 9 Kotlin + 8 layout + `strings.xml` + `themes.xml` = 19；**无** `HomeActivity.kt` / `BudgetActivity.kt` / `AiEntryActivity.kt` / `activity_home.xml` / `activity_budget.xml` / `activity_ai_entry.xml` | 否（降低可复核性） |
| **F-P5-4** | **重叠检测仅比较顶层直接子级，且每板截断前 5 条** | **Evidence Gap** | `reference/scripts/p5-verify.js:23` 用 `b.children`（仅直接子级）；`line 31` `ov.slice(0,5)` → A1 板恰好 5 条已满，存在截断风险；嵌套对象之间的重叠检不出 | 否（但「无重叠」主张覆盖面有限） |
| **F-P5-5** | **「P3/P4 的 32 板未变」包内不可独立复核** | **Evidence Gap** | 仅由 live `p4Changed: []` 支持；Bundle 内无 P3/P4 板本轮重导出物可比对（与 P4 审查的 F8 同类） | 否 |
| **F-P5-6** | **N-P5-1 登记不完整**：称「Home / Ledger / 我的 用 `#,##0`」，未覆盖 Home 弹窗输入框路径 | **Minor** | `HomeActivity.kt:448-450` 走 `BigDecimal(...).movePointLeft(2).toPlainString()` → `12480.00`（两位小数、无千分位）；A1 板如实反映。该 Android 侧格式路径未登记，且与 Amount Spec 表面冲突 | 否 |
| **F-P5-7** | `规则命中` 的 `card-结果 ∩ 隐私文案` 重叠 | **Observation** | 像素验证：隐私文案实际绘制在**独立 `surface_variant` 块**上（Light `#EDF1EE` / Dark `#262B28`，y≈660–707），目视无缺陷 → 属对象 bbox 交叠的设计文件卫生问题，未登记 | 否 |
| — | `查账` `field ∩ 输入你的问题…`、`安全锁` `lock-circle ∩ icon-lock` | **非缺陷（误报）** | 占位符位于输入框内、图标位于圆内 —— 检测器误报 | 否 |

### 2.1 关于 F-P5-1 的归属（重要）

该底部导航**非 P5 引入**。我用同一探针确认：

| 板 | 导航（FAB 绿像素） | 结论 |
|---|---|---|
| P4 `预算 Budget`（**冻结板**） | 908 | 存在 → **继承自 P4** |
| P4 `预算 Budget`（Closure Fix） | 908 | 存在 |
| P3 `流水 Ledger` | 908 | 存在 |
| P3 `我的 My` | 908 | 存在 |
| P3 `AI 记账 · 输入` | 908 | 存在 |
| P3 `账单导入 · 成功` | 0 | **无** |
| P5 B 组 11 页（22 板） | 0 | **无**（与 Android 一致） |

即：这是一处**系统级（P3 / P4 / P5 共有）**的设计取向。B 组之所以正确省略导航，恰说明**逐页判断是可行的**。
按 `REVIEW-RULE.md` §4，本报告**报告但不重开 P3 / P4**；但 **P5 自身产出的 8 板携带该差异，且未登记** —— 这与 P4 审查中的 F1（Android 无对应物且未登记 → Major）**属同一类别**。

### 2.2 F-P5-1 的连带后果

它正是 **F-P5-2** 重叠的成因 —— 一个在真机上**不存在的导航**遮住了 AI 建议卡；若移除该导航，A3 的布局与真机一致且无重叠。

---

## 3. Evidence Gaps

1. **F-P5-3 —— A 组缺 Android 依据副本**：A 组（Home 弹窗 / Budget 未设置 / Budget 已超支 / AI 规则命中 / AI 不可用）缺对应 Android 只读副本；B 组齐备。**A 组恰是 P5 新增的 5 个状态**，其「与真实初始态一致」的主张因此缺少包内依据。
2. **F-P5-4 —— 重叠检测覆盖面有限**：仅比较顶层直接子级（`p5-verify.js:23`），且每板仅保留前 5 条（`line 31`）。因此**不能据以宣称「无重叠」**。
3. **F-P5-5 —— 「P3/P4 未变」包内不可复核**：仅由 Executor 的 live 指纹支持。
4. **无 Penpot 现场访问（沿用）**：对象级坐标 / 层级 / Token 与组件引用 / `clipContent` 无法独立复核；本审查只复核到**导出物像素层**与 **Android 原文层**。
5. **P5 无文本指纹机制**：P4 有 `board-fingerprint-compare`，P5 仅有 `p5-verify-raw.json`，故「与冻结基线一致」类主张在 P5 缺少可比对产物。

---

## 4. 与 Executor Freeze 结论是否一致

**大体一致，四处分歧**：

| Freeze 声明 | 我的核验 |
|---|---|
| 32 板存在、390×784、`clipContent` | ✅ **一致**（独立读尺寸） |
| Light / Dark 16/16 组差异 = 0 | ✅ **一致**（独立结构比对，≤1.3%） |
| 负坐标 0；页头 ∩ 状态栏重叠 0 | ✅ 未发现反例，但**该维度不覆盖内容 ∩ 导航**（分歧 a） |
| 文本溢出 0 | ✅ 未见反例 |
| 唯一保留「越界」= `设置 Settings` | ✅ **一致**（独立确认仅 Settings overflow = 11） |
| P3 / P4 板未变 | ⚠️ **包内不可独立复核**（分歧 d，F-P5-5） |
| 目视逐板通过 | ⚠️ **未报告任何内容 ∩ 导航重叠**（分歧 a / b，F-P5-2） |
| （未声明）A 组 Android 依据 | ⚠️ **A 组缺依据副本**（分歧 c，F-P5-3） |

**总评**：Freeze 的核心事实声明**均可独立验证成立，未发现虚报**；分歧集中在**校验维度不完整**（未覆盖导航与内容的关系）与**依据留存的完整性**（A 组），而非事实错误。

---

## 5. 是否建议提交 Owner Final Acceptance

**建议：可以提交，但建议先补两项最小动作**（均不涉及重做设计）：

1. **登记 F-P5-1 + F-P5-2** 为「Owner 知晓 / 裁决项」：即「设计稿在 Budget / AI 记账（以及 P3 / P4 的 Ledger / 我的）绘制底部导航，而 Android 仅首页 `activity_home.xml` 具备该导航」—— 请 Owner 明确这是**既定设计方向（Android 待实现）**还是**应移除**。此与 P4 的 F1 处理路径一致。
2. **补 A 组 Android 依据副本**（6 个文件：3 个 Kotlin + 3 个 layout）入 `reference/android/`，使 A 组主张可复核。

若 Owner 认为该导航属既定方向并表示接受，则 F-P5-1 降为已登记项，**P5 无 Blocker、无未闭合的 Reviewer 侧条件**，可直接进入 Final Acceptance。

**Reviewer 不代 Owner 标记 P5 PASS / CLOSED**，亦不建议在未裁决前以「与 Android 一致」为由收口。

---

## 6. 限制声明

- 无 Penpot 访问，**对象级结论未独立复核**；本审查的独立验证止于**导出物像素层**与 **Android 仓库原文层**。
- F-P5-1 的 Android 侧结论基于仓库原文（全 `res/layout/` 无 `<include>`、Activity 无基类注入、逐 layout 检查导航 id 与 `@string/nav_*`），**未运行 Android 构建，也未做真机验证**。
- Light/Dark 配对结论来自我自建的结构掩码比对（已做自比对控制 = 0），**非采信** `p5-verify-raw.json` 的逐对象结果；该 JSON 仅作为「Executor 声称了什么」的证据引用。
- `04 · Notes` 的 P5 章节（`PENPOT-NOTES-P5-TEXT.txt`）为**只读导出快照**，其对应 Penpot 现场内容未独立复核。
- 本报告为 `review/ui2-p5/` 内**新增文件**；未修改 Penpot、Android 或任何其它项目内容。
