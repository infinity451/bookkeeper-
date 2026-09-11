# Stage 6.8 · 门禁本地计数（证据与边界说明）

> 依据：2026-09-12 领导裁决（批准"仅设备本地计数"用于门禁 B 客观取证）——
> 完整裁决记录见 `STAGE6-DECISIONS.md`「门禁计数裁决」；`BLOCKED.md` 第 4 条据此解除。
> **本机制不改变任何门禁指标、分子、分母**（§4.1 口径逐字不变）。

## 一、只记录什么（最终实现 = 4 个整数）

| 计数键 | 含义 | 与 §4.1 的关系 |
|---|---|---|
| `confirm_shown` | AI 入口 confirm 卡片**展示次数** | = AI 比率的**分母**（含最终放弃/离开） |
| `confirm_saved` | 在该卡片中**完成保存**的次数（接受默认候选或改选类目后保存均计入） | = AI 比率的**分子** |
| `confirm_abandoned` | 卡片展示后**未保存**就离开/被新解析替换的次数 | **仍留在分母内**，按口径单列 |
| `ai_error` | AI 不可用（`error` 态）次数 | **不进分母**，单列 |

存储位置：本机 `SharedPreferences`（`bookkeeper_gate_counters`），**只有这 4 个 int**。

**明确不记录**：金额、商户、备注、类目、交易 id、账务正文、逐次事件时间序列、设备标识、位置、
联系人等任何敏感或账务明细；也**没有**任何网络上报。

## 二、每日有效记账数怎么来（不新增计数器）

§4.1 的"每人 ≥20 笔（未删除的有效交易）"与"连续 7 天每天至少 1 次使用"中的**记账部分**，
直接由**参与者主动导出的账本**派生：

- 导出文件 `transactions[].tx_date` → 按日计数 = 当天有效记账笔数；
- 导出只包含**当前库里仍存在的交易** → **天然排除已删除记录**（§4.1"删除的记录不计"）；
- 20 笔 = 观察期内导出文件中交易条数；同一笔被编辑不新增行 → 不重复计。

> 不另设"每日计数器"的原因：两套数据容易对不上；账本本身已是权威且删除感知的来源。

## 三、如何交给 Reviewer（用户主动、本地）

1. 参与者打开「数据」页 → 「导出账本到文件」→ 文件里多出一个 `gate_counters` 字段：

   ```json
   "gate_counters": { "confirm_shown": 12, "confirm_saved": 10,
                      "confirm_abandoned": 2, "ai_error": 1 }
   ```

2. Reviewer 直接用该字段计算 `confirm_saved ÷ confirm_shown`，并核对
   `confirm_saved + confirm_abandoned ≤ confirm_shown`；
3. 「数据」页同时**只读展示**这 4 个计数，便于 Reviewer 在设备上当场核对（无需导出也可看）。

## 四、恢复（导入备份）时的行为

`gate_counters` 是**本机观测值**，恢复备份时**忽略**（不跨设备搬运），仅账务数据（交易/规则/预算）按既有口径合并；
该行为有单测覆盖。

## 五、验证（可执行证据）

| 验证点 | 用例 | 结果 |
|---|---|---|
| 计数初值为 0、各自独立累加 | `GateCountersTest.countersStartAtZeroAndIncrementIndependently` | 通过 |
| 导出 JSON **恰好 4 个整数键**、类型为整数 | `GateCountersTest.exportedJsonContainsExactlyFourIntegerKeys` | 通过 |
| 存储里**不存在** 4 个计数器以外的键（无账务类内容） | `GateCountersTest.storeContainsNoLedgerLikeContent` | 通过 |
| 卡片展示计入分母、保存计入分子 | `GateCounterFlowTest.confirmCardShownThenSavedCountsAsNumeratorAndDenominator` | 通过 |
| 未保存离开 → 放弃单列且**仍在分母** | `GateCounterFlowTest.leavingWithoutSavingCountsAsAbandonedButStaysInDenominator` | 通过 |
| 重新解析替换未保存卡片 → 计放弃、展示次数累加 | `GateCounterFlowTest.reparseReplacesUnsavedCardAndCountsPreviousAsAbandoned` | 通过 |
| AI 不可用 → 单列且**不进分母** | `GateCounterFlowTest.aiErrorIsCountedSeparatelyAndNotInDenominator` | 通过 |
| 导出带门禁计数、恢复忽略计数 | `BackupServiceTest.exportCarriesGateCountersAndRestoreIgnoresThem` | 通过 |

Android 默认全量：**144 tests / 0 failures / 0 errors / 4 skipped**（门禁计数新增 8 条：计数 3 + 流程 4 + 备份 1）。

## 六、边界复核（逐条对照裁决）

| 裁决边界 | 实现情况 |
|---|---|
| 只记录门禁所需数量/日期，不记录账务正文或敏感明细 | ✅ 仅 4 个 int；存储键集合有单测断言 |
| 不上传、不埋点、不进入 Gateway | ✅ 仅 SharedPreferences 读写；无任何网络代码改动 |
| 不新增统计 SDK | ✅ 无新依赖（依赖白名单未变） |
| 不修改门禁指标/分子/分母 | ✅ 仅新增"记录手段"，`STAGE6-6.8-GATE-RECORD-TEMPLATE.md` §2.1 指标表逐字未改 |
| 展示入分母、保存入分子、放弃留在分母、error 单列 | ✅ 见 §一 表与 §五 用例 |
| 每日有效记账数用于 7 天与 20 笔核对 | ✅ 由导出账本 `tx_date` 派生（删除感知） |
| 计数可通过用户主动导出的本地数据提供给 Reviewer | ✅ 导出文件 `gate_counters` + 「数据」页只读展示 |
| 最小实现、不扩展其他统计能力 | ✅ 无细分计数（如"接受默认 vs 改选类目"不单独计数）、无事件日志、无时间序列 |
