# iOS-0 独立审查请求（送审记录）

> 用途：iOS-0 的独立审查请求正文（供固定 Reviewer 会话 `bookkeeper ai-review` 使用）。
> 为什么单独成文：该 Reviewer 会话是 Claude Code 的 **background agent**，执行者无法用
> `claude --resume <id> -p` 直接把请求投递进去（CLI 会拒绝：session is currently running as a
> background agent），因此请求正文以文件形式固定下来，便于人工 attach 后粘贴，且留作送审记录。
>
> 送审 baseline：`34fa2f5`（证据补录 commit `896e639`）；Reviewer 会话 id：`a0611e88-4bbf-49b1-b983-9333d667403e`。

---

（以下为**可直接粘贴**的审查请求正文）

【独立审查请求 · Bookkeeper iOS-0 验收】

你的角色：独立 Reviewer（不是执行者）。请独立核查，不要轻信执行者结论；按 P0/P1/P2/P3 分级；只报告问题与最小修复方案，不要修改任何文件。

审查对象（**只读**，请勿修改）
- 仓库：`D:\Learn\bookkeeper`
- 审查 baseline：commit `34fa2f5`（master，已推送私有远端 `infinity451/bookkeeper-`）
- 证据 commit：`896e639`（仅证据/进度文档）
- 任务书：`IOS-TASKBOOK.md` v1.1 §四（iOS-0 = 工程骨架与基础设施）
- iOS-0 证据：`IOS-0-EVIDENCE.md`、`evidence/ios-0/ci-34fa2f5-core-step.log`
- 进度：`PROGRESS.md`（「iOS 阶段」小节）

请独立核对的点

1) **是否越界**：iOS-0 只允许"工程骨架 + 依赖登记 + 自检框架"，是否混入 iOS-1 及以后的功能实现（数据层/账务逻辑/导入/AI 等）。

2) **冻结纪律**：是否改过 `TASKBOOK.md` / `STAGE6-TASKBOOK.md` / Stage 1-5 冻结材料 / 跨端金标 / `builtin_rules.json` / Android 0.1.0 / Web 冻结实现 / Gateway。请用 `git log` / `git show` 自查 commit：`8a02e47`、`eb160ae`、`bacfed3`、`34fa2f5`、`896e639`。

3) **`34fa2f5` 的三文件修复是否"正确且最小"**：
   - 新增 `ios/BookkeeperCore/Sources/BookkeeperCore/BookkeeperResources.swift`（core 模块暴露 core bundle 的 `builtinRulesURL`）
   - `ios/BookkeeperCore/Tests/BookkeeperCoreTests/FrozenAssetIntegrityTests.swift`（两条 bundle 断言改用 core 访问器；两条冻结哈希断言改用内容等价判定）
   - `ios/BookkeeperCore/Tests/BookkeeperCoreTests/RepoPaths.swift`（新增 `matchesRecordedHash(fileAt:expected:)`：原样/LF/CRLF 三形态任一命中；新增 `normalizedCRLF(fromLF:)`；避免局部变量 `data` 遮蔽同名静态方法）
   重点判断：是否只影响"测试取数与判定"、有没有放宽验收（尤其 `matchesRecordedHash` 是否会让**真实内容改动**仍然失败）。

4) **真实 macOS CI 证据是否成立**（不要只看结论）：
   - 环境：Codemagic 免费 **Mac mini M2**，workflow `bookkeeper-ios-core`，分支 `master`，commit `34fa2f5`
   - 日志：`evidence/ios-0/ci-34fa2f5-core-step.log`（36 行）
   - 编译：`Build complete! (16.74s)`；`BookkeeperCore` / `BookkeeperCoreTests` / runner 编译链接成功
   - 测试：日志逐条 `[1/10]…[10/10] Testing …`（CategoryTreeCrossEnd 6 + FrozenAssetIntegrity 4）；全日志无 failure/error/XCTAssert
   - 退出码：CI 该步骤为 `set -e` + 末条命令 `swift test --parallel` ⇒ 步骤通过即 `swift test` 退出 0；**对照证据**：第 2 次构建（`eb160ae`）4 条断言失败时同一步骤确实失败
   - 明确说明：日志末行 `✔ Test run with 0 tests in 0 suites passed after 0.001 seconds.` 是 **swift-testing** 的空汇总（同段日志有 `◇ Test run started.` 与 `Testing Library Version: 1902`）；本项目 10 项均为 `XCTestCase`，故 swift-testing 侧必然 0/0 —— **它不构成"XCTest 未执行"的证据**。请独立判断该论证是否成立。
   - 也请评估：`swift test --parallel` 下不打印经典 `Executed N tests, with 0 failures` 汇总行这一限制，是否削弱"10/10 通过"的结论强度。

5) **冻结资产零改动是否可证**：`verify_frozen_assets.py` 在 CI 干净克隆下 **18 通过 / 5 SKIP（`testdata/`、`samples/` 按任务书 §6.3 不得入库）/ 0 失败**；本地 23 通过。若你认为 SKIP 削弱证据，请给出理由与最小修复建议。

6) **输出**：结论（iOS-0 通过 / 有条件 / 不通过，并明确"是否允许进入 iOS-1"）+ P0/P1/P2/P3 清单（每条含文件/行号或日志行证据 + 最小修复建议）+ 证据链是否充分的判断 + 你无法确认的点。

7) **边界确认**：SwiftUI 应用目标（`Bookkeeper.xcodeproj`）尚未创建 ⇒ 模拟器启动、真机、签名、TestFlight 均**未验证**；CI 中 `App (SwiftUI)` 步骤为 SKIPPED（预期）。请确认该边界是否被如实记录。
