# P4-0 · Android 证据对应说明（只读摘录）

- 源文件：`repo:android/app/src/main/java/com/bookkeeper/app/ui/BudgetActivity.kt`（完整副本见本目录 `BudgetActivity.kt`）
- 关键方法：`requestAdvice()` 起始于第 314 行

## 1. requestAdvice() 原文（摘录，第 314–340 行）

```kotlin
    private fun requestAdvice() {
        adviceButton.isEnabled = false
        adviceView.text = getString(R.string.budget_advice_loading)
        val today = LedgerUiDependencies.todayOverride ?: LocalDate.now()
        runAsync {
            val result = runCatching {
                BudgetService.budgetAdvice(dao, dao.catalog(), today, adviceClient)
            }
            runOnUiThread {
                adviceButton.isEnabled = true
                result.fold(
                    onSuccess = { advice ->
                        adviceView.text = when (advice.status) {
                            "ok" -> getString(R.string.budget_advice_heading) + "\n" +
                                advice.advice.orEmpty()
                            "empty" -> getString(R.string.budget_advice_empty)
                            else -> getString(
                                R.string.budget_advice_error, advice.error ?: advice.errorCode.orEmpty(),
                            )
                        }
                    },
                    onFailure = {
                        adviceView.text =
                            getString(R.string.budget_advice_error, it.message ?: "")
                    },
                )
            }
        }
```

## 2. values/strings.xml 相关字符串（逐字）

```xml
<string name="budget_advice_button">生成调整建议</string>
<string name="budget_advice_loading">正在请求建议…</string>
<string name="budget_advice_heading">AI 建议（仅文字，不修改预算与账务）：</string>
<string name="budget_advice_error">建议不可用：%1$s</string>
<string name="budget_advice_empty">尚未设置预算，无法生成调整建议</string>
<string name="budget_privacy_note">建议只发送当月聚合预算摘要（不含单笔交易、备注、商户与支付方式）；建议仅作参考，不自动修改任何数据。</string>
```

## 3. layout/activity_budget.xml 中建议区控件（逐字）

```xml
android:id="@+id/budget_advice_button"  <- 2
android:text="@string/budget_advice_button" />  <- 2
android:id="@+id/budget_advice_text"  <- 2
```

## 4. 与 Penpot 修改的对应关系

| Android 真实能力 | Penpot P4-0 修改 |
|---|---|
| 建议文本视图**初始为空**（仅按钮可点） | **删除**两行虚构的已生成建议（4 个文本对象） |
| 按钮 `budget_advice_button` =「生成调整建议」，点击后才请求 | **新增** `btn-生成调整建议`（118×32，样式取自同页 `btn-添加预算`） |
| 点击后：`budget_advice_loading`「正在请求建议…」→ 成功 / `budget_advice_empty` / `budget_advice_error` | **未出板**（瞬时状态；本次只表达「待生成 + 点击生成」） |
| 按钮为 `UiSecondaryButton`（次级按钮） | 新按钮为次级样式（圆角 14、ink 文案，无主色填充） |
