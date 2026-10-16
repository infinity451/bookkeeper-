# Bookkeeper Android（Stage 6）

Stage 6.0 工程骨架。口径以 `docs/taskbooks/STAGE6-TASKBOOK.md` v1.2 与 Stage 1-5 冻结契约为唯一依据。

## 固定工具链（详见 `docs/plans/STAGE6-DEPENDENCIES.md`）

| 项 | 版本 | 位置 |
|---|---|---|
| JDK | 17.0.16 | `C:\Program Files\Java\jdk-17` |
| Gradle | 8.7 | `.toolchain/gradle-8.7`（wrapper 固定） |
| Android SDK Platform | android-34 | `.toolchain/android-sdk/platforms/android-34` |
| Build Tools | 34.0.0 | `.toolchain/android-sdk/build-tools/34.0.0` |
| AGP | 8.5.2 | `build.gradle.kts` |
| Kotlin | 1.9.24 | `build.gradle.kts` |

## 构建与验证（PowerShell）

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
$env:GRADLE_USER_HOME = "D:\Learn\bookkeeper\.gradle-home"
cd D:\Learn\bookkeeper\android
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

- `assembleDebug`：构建 APK（`app/build/outputs/apk/debug/app-debug.apk`）。
- `testDebugUnitTest`：JVM 单测，含 Robolectric 真实启动 `MainActivity` 与 SQLite 自检。
- 当前环境无模拟器/真机；真机启动与 UI 证据按 6.3/6.8 要求补。

## 边界

- 账本默认只存设备；`allowBackup=false`，不做云同步/账号（D4）。
- 本阶段不接 AI 网关（Q1 未裁决，见 `STAGE6-DECISIONS.md`）。
- 不改 Stage 1-5 冻结口径与冻结材料。

## 已知环境问题（Windows，非项目缺陷）

首次构建可能在 `:app:checkDebugAarMetadata` 报：

```
Could not move temporary workspace (...transforms-4\<hash>-<uuid>) to immutable location (...transforms-4\<hash>)
Caused by: java.nio.file.AccessDeniedException
```

这是 Windows 下 Gradle transform 临时目录在被安全软件/文件句柄占用时无法原子改名导致的（手动改名同一目录可成功）。
处理方式（本机已采用，任选其一）：

1. 将已完成的一次 transform 临时目录改名为 `<hash>` 后重跑（本机 6.0 采用）；
2. 为 `D:\Learn\bookkeeper\.gradle-home` 添加杀毒/索引排除后重跑；
3. 重跑构建（句柄释放后可能自动成功）。

该问题不影响源码与验收口径，仅影响本机构建环境。
