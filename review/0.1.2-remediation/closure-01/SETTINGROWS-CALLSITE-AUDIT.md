# SettingRows.row 调用点 Chevron 审计（F-012-4 · 0.1.2 UI Sync 前置整改 Closure 01）

> 规则：`withChevron == null`（默认）时为**自动**——仅当 `onClick != null` 才绘制箭头。
> 生效值 = `withChevron ?: (onClick != null)`（`SettingRows.kt:153`）。

- 调用点总数：**27**（主代码 26 + 测试 1）
- 未显式传 `withChevron` 的调用点：**14**（全部走自动规则）
- **绘制箭头但无 `onClick` 的调用点：0**（期望 0）

| # | 文件 | 行 | withChevron 显式 | onClick | 生效箭头 |
|---|---|---|---|---|---|
| 1 | `ImportExportActivity.kt` | 51 | （未传→自动） | lambda | ✅ 有 |
| 2 | `ImportExportActivity.kt` | 60 | （未传→自动） | lambda | ✅ 有 |
| 3 | `ImportExportActivity.kt` | 64 | （未传→自动） | lambda | ✅ 有 |
| 4 | `InfoPageActivity.kt` | 81 | false | none | — 无 |
| 5 | `InfoPageActivity.kt` | 89 | false | none | — 无 |
| 6 | `InfoPageActivity.kt` | 94 | false | none | — 无 |
| 7 | `InfoPageActivity.kt` | 120 | false | none | — 无 |
| 8 | `InfoPageActivity.kt` | 124 | false | none | — 无 |
| 9 | `InfoPageActivity.kt` | 128 | false | none | — 无 |
| 10 | `InfoPageActivity.kt` | 144 | false | none | — 无 |
| 11 | `InfoPageActivity.kt` | 155 | （未传→自动） | lambda | ✅ 有 |
| 12 | `InfoPageActivity.kt` | 159 | （未传→自动） | lambda | ✅ 有 |
| 13 | `ProfileAccountActivity.kt` | 50 | false | null | — 无 |
| 14 | `ProfileAccountActivity.kt` | 61 | false | none | — 无 |
| 15 | `ProfileAccountActivity.kt` | 115 | false | none | — 无 |
| 16 | `ProfileActivity.kt` | 202 | （未传→自动） | lambda | ✅ 有 |
| 17 | `ProfileActivity.kt` | 207 | （未传→自动） | lambda | ✅ 有 |
| 18 | `ProfileActivity.kt` | 213 | （未传→自动） | lambda | ✅ 有 |
| 19 | `ProfileActivity.kt` | 219 | （未传→自动） | lambda | ✅ 有 |
| 20 | `ProfileActivity.kt` | 227 | （未传→自动） | lambda | ✅ 有 |
| 21 | `ProfileActivity.kt` | 233 | （未传→自动） | lambda | ✅ 有 |
| 22 | `ProfileActivity.kt` | 239 | （未传→自动） | lambda | ✅ 有 |
| 23 | `ProfileActivity.kt` | 245 | （未传→自动） | lambda | ✅ 有 |
| 24 | `SettingsActivity.kt` | 123 | false | none | — 无 |
| 25 | `SettingsActivity.kt` | 161 | false | none | — 无 |
| 26 | `SettingsActivity.kt` | 245 | （未传→自动） | lambda | ✅ 有 |
| 27 | `P4ProfilePagesUiTest.kt` | 117 | false | none | — 无 |

## 结论

✅ **全部调用点均满足**：凡绘制箭头的行都传入了 `onClick`（真实可点击）；
凡静态展示行（权限条目 / 锁状态 / 本机账本 / 头像 / 昵称等）均未绘制箭头。
`res/layout/` 中唯一手写箭头为 `activity_home.xml` 的「本月预算」卡（整卡 `clickable=true`），语义一致。