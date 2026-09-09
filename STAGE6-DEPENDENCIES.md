# Stage 6 · D10 依赖 / SDK 白名单（v1.0 · 2026-09）

> 依据：`STAGE6-TASKBOOK.md` v1.2 §2「不新增依赖/SDK」、§3 6.0「依赖白名单登记（D10）」、
> `STAGE6-DECISIONS.md` D10「只允许 MVE 必需依赖，逐项登记；禁止统计/广告/社交 SDK」。
> 本文件是 Stage 6 唯一依赖登记处：**未登记 = 不允许使用**；新增先写 `BLOCKED.md` 获批后在此登记。

## 一、批准记录

- 2026-09-09：领导批准**选项 1 —— 安装最小 Android 工具链**，用于完成 6.0「工程骨架可启动」；
  要求固定并记录版本、全部登记、不安装与 MVE 无关的 SDK/库/服务/工具。

## 二、工具链（开发/构建环境，非 App 运行时依赖）

| 项 | 固定版本 | 安装位置 | 用途 / 为什么必需 |
|---|---|---|---|
| JDK | **17.0.16**（`C:\Program Files\Java\jdk-17`） | 系统已有 | AGP 8.x / Gradle 8.x 要求 JDK 17 |
| Gradle | **8.7** | `.toolchain/gradle-8.7`（wrapper 固定 8.7） | AGP 8.5.2 要求的构建工具 |
| Android SDK Command-line Tools | **12.0**（包 11076708，latest） | `.toolchain/android-sdk/cmdline-tools/latest` | 安装/管理 SDK 包的最小工具 |
| Android SDK Platform | **android-34** | `.toolchain/android-sdk/platforms/android-34` | `compileSdk=34` |
| Android SDK Build-Tools | **34.0.0** | `.toolchain/android-sdk/build-tools/34.0.0` | 编译/打包 |
| Android SDK Platform-Tools | **37.0.1** | `.toolchain/android-sdk/platform-tools` | adb 等平台工具（后续真机验证用） |

> 工具链安装在项目内 `.toolchain/`（gitignored），满足主任务书白名单；
> Gradle 用户目录固定为项目内 `.gradle-home/`（gitignored），避免向项目外写入构建缓存。

## 三、构建期插件（Gradle 插件，非 App 运行时库）

| 插件 | 固定版本 | 坐标/来源 | 用途 |
|---|---|---|---|
| Android Gradle Plugin (AGP) | **8.5.2** | `com.android.application` | Android 构建 |
| Kotlin Gradle Plugin | **1.9.24** | `org.jetbrains.kotlin.android` | Kotlin 编译 |

## 四、App 运行时依赖（MVE 必需的最小 AndroidX）

| 依赖 | 固定版本 | 用途 / 为什么 MVE 必需 |
|---|---|---|
| `androidx.core:core-ktx` | **1.13.1** | Kotlin 扩展与核心 API |
| `androidx.appcompat:appcompat` | **1.7.0** | `AppCompatActivity` / AppCompat 主题（UI 基础） |
| `androidx.activity:activity-ktx` | **1.9.0** | Activity 基础与后续 Activity Result API |

- 数据库使用 **Android 平台内置 SQLite**（`android.database.sqlite`），**不引入 Room**（避免额外依赖；
  若 6.1 评估后确需 Room，按 D10 先写 `BLOCKED.md` 获批再登记）。
- 未声明但由上述 AndroidX 传递引入的库（如 lifecycle、fragment）不单独登记，不直接调用其 API。

## 五、仅测试依赖（无运行时影响）

| 依赖 | 固定版本 | 用途 |
|---|---|---|
| `junit:junit` | **4.13.2** | JVM 单测 |
| `org.robolectric:robolectric` | **4.12.2** | 无模拟器/真机环境下的真实 Android 生命周期 + SQLite 启动验证（6.0 启动证据） |

> Robolectric 在首次运行时自动下载并缓存 `org.robolectric:android-all-instrumented:14-robolectric-10818077-i6`
> （SDK 34 运行时镜像，仅测试期使用，不进入 APK、不进入运行时依赖）。首次测试因此较慢（约 12 分钟）；
> 缓存后复跑约 20 秒。

## 六、明确未安装 / 未引入（本期禁止或暂不需要）

- 模拟器与系统镜像（`emulator`、`system-images;*`）：当前环境无硬件加速条件，6.0 用 Robolectric 验证启动；
  真机证据按 6.3/6.8 要求补。**如需安装模拟器/系统镜像，另写 BLOCKED。**
- Room、Material Components、Jetpack Compose、ConstraintLayout、Navigation、WorkManager、Hilt/Dagger、
  Retrofit/OkHttp、Gson/Moshi、Glide/Coil、任何图表库。
- 任何统计/广告/社交 SDK（D10 禁止）；任何账号/云同步/多设备 SDK（D4 禁止）。
- 语音/OCR/相机相关库（D6 与范围禁止）。

## 七、镜像与网络说明（环境配置，非项目依赖）

当前网络 `dl.google.com` / `maven.google.com` 直连不稳定，构建与 SDK 安装使用：

- Gradle 插件/依赖：阿里云 Google 镜像 `https://maven.aliyun.com/repository/google` + 公共镜像
  `https://maven.aliyun.com/repository/public`（官方仓库保留为回退；依赖坐标不变）。
- Gradle 发行包：腾讯镜像 `https://mirrors.cloud.tencent.com/gradle/`。
- Android SDK 包：`sdkmanager` 经本机 SOCKS5 代理 `127.0.0.1:7897` 访问官方仓库；command-line tools 包
  由腾讯 AndroidSDK 镜像获取。

以上仅影响下载路径，不改变任何依赖版本与坐标。

## 八、变更规则

1. 任何新增依赖/SDK：先写 `BLOCKED.md` 说明用途、替代方案、隐私与体积影响，获批后登记到本文件。
2. 版本升级：同样走 `BLOCKED.md`；不得为“顺手优化”升级。
3. 禁止统计/广告/社交 SDK（D10 硬红线）。
