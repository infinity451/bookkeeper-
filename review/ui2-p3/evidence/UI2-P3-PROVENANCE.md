# UI 2.0 P3 · 证据溯源与提交状态（事实登记）

- 生成时间：2026-09-23 16:42:46
- 当前 Git HEAD：`1a272b608697fbdd225415d63d11da46c794b000`（1a272b6|2026-09-19 10:20:05 +0800|Android 0.1.1 正式冻结登记（仅文档，追加）：冻结基线 commit 0915bd6 / 0.1.1 / versionCode 2 / dist/bookkeeper-0.1.1.apk / SHA-256 8BD0E5AA…DBBE19）

## 1. 项目文档的 git 跟踪状态

| 文件 | 是否被 git 跟踪 | 说明 |
|---|---|---|
| `repo:UI-2.0-TASKBOOK.md` | False | **未被 git 跟踪**（无版本历史，仓库中只有工作区唯一副本） |
| `repo:UI-FIX-TASKBOOK.md` | False | **未被 git 跟踪**（无版本历史，仓库中只有工作区唯一副本） |
| `repo:PROGRESS.md` | True | 已跟踪，但 **UI 2.0 段落为未提交的工作区改动**（`git diff --stat` 显示 +557 行） |
| `repo:REVIEW-RULE.md` | True | 已跟踪 |

## 2. Penpot 侧

- Penpot 文件 `Bookkeeper` **不在本仓库的版本控制内**（无 git 证据）；其证据只有：
  （a）本次现场只读读取（32 板名称 / shapeId / 坐标 / 尺寸 / 文本指纹，见 `evidence/PENPOT-BOARD-TEXT-FINGERPRINTS.json`）；
  （b）2026-09-22 导出的 32 板 PNG 与 11 张对照图（`evidence/boards/`、`evidence/contact-sheets/`）。
- 现场与 2026-09-22 基准的逐板比对结果见 `evidence/PENPOT-LIVE-VERIFY-2026-09-23.md`。

## 3. 本 Bundle 中各文件的来源类型

| 类型 | 说明 |
|---|---|
| 工作区复制 | `UI-2.0-TASKBOOK.md` / `UI-FIX-TASKBOOK.md` / `REVIEW-RULE.md` / `PROGRESS-ui2-section.current.md`（PROGRESS UI 2.0 段） |
| 上游 Bundle 复制 | `UI2-SCREEN-MANIFEST.json` / `PENPOT-04-NOTES.full.txt` / `PENPOT-STRUCTURE-INVENTORY.txt` / `PENPOT-SCREENS-RAW.json` / `ANDROID-UI-EVIDENCE-FILES.txt` / `evidence/boards/*` / `evidence/contact-sheets/*`（均来自 `repo:review/ui2-final/`，**未修改上游**） |
| 现场只读抽取（本次） | `PENPOT-BOARD-TEXT-FINGERPRINTS.json` / `PENPOT-LIVE-VERIFY-2026-09-23.md` / `PENPOT-LIVE-FINGERPRINT-SUMMARY.md` |
| 本次生成 | `UI2-P3-BOARD-LIST.md` / 本文件 / `UI2-P3-KNOWN-ISSUES.md` / `CANONICAL-SNAPSHOT-AND-AMOUNT-SPEC.md`（任务书摘录） |

> ⚠️ **无 git 版本可比对**：UI 2.0 的 P3 记录与两份任务书都**没有提交到 git**，因此无法用「提交历史」证明 P3 当时的状态；
> 本 Bundle 的时间证据来自**文件修改时间 + 会话内产出物 + Penpot 现场一致性**，属**弱于 commit 的证据**（见 limitations）。