# Bookkeeper · 0.1.2 UI Sync 前置整改 · 已知问题逐条状态

> 口径：本批**只处理**指令列出的 8 大项；其余（N-P5-3 / N-P5-4 / 安全锁 gone 行 / Settings 裁切 / K10·K11·N4·N5）按指令**不动**。

| 编号 | 问题（原登记） | 本批处理 | 结果 / 依据 |
|---|---|---|---|
| **K3** | Import 金额无千分位（`¥2340`） | ✅ 已修 | `ImportActivity.yuan` → `MoneyText.yuan`（`¥2,340`）；`ANDROID-CHANGES.md` §2 |
| **N-P5-1** | Budget 页金额两位小数、无千分位（`¥3520.00`） | ✅ 已修 | `BudgetActivity` 显示层改用 `MoneyText`；`BudgetService.yuan` 保持两位小数（业务摘要文本） |
| **F-P5-6** | Home 弹窗回填 `12480.00` 未登记/未统一 | ✅ 已修并登记 | Home / Profile / AiEntry / ManualEntry 回填 → `MoneyText.input`（`12480`） |
| **F-P5-1** | Budget / AI 记账页 Android 无底部导航 | ✅ 已补 | 新增 `view_bottom_nav.xml` + `BottomNav`；两页接入（当前项高亮、跳转口径同首页）；首页导航语义不变 |
| **F-P5-2** | 内容与底部导航重叠（设计侧 A3） | ✅ 已处理 | Android：导航为兄弟视图 + `applyBottomInset`（系统栏 Insets 累加），内容不被遮挡；设计侧不做重导出以外的改动 |
| **N-P5-2** | chevron 与 onClick 语义不一致（`row` 默认 `withChevron=true`） | ✅ 已修 | `SettingRows.row` 默认改为**自动**（仅 `onClick != null` 时绘制）；逐调用点核对完毕；`res/layout` 唯一手写箭头为可点击卡 |
| **K2** | Import 汇总区为纯文本、与设计卡片不一致 | ✅ 已修 | `import_summary` 卡片化（标题 + 5 行「标签 / 值」）；导入业务规则零改动 |
| **F11** | Home 头部相对 P4 前上移 1px | ✅ 已修 | 8 板头部 +1px；像素复核 Light/Dark 均为 `y=57` |
| **K6** | 画板坐标重叠 4 组 | ✅ 已复核（无需改动） | 全板两两无重叠（`overlapCount = 0`），原始输出留档 |
| **K7** | `04 · Notes` §5 旧未确定项 7 条 | ✅ 已清理 | 逐条改为已确定 / 已失效 + 依据 |
| **F8** | 其余 22 板仅有文本指纹证据 | ✅ 已补强 | 新增全板复核脚本（尺寸 / clip / 负坐标 / 越界 / 两两重叠 / 每板文本指纹），可复现 |
| **N-P5-5** | 查账四态 / 安全锁状态文案 / 门禁计数非零未出板 | ✅ 已补板 | 新增 14 板（C1–C7 × L/D）；Android 侧已完整实现（核对） |
| **K8** | AI sparkle / 微信支付宝图标 / 类目图标近似 / 品牌视觉 / 环图实现方式 | 🔶 部分 | Android 环图为自绘 `PieChartView`（无第三方依赖）；Penpot 侧品牌与类目图标近似属既有资产 + K9 平台限制，本轮未做无意义美化（详见 `RECORD.md` §4） |
| **K10 / K11 / N4 / N5** | 治理类（记录入 git / MANIFEST 缺失 / 冻结件修订方式 / 聚合值定位） | ⏸ 未处理 | 批次明确排除；**另注**：本 bundle 已自带逐文件 SHA-256 MANIFEST，可作为后续治理的输入 |
| **N-P5-3 / N-P5-4** | A3 状态演示数据 / 初始值口径 fixture | ⏸ 未处理 | 批次明确排除 |
| **N-P4-6** | Month Report 删除预算语义（Android 仍有预算卡） | ⏸ 未处理 | Owner 已接受该差异；批次未列，按「不扩大范围」保留 |
