import org.gradle.api.tasks.testing.Test

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Stage 6.0 只建立可启动骨架与本地 SQLite 基础；业务口径在 6.1 起按冻结契约重写。
android {
    namespace = "com.bookkeeper.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.bookkeeper.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        // Robolectric 需要 Android 资源参与 JVM 单测（无真机/模拟器环境下的启动验证）。
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    // MVE 必需的最小 AndroidX（见 STAGE6-DEPENDENCIES.md）
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.0")

    // 仅测试用（无运行时影响）：JUnit + Robolectric（headless 启动/数据库验证）
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.12.2")
}

// 可选的“真实网关端到端”验证：默认关闭，仅在显式传 -Dgateway.live=true 时运行（不影响常规单测）。
tasks.withType<Test>().configureEach {
    systemProperty("gateway.live", System.getProperty("gateway.live") ?: "false")
    systemProperty("gateway.baseUrl", System.getProperty("gateway.baseUrl") ?: "")
    systemProperty("gateway.token", System.getProperty("gateway.token") ?: "")
    // 可选的真实账单本地复验（不提交任何真实数据，仅比对计数/哈希）。
    systemProperty("import.testdata", System.getProperty("import.testdata") ?: "false")
    systemProperty("import.testdata.dir", System.getProperty("import.testdata.dir") ?: "")
    systemProperty("import.wxCount", System.getProperty("import.wxCount") ?: "")
    systemProperty("import.wxHash", System.getProperty("import.wxHash") ?: "")
    systemProperty("import.aliCount", System.getProperty("import.aliCount") ?: "")
    systemProperty("import.aliHash", System.getProperty("import.aliHash") ?: "")
}
