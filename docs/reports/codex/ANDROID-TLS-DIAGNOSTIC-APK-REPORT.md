# Android TLS 登录诊断 APK · 实施报告

| 字段 | 值 |
|---|---|
| 日期 | 2026-10-17 (+08) |
| 分支 | `codex/work` |
| 诊断构建 | `BK-TLSDIAG-20261017-A` |
| 版本 | `0.1.2-tlsdiag.1` / versionCode `4` |
| API 地址 | `https://bookkeeper.windts.com`（443） |
| 诊断 APK | `dist/bookkeeper-0.1.2-tlsdiag.1.apk` |
| APK SHA-256 | `674199AD186C5E3F0EADCFD7C5CBE346CD3E07323D7A55CDB2BEC316CE6CE70D` |
| APK 大小 | 3,046,888 B |
| 签名 | `CN=Bookkeeper Internal Test`；证书 SHA-256 `0778F7707A62991D9E07C47F0F19F7727BB0039CA1C1A8BF78A988EB87385E01` |
| 生产后端/服务器 | **未修改、未部署、未访问注册/登录接口** |

## 1. 设计

- 诊断构建只在显式传入 `-PdiagnosticMode=true` 时启用，正式包仍为默认 0.1.2/3。
- 诊断包使用唯一构建标识 `DIAGNOSTIC_BUILD_ID`，并展示实际 `BACKEND_BASE_URL`。
- `NetworkDiagnostics` 记录最近一次账号请求的操作、方法、目标路径、阶段、HTTP 状态、可用 TLS cipher/peer、异常类型/message/cause 链和完整堆栈。
- 诊断信息只保存在内存中，不自动上传；页面提供“复制诊断信息”和“清空诊断”。
- 不记录密码、Token、Authorization、完整请求体或响应体；报告格式化时还会脱敏邮箱、Bearer、password/token/access_token 字段。
- 不修改 API 地址，不关闭证书校验，不增加明文 HTTP 例外，不增加自定义 TrustManager，不修改后端。

## 2. 改动文件

- `android/app/build.gradle.kts`：诊断构建参数、versionCode 4、构建标识和 BuildConfig 字段。
- `android/app/src/main/java/com/bookkeeper/app/core/account/NetworkDiagnostics.kt`
- `android/app/src/main/java/com/bookkeeper/app/core/account/HttpAccountApi.kt`
- `android/app/src/main/java/com/bookkeeper/app/ui/AccountDiagnosticPanel.kt`
- `android/app/src/main/java/com/bookkeeper/app/ui/AccountLoginActivity.kt`
- `android/app/src/main/java/com/bookkeeper/app/ui/AccountRegisterActivity.kt`
- `android/app/src/main/res/values/ids.xml`
- 新增对应单元测试：
  - `NetworkDiagnosticsTest`
  - `HttpAccountApiTest.failureReportRecordsPathAndStatusWithoutCredentials`
  - `AccountDiagnosticPanelTest`

## 3. 测试与构建

诊断构建参数下执行：

```text
.\gradlew.bat :app:testDebugUnitTest \
  -PdiagnosticMode=true \
  -PdiagnosticBuildId=BK-TLSDIAG-20261017-A \
  --rerun-tasks --no-daemon
```

结果：**62 个测试类 / 299 项测试 / 0 失败 / 0 错误 / 4 跳过**。

说明：第一次全套执行出现一个既有 `SettingsUiTest` 的 Robolectric/AppCompat 生命周期竞态失败（`MessageQueue synchronization barrier`）。该测试单独复跑通过，随后全套 `--rerun-tasks` 复跑通过；该失败与本次账号/TLS 代码无关。

Release 构建：

```text
.\gradlew.bat :app:assembleRelease \
  -PdiagnosticMode=true \
  -PdiagnosticBuildId=BK-TLSDIAG-20261017-A \
  -PbackendBaseUrl=https://bookkeeper.windts.com \
  --rerun-tasks --no-daemon
```

结果：**BUILD SUCCESSFUL**，`lintVitalRelease` 通过。

APK 内容核验：

- `BACKEND_BASE_URL = "https://bookkeeper.windts.com"`
- `DIAGNOSTIC_MODE = true`
- `DIAGNOSTIC_BUILD_ID = "BK-TLSDIAG-20261017-A"`
- `VERSION_NAME = "0.1.2-tlsdiag.1"`, `VERSION_CODE = 4`
- dex 中无 `:8443`、无 `10.0.2.2`
- `network_security_config` 仍为 `cleartextTrafficPermitted=false` 的基线与原有本地例外
- APK 签名证书 SHA-256 与 F3B7 完全一致

## 4. 安装覆盖与数据保留

诊断包与 F3B7 使用相同的：

- applicationId：`com.bookkeeper.app`
- 签名证书：`0778F7707A62991D9E07C47F0F19F7727BB0039CA1C1A8BF78A988EB87385E01`
- 诊断版本 versionCode 4 高于 F3B7 的 3

因此，如果手机上的现有包也是 `com.bookkeeper.app` 且使用该签名，正常覆盖安装/更新可以保留应用数据。**不要卸载现有 App。** 如果安装器报告签名不一致或包名不同，应停止并报告；本任务不授权卸载或清空数据。

手机实际安装包身份仍未核验；同版本号/同签名也不能单独证明之前安装的包就是 F3B7。

## 5. 朋友测试步骤

1. 在不卸载现有 App 的前提下安装/更新 `dist/bookkeeper-0.1.2-tlsdiag.1.apk`。
2. 打开「我的 → 账号与登录」。
3. 使用一个**专用测试邮箱**和一次性占位密码，只点击一次“登录”；不要使用真实个人凭据，不要执行注册。
4. 等待结果：
   - 如果仍显示 `Unable to parse TLS packet header`，页面底部会出现 TLS 诊断卡片；
   - 如果 TLS 正常，预期得到 401（占位账号）或正常登录（仅限专用测试账号）。
5. 点击“复制诊断信息”，把剪贴板内容回传。该操作不会自动上传，也不包含密码或 Token。
6. 保留失败发生的精确时间、手机型号、Android 版本、网络类型（Wi-Fi/蜂窝）和是否启用 VPN/代理。

## 6. 已知限制

- 未执行真机测试；本报告只证明本地构建、单元测试和 APK 内容。
- 诊断报告中的 TLS cipher/peer 只有在连接完成到可读取响应阶段时才可用；如果握手直接失败，仍会保留阶段和异常堆栈。
- 不能仅凭该诊断 APK 确定根因；它用于把异常类、cause 链和阶段从手机带回。
- 手机现有包签名未知；若签名不一致，不能要求朋友卸载。
