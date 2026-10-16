# iOS-8 · 导出 / 恢复 + 隐私与安全审计 证据（2026-09-17）

> 范围：仅 iOS-8（对应 Stage 6.7）。**未做**系统分享 / 云上传 / 自动备份 / 整库替换式恢复；
> **未修改**冻结材料（Golden / BLOCKED / Baseline / Schema / migration / seed / Web / Android）。
> 本机（Windows）无 macOS/Xcode：Swift 编译与 XCTest 以 **Codemagic macOS** 为唯一权威。

## 一、交付内容

- **Core `BackupService`（+ `BackupModels`）**：`bookkeeper-backup` v1 JSON 导出（**不含本地 id**、
  类目用「一级·二级」路径、可选 `account_balance`）；解析 + **整体校验**；只读**预览**；
  **单事务合并**恢复（中途任何异常 → **整批回滚**）。
- **App「数据与安全」页**（`DataSecurityView` + `BackupViewModel`）：导出/导入均走**系统文件选择器**
  （`.fileExporter` / `.fileImporter`）；恢复流程为"选择文件 → 整体校验 → 预览 → **用户确认** → 合并"。
- **恢复写入器**（`BackupWriter` / `DefaultBackupWriter`）：默认走 DAO 与既有 `BudgetService` 口径；
  测试可注入失败写入器以验证整批回滚。

## 二、导出 / 恢复用例（Core `BackupServiceTests`，真实 SQLite 内存库）

| 用例 | 覆盖 | 结论 |
|---|---|---|
| 导出 → 新库恢复 | 2 笔交易（含无备注收入）+ 1 条用户规则 + 总预算 + 个人余额 | 逐项还原（日期/收支/金额/类目路径/备注/支付方式/分类来源；规则与预算按既有口径写入） |
| 导出不含本地 id | 只带 `category_path`；全文件扫描无 `"id"` / `"category_id"` | 通过（换机可移植） |
| 旧格式（无 `account_balance`） | 删掉该字段后恢复 | 可正常恢复；**现有余额不被清空/覆盖** |
| 重复恢复（同库再恢复一次） | 冻结去重口径（金额+日期一致且备注归一化相同/互为子串） | 2 笔跳过；**空备注交易按冻结口径"永不判重"** → 再追加 1 笔（冻结行为，非缺陷） |
| 未知类目 | 备份中混入不存在类目路径 | 跳过并计数（1 笔），其余不受影响 |
| 空账本 | 空库导出再恢复 | 通过（0 笔、不报错；未设余额 → 导出不含 `account_balance`） |
| 非法备份（10 种） | 非 JSON / format 不符 / version 缺失或不符 / 非法日期（含 `2026-02-30`）/ 金额 0 / 非法收支类型 / 分类预算缺类目 / 余额类型非法 | 全部**解析阶段报错**，账本**零写入** |
| 恢复中途失败 | 注入"第 2 笔写入失败" | 异常抛出且**整批回滚**（交易 0 笔、规则 0 条、**余额回滚**） |
| 悬空预算往返 | 类目删除后的 SET NULL 预算记录 | 导出保留（`orphan=true`）、恢复时跳过并计数（另 2 条正常预算写入） |
| 导出确定性 | 同一账本连续两次导出 | 逐字节一致 |

## 三、无账本外传审计（`LedgerEgressAuditTests`）

1. **单网络出口清单（源码级、机器校验）**：生产代码（`ios/BookkeeperCore/Sources` + `ios/BookkeeperApp/Bookkeeper`）
   里 `URLSession` / `URLRequest(` **只出现在** `AiClients.swift`；`AiHTTP.perform` 恰好被 **6 个 AI 客户端**调用；
   端点仅 **4 条**：`/api/gateway/suggest`、`/api/gateway/budget-advice`、`/api/gateway/ask-intent`、`/chat/completions`；
   主机字面量仅 `api.deepseek.com`（客户端默认地址，可注入覆盖）；**无明文 `http://`**。
2. **请求体实测（真实字节）**：经 `AiHTTP.transportOverride` 注入传输，记录 6 个客户端实际发出的 body：

   | 能力 | 通道 | 请求体字段 |
   |---|---|---|
   | AI 记账理解 | Gateway | `{"text","kind"}` |
   | AI 记账理解 | 用户 Key 直连 | `{model,messages,temperature,response_format}`（system + user；user = 用户那句话） |
   | 预算建议 | Gateway / 直连 | `{"summary_text"}` / messages（摘要为**本地聚合数字**） |
   | 查账意图 | Gateway / 直连 | `{"text"}` / messages（就是用户那句话） |

   **反向断言**：用带标记串的本地账本（备注"账本备注-不应外传"、商户词"账本商户-不应外传"）实测，
   上述请求体**不含**备注 / 商户词 / 交易日期等账本明细字段。
3. **凭据只在请求头**：`X-Gateway-Token`、`Authorization: Bearer …`；请求体不含 Key/Token（实测断言）。
4. **导出/恢复零网络调用**：注入记录器在 `export → parse → restore` 全程记录 **0** 个请求。
5. **生产代码零日志**：`print(` / `debugPrint(` / `NSLog(` / `os_log(` / `Logger(` 在生产源码命中 **0**。
6. **依赖边界**：SwiftPM 包**无任何第三方依赖**、App 只用系统框架（无统计/广告/上报 SDK）。
7. **文件产物只在用户主动操作时产生**：写文件由系统文件选择器完成（用户选路径）；恢复只读取用户选定的文件。

## 四、测试与 CI 证据

- **Core（Codemagic macOS，真实执行）**：**150/150，0 失败**（较 iOS-7 的 134 增 16）
  - 新增 `BackupServiceTests` **11** 条：往返一致 / 不含本地 id / 旧格式保留余额 / 去重合并 / 未知类目跳过 /
    空账本 / 非法文件 10 种零写入 / 中途失败整批回滚 / 悬空预算往返 / 导出确定性 / 未知规则与预算计数。
  - 新增 `LedgerEgressAuditTests` **5** 条：单出口与端点清单 / 生产代码零日志 / 请求体实测 /
    凭据只在请求头 / 导出恢复零网络。
- **App（Codemagic macOS + iOS Simulator，真实执行）**：**53/53，0 失败**，`** TEST SUCCEEDED **`（较 iOS-7 的 47 增 6）
  - 新增 `BackupViewModelTests` **6** 条：往返 / 旧格式 / 非法文件零写入 / 取消不写库 / 合并去重 / 空余额导出。
- **本批提交与构建（失败历史如实保留）**：`f96520d`（主体）→ 构建 `6aab6fc69a4678aed7730cc6`
  （Core 失败：审计端点断言误命中文档注释）→ `78c69c6`（审计测试修复）→ 构建
  **`6aab712bc8d8f482e78c0075`**（commit `78c69c6`，10/10 步骤 success；Frozen assets / Generated contracts /
  AI contract / Schema parity / Core / App 全部通过）。

## 五、已知限制（非阻塞）

- **真机未验证**：系统文件选择器的真机交互、Keychain 存储需在真机阶段复验（本机无设备；CI 仅模拟器）。
- **备份文件未加密**：不在 iOS-8 范围（登记为后续候选，不自行扩范围）。
- **`gate_counters` 不在 iOS 导出内**：iOS 侧未实现 Stage 6.8 门禁计数；Android 解析忽略未知字段、
  iOS 解析亦忽略该字段 → 双向兼容（不阻塞跨端恢复）。
- **恢复为合并口径**（不清空原账本、不做整库替换）；重复判定沿用冻结导入去重口径（空备注永不判重）。
