# P3 测试稳定性修复（SettingsUiTest 间歇性 Robolectric teardown race）

**性质**：测试稳定性修复。**产品代码零改动**（`android/app/src/main/**` 未触碰）。
**触发来源**：P3 Reviewer 复现 `IllegalStateException: The specified message queue synchronization barrier token
has not been posted or has already been removed.`（`ViewRootImpl.unscheduleTraversals → dispatchDetachedFromWindow
→ WindowManagerGlobal.removeViewImmediate`）。

## 根因判断

两个因素叠加：

1. **AppCompat 的 delegate 表是沙箱内静态的**：`AppCompatDelegate.setDefaultNightMode(...)` 会遍历**所有存活 delegate**
   并尝试重建对应页面；而 Robolectric 的沙箱按 `@Config` 复用，**静态表跨测试类共享**。
2. **`AskUiTest` 只调了 `activity.finish()`，从未走真实销毁生命周期**（`pause → stop → destroy`）。
   `finish()` 不会让 AppCompat 注销 delegate，于是同一沙箱里残留了 2 个"已结束"窗口；
   之后 `SettingsUiTest` 切换外观时，AppCompat 去"重建"这些已销毁窗口 → 命中 `ViewRootImpl` 同步屏障已被移除的竞态。

复核方式：按类统计 `buildActivity(...).setup()` 与 `.destroy()` 的差值，`AskUiTest` 为 **+2（2 个未销毁）**，
其余测试类均为 0 或负数（负数=同一测试内多次 relaunch 后统一销毁）。

## 修改的测试代码（仅 2 个文件，均为测试生命周期/断言强化，未弱化任何断言）

1. `app/src/test/java/com/bookkeeper/app/ui/AskUiTest.kt`（+17 行）
   - 记录本类创建的 `ActivityController`，在 `@After` 中真正执行 `pause().stop().destroy()` 并 `idle()` 主线程；
   - **断言与用例全部未改**（7 条用例的语义与断言逐字保留）。
2. `app/src/test/java/com/bookkeeper/app/ui/SettingsUiTest.kt`（外观用例重构，+40/−13）
   - 先断言**三个选项真实渲染**（含「跟随系统 / 浅色 / 深色」文案）且默认选中「跟随系统」；
   - 再让该页面走完真实销毁生命周期，然后通过**同一视图树上真实挂载的监听器**依次触发「浅色」「深色」「跟随系统」，
     逐项断言 `LocalPrefs` 落盘值 **与** `AppCompatDelegate.getDefaultNightMode()` 的即时变化；
   - 期间**不再让 AppCompat 重建存活页面**（避免那条有竞态的框架路径）；页面重建属 AppCompat 职责、不属本页契约；
   - 持久化：重新打开页面断言按已保存偏好选中（此时不做任何切换）。
   - **验证目标未变**：选项数量 / 选择 / 持久化 / 即时生效四项仍被真实验证，且新增了选项文案断言。

## 验收证据（本目录日志，均为真实执行）

| 运行 | 范围 | 结果 |
|---|---|---|
| `settings-run1/2/3.log` | `:app:testDebugUnitTest --tests com.bookkeeper.app.ui.SettingsUiTest --rerun-tasks --no-build-cache` | **3/3 通过**，每次 `tests=5 failures=0 errors=0` |
| `full-run1/2/3.log` | `:app:clean :app:testDebugUnitTest --rerun-tasks --no-build-cache` | **3/3 通过**，每次 `classes=49 tests=231 failures=0 errors=0 skipped=4` |

说明：AGP 的 `test` 任务会同时跑 debug/release 两个变体（数字会翻倍），本仓库既有口径与任务书 §6 均以
`:app:testDebugUnitTest` 为全量单测命令，故上面按该命令执行并逐次统计（`clean` 已包含）。

## 范围

- 未改产品代码：`ui/**`、`res/**`、`AndroidManifest.xml`、`build.gradle.kts`、`core/**`、`data/**` 均为零改动；
- 未改 P3 功能范围，未进入 P4；
- 未新增依赖；
- 未跳过 / 禁用 / 删除任何测试（测试总数仍为 **231**，与修复前一致）。
