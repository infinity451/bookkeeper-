# UI 2.0 P3 · 已知问题与未修复事项（Freeze 时状态）

> **本文件只记录事实与当前决策，不含任何修复动作。** 以下问题在本 Freeze 时**全部仍未修复**。
> 来源：`repo:review/ui2-final/` 的「已知事项」（2026-09-22 取证）+ 本次（2026-09-23）现场复核。

| # | 问题 | 事实与证据 | 状态 |
|---|---|---|---|
| **K1** | **类目命名与 Android 真实类目不一致**：`流水 Ledger`（Light/Dark 副标题各 1 处）与 `首页 Home`（默认 / 部分关闭 × L/D，共 4 处）出现 **「食品餐饮」**；另有「娱乐游戏」「收入」等写法 | Android 真实一级类目见 `reference/android/…CategorySeed.kt`（餐饮 / 交通出行 / 购物消费 / 居住缴费 / 娱乐休闲 / 医疗健康 / 学习工作 / 人情往来 / 其他 / 工资薪酬 …），**无「食品餐饮」**；同板自相矛盾（午餐=食品餐饮，瑞幸咖啡=餐饮） | **未修复**（属已 CLOSED 的 P3-C/D 板） |
| **K2** | **Import 汇总块的视觉表达差异**：Android `activity_import.xml` 的 `import_summary` 是**纯文本块（15sp、无卡片）**，Baseline `账单导入 · 预览` 用 `surface` 卡片承载 5 行 | Android 布局原文见 `reference/android/…activity_import.xml` | **未修复**（Executor 记为「与 Baseline 其他页面卡片语言一致，有意保留」） |
| **K3** | **Android Import 金额格式与其它页不一致**：`ImportActivity.yuan()` 无千位分隔（`¥2340`），而 Home / Ledger / My 有（`#,##0`） | `reference/android/…ImportActivity.kt` | **未修复**（Android 侧问题；Baseline 统一按 Amount Spec 写 `¥2,340`） |
| **K4** | **`预算 Budget` 板与 Canonical Snapshot 不一致**（本轮取证新发现）：板上为 **`已用 42%` / `¥3,000` / `¥1,280 / ¥3,000`**，分类预算 `¥420 / ¥800`、`¥60 / ¥60`、`¥0`；且含**静态 AI 建议示例文案** | Canonical 规定：总预算 ¥8,000 / 已使用 ¥3,520 / 使用率 44% / 剩余 ¥4,480；Android `BudgetActivity` 的真实交互是**用户点击「生成调整建议」后**才产生文字 | **未修复**（该板不在 P3-A～F 范围） |
| **K5** | **`月报` 与 Home 的预算使用率不一致**：月报板 `预算使用 43%`（+「¥3,520 / ¥8,000」），Home 板 `预算使用 44%` / `使用率 44%` | 现场文本指纹与 ui2-final §7 抽检一致 | **未修复**（月报不在 P3-A～F 范围） |
| **K6** | **画布坐标重叠 4 组**：`月报 Light ↔ 首页·部分关闭 Light`（440,0）、`流水 Light ↔ 首页·全部关闭 Light`（880,0）及对应 Dark（y=900） | `reference/UI2-SCREEN-MANIFEST.json` 的 x/y 字段 | **未修复**（逐板导出不受影响；仅画布阅读互相遮挡） |
| **K7** | **`04 · Notes` §5「仍未确定的设计项」7 条**：余额调整弹窗 / 记账确认页未做；「我的」二级页未做；月报「收入」「总览」内容未确定；导入空态之后的结果界面未确定（现由 Android 实现支撑）；「我的」ID / 昵称占位值；分类色无 Android token；参考图记账九宫格 8 项与 `CategorySeed` 未逐项核对 | `reference/PENPOT-04-NOTES.full.txt` | **未解决（登记）** |
| **K8** | **其他遗留（`PROGRESS.md` UI 2.0 记录）**：2 处 emoji 作正式品牌图形（首页标记 / 我的头像）；`deprecated` 标记在 Penpot 不可行（以「引用归零 + 清单」替代）；AI「解析」按钮闪光装饰图标未补；微信 / 支付宝图标为抽象近似；「生活用品」书本、「教育」学士帽为近似；环图依赖 `createShapeFromSvg` 绕行（非原生 Path）；Home 默认态第 4/5 条流水行在画板下边界外（`clipContent` 裁切）；首页 Light「画板外彩虹残留」逐板导出无法证实/证伪 | `PROGRESS.md` UI 2.0 段 + `reference/PENPOT-04-NOTES.full.txt` | **未修复 / 未解决（登记）** |
| **K9** | **Penpot 技术限制 7 条**：`Path.content` 不可写；`createShapeFromSvg` 产物不可重挂载；跨页 `appendChild` 禁止；`File.name` 只读；`export_shape` 仅单画板；插件标签页会被浏览器冻结；`delete + clone` 整行重建不可靠 | `reference/PENPOT-04-NOTES.full.txt`、`PROGRESS.md` | **未解决（工具限制）** |
| **K10** | **溯源限制（本次新登记）**：UI 2.0 的 P3 记录与两份任务书**均未提交 git** → 无版本历史可用 | 见 `evidence/UI2-P3-PROVENANCE.md` | **未解决**（本 Freeze 只能提供工作区快照 + 现场一致性） |
| **K11** | **P3 无第三方 Reviewer 结论**：在 `repo:Reviewer.md`（快照 2026-09-23 16:05:54 / 333,557 bytes / SHA-256 `B03F6E2538058BCAEC4ACF758C5B62AE…`）中**未检索到针对 Penpot UI 2.0 P3 的评审条目**；其中的「UI 2.0」字样均属 **Android 0.1.1** 的阶段描述（P2/P3/P4）或 Freeze Bundle 复核记录 | 见 `evidence/UI2-P3-REVIEWER-STATUS.md` | **未解决**（Executor 自述 ≠ 验收） |

---

## 本次现场复核（2026-09-23）新增的事实观察（非缺陷）

1. **Penpot 现状与 2026-09-22 基准完全一致**：32/32 板的名称、`shapeId`、坐标、尺寸逐项相同。
2. **Light / Dark 文本指纹完全相同**（同名板 `textFnv` 相等，如月报 L/D 均为 `4e82da210adc9874`）—— 与「Dark 由 Light 映射生成」的既有记录相符。
3. **36 项 P3-A～F 关键断言全部为 true**（含 `homeRecent5 = 5`、`aiParseNotOneKey = true`、`ledgerNoKeywordSearch = true`、`importNoDrag = true` 等），详见 `evidence/PENPOT-LIVE-FINGERPRINT-SUMMARY.md`。
