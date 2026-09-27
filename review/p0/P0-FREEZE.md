# P0 Freeze Record

- Freeze 时间：2026-09-22 18:27:33 +08:00
- 仓库：D:\Learn\bookkeeper
- 当前 Git HEAD：`1a272b608697fbdd225415d63d11da46c794b000`
- 当前分支 / tags：`master` / tags = []

## P0 对应历史 commit / 范围

| 项 | 值 |
|---|---|
| P0 起始（任务书入库） | `9e25527`（2026-09-17 23:35:56 +0800） |
| P0 收口 | `4b2de9f`（2026-09-17 23:38:26 +0800） |
| P0 基线（上一版） | `427db10` 内容基线 `8197656`（Android 0.1.0） |
| P0 之后最近的阶段提交 | `3fc08b4`（v4.2 追认，2026-09-18）/ `0915bd6`（P5 收口，2026-09-19） |
| P0 范围内改动 | 仅文档 + 证据目录；`git diff 427db10..4b2de9f -- android/` 只有 build.gradle.kts 注释 |

## Bundle 规模

- 文件总数：19
- `reference/`：11 个
- `evidence/`：7 个
- 根目录文档：1 个

## 完整性校验

- 聚合 SHA-256（对下表 19 个文件按相对路径排序、拼接 `path:sha256` 后取 SHA-256）：`A18AB48A157B65DBF40419175DCBDCAF8576F6581B637E6AFD2FBBA98BE9589C`
- 逐文件 SHA-256 见 `P0-MANIFEST.json`（内容一致）。
- **自引用排除**：`P0-MANIFEST.json` 与 `P0-FREEZE.md` 为本次生成的自引用文件，不纳入下表与聚合哈希；如需校验，请直接用 `sha256sum` / `Get-FileHash` 计算这两个文件。

| 相对路径 | 类型 | 来源 | 大小(bytes) | SHA-256(前 16) |
|---|---|---|---|---|
| `evidence/baseline-0.1.0-tests.log` | test-log(P0) | byte copy of repo evidence/android-0.1.1/baseline-0.1.0-tests.log (introduced by 4b2de9f) | 4621 | `3D86160E30A32780` |
| `evidence/baseline-test-classes-427db10.md` | recompute | generated in this task (git ls-tree at 427db10) | 3458 | `E56DFD9FFAEB3A91` |
| `evidence/evidence-README.at-P0.md` | evidence-index(P0) | git show 4b2de9f:evidence/android-0.1.1/README.md | 1846 | `686386B693D85AF3` |
| `evidence/git-p0-commits.md` | git-evidence | generated in this task (read-only git commands) | 24241 | `019AFF5BED6F5DC8` |
| `evidence/git-progress-at-P0.md` | progress-at-P0 | git show 4b2de9f:PROGRESS.md (evidence copy) | 130242 | `7A9B5141D78BF615` |
| `evidence/p0-recompute-2026-09-22.md` | recompute | generated in this task (SHA-256 / status checks) | 7115 | `3C1E80F0B1AFAADF` |
| `evidence/p0-section-vs-current.md` | diff-evidence | generated in this task (byte compare of P0 section) | 310 | `757426C62A66B10B` |
| `P0-REVIEW-BUNDLE.md` | entry-doc | authored in this task | 23438 | `AF2A8E029E2958C1` |
| `reference/ANDROID-0.1.1-TASKBOOK.v4.1-at-P0.md` | frozen-taskbook | git show 4b2de9f:ANDROID-0.1.1-TASKBOOK.md | 31672 | `AB0B63460D63A836` |
| `reference/ANDROID-0.1.1-TASKBOOK.v4-original-commit.md` | frozen-taskbook | git show 9e25527:ANDROID-0.1.1-TASKBOOK.md | 30107 | `FBBE2F1C417924FE` |
| `reference/android-app-build.gradle.kts.at-baseline-427db10.txt` | build-config | git show 427db10:android/app/build.gradle.kts | 5053 | `0C7CA808369C1E87` |
| `reference/android-app-build.gradle.kts.at-P0-4b2de9f.txt` | build-config | git show 4b2de9f:android/app/build.gradle.kts | 5292 | `849BF599323445FD` |
| `reference/code-at-baseline/427db10.BudgetService.kt.txt` | code | git show 427db10:.../core/budget/BudgetService.kt | 12161 | `57B126569CD8BD1C` |
| `reference/code-at-baseline/427db10.CategorySeed.kt.txt` | code | git show 427db10:.../core/category/CategorySeed.kt | 4363 | `62D1E92F7B2398CD` |
| `reference/code-at-baseline/427db10.LedgerModels.kt.txt` | code | git show 427db10:.../core/model/LedgerModels.kt | 4078 | `1FFE34127C9CBBCF` |
| `reference/PROGRESS.at-P0.full.md` | progress-at-P0 | git show 4b2de9f:PROGRESS.md | 130242 | `7A9B5141D78BF615` |
| `reference/PROGRESS-p0-section.at-P0.md` | progress-p0-section | extracted from git 4b2de9f:PROGRESS.md | 4873 | `2CC1D565B634C6B3` |
| `reference/PROGRESS-p0-section.current.md` | progress-p0-section-current | extracted from working-tree PROGRESS.md | 4874 | `BDC377BE0877C0D9` |
| `reference/REVIEW-RULE.md` | project-rule | copy of repo REVIEW-RULE.md (unchanged since P0) | 12495 | `B50CE646722677FE` |

## 已确认项

1. P0 在 `4b2de9f` 收口，前置 `9e25527`；两者均已入库。
2. P0 未改动任何 Android 源码 / 测试 / 资源（仅 build.gradle.kts 注释差异，且该差异来自更早提交 `3dfef33`）。
3. P0 的 4 项产物存在且由 `4b2de9f` 引入（任务书 v4.1、PROGRESS、evidence README、基线日志）。
4. 基线 APK `dist/bookkeeper-0.1.0.apk` 的 SHA-256 本次复算与登记值一致。
5. P0 归档的 2 个文件自 P0 以来未被修改。
6. 当前 PROGRESS 的 P0 节与 P0 当时**正文逐字一致**（仅标题层级 H3→H4）。
7. 基线测试**类文件数** = 42，可从 git 独立复算并与 P0 记录相符。
8. P0 产物被下游 P1 Review 引用为基线（`Reviewer.md` P1 条目「基线」行）。

## 无法确认项

1. P0 基线测试的 **198 tests / 0 failures / 0 errors / 4 skipped** 无法独立复算（无 per-test 报告）。
2. 4 个 skipped 用例的具体名单无法核对。
3. **没有** P0 阶段的 Reviewer 结论（Android 0.1.1 的 Review 从 P1 开始）。
4. P0 **没有专属验收条款**，因此无法判定「P0 是否达到验收」。
5. P0 参考稿核查（3 个 PNG、其中 2 个字节相同）无哈希清单留存。
6. 工具链 / 模拟器状态核查只有 P0 自述，无独立日志。
7. 两份 UI 任务书未被 git 跟踪，无历史版本可比对。

---

**本次 Freeze 仅冻结 P0 Review 证据，不代表 P0 已通过 Reviewer 或 Owner 验收。**