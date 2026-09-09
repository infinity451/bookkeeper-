// Stage 6.0 根构建脚本：只声明插件版本，不引入任何非 MVE 必需插件。
// 版本固定依据见 STAGE6-DEPENDENCIES.md（D10 白名单）。
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
}
