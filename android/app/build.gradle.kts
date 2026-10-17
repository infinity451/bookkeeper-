import org.gradle.api.tasks.testing.Test
import java.util.Properties

// ── 服务地址配置（两套独立配置，互不影响）──────────────────────────────────────
// 1) AI Gateway（沿用既有参数与默认值，**行为不变**）：-PgatewayBaseUrl=（端口 8000）
// 2) Bookkeeper Backend API（账号登录 / 注册 / 用户信息；端口 8001）：-PbackendBaseUrl=
//    —— 两者是不同入口：Web 侧 `/api/ai/*`、`/api/gateway/*` 路由及其部署地址保持不变；
//       端口约定：静态站点 8000 ｜ Bookkeeper Backend API 8001。
//
// BACKEND_BASE_URL 按构建变体给默认值（Debug/Release 互不误用）：
//   - debug（本机联调）    ：http://10.0.2.2:8001
//   - release（正式分发）  ：https://bookkeeper.windts.com（经外部 nginx → VM 8000 Caddy → 127.0.0.1:8001）
//   两者都可用 -PbackendBaseUrl= 覆盖（如真机内测指向 http://<局域网IP>:8001，需同步明文白名单）。
//
// 地址口径（务必区分「模拟器/真机访问宿主机」与「VM 部署地址」）：
//   - Android 模拟器 → 开发机：http://10.0.2.2:8001
//     （10.0.2.2 是模拟器内的宿主机回环别名；**不要把 127.0.0.1 当成模拟器访问 Windows 主机的地址**，
//      它指向模拟器自身，只有在「客户端与后端跑在同一台机器上」时才成立）
//   - 真机（USB / 局域网）→ 开发机：http://<开发机局域网 IP>:8001
//   - 真机 / 开发机 → VM 部署：https://<域名>（或 http://192.168.5.121:8001；
//     明文 HTTP 需落在 res/xml/network_security_config.xml 白名单内）
//
// 构建内测包（指向内测环境时显式覆盖）：
//   ./gradlew :app:assembleRelease -PbackendBaseUrl=https://<backend-host> \
//       -PgatewayBaseUrl=https://<gateway-host> -PgatewayToken=<token>
val defaultGatewayBaseUrl = "http://127.0.0.1:8000"
val debugBackendBaseUrl = "http://10.0.2.2:8001"
val releaseBackendBaseUrl = "https://bookkeeper.windts.com"
val backendBaseUrlOverride: String? = project.findProperty("backendBaseUrl") as String?
val gatewayBaseUrl: String =
    (project.findProperty("gatewayBaseUrl") as String?) ?: defaultGatewayBaseUrl
val backendBaseUrlDebug: String = backendBaseUrlOverride ?: debugBackendBaseUrl
val backendBaseUrlRelease: String = backendBaseUrlOverride ?: releaseBackendBaseUrl
// TLS 诊断专用构建：只有显式传入 -PdiagnosticMode=true 时才启用诊断 UI 和唯一构建标识。
// 正式包保持不变（versionCode 3 / 0.1.2）；诊断包用 versionCode 4 便于覆盖安装并保留数据。
val diagnosticMode: Boolean =
    (project.findProperty("diagnosticMode") as String?)?.toBoolean() ?: false
val diagnosticBuildId: String =
    (project.findProperty("diagnosticBuildId") as String?)?.trim().orEmpty()
if (diagnosticMode) {
    require(diagnosticBuildId.isNotBlank()) {
        "诊断构建必须传入 -PdiagnosticBuildId=<唯一标识>"
    }
}
val appVersionCode = if (diagnosticMode) 4 else 3
val appVersionName = if (diagnosticMode) "0.1.2-tlsdiag.1" else "0.1.2"
val gatewayToken: String =
    (project.findProperty("gatewayToken") as String?) ?: "dev-gateway-token-2026"

// 防误用：未显式覆盖时，release 默认必须是 https（避免正式包误指本机/模拟器地址）
if (backendBaseUrlOverride == null) {
    require(backendBaseUrlRelease.startsWith("https://")) {
        "release 默认 BACKEND_BASE_URL 必须是 https（当前=$backendBaseUrlRelease）"
    }
}
logger.lifecycle(
    "服务地址 = AI Gateway: $gatewayBaseUrl ｜ Backend API(debug): $backendBaseUrlDebug" +
        " ｜ Backend API(release): $backendBaseUrlRelease" +
        if (backendBaseUrlOverride != null) "（已由 -PbackendBaseUrl 覆盖）" else "",
)
if (diagnosticMode) {
    logger.lifecycle(
        "TLS 诊断构建 = $diagnosticBuildId ｜ versionName=$appVersionName ｜ versionCode=$appVersionCode",
    )
}

// AI 接入模式（Stage 6.8）：'gateway'（模式 A，正式方案，必须保留） | 'user_key'（模式 B，临时测试）。
// 真实用户测试包默认 user_key；切回正式方案：-PaiMode=gateway（不需要改任何代码）。
val aiMode: String = (project.findProperty("aiMode") as String?) ?: "user_key"
require(aiMode == "gateway" || aiMode == "user_key") {
    "aiMode 只能是 'gateway' 或 'user_key'（当前=$aiMode）"
}
logger.lifecycle("AI 模式 = $aiMode" + if (aiMode == "user_key") "（用户自带 API Key，直连 DeepSeek）" else "（经 Bookkeeper Gateway）")

// 内测签名（android/keystore.properties 不入库；文件缺失时 release 不签名，仅用于本机调试）。
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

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
        // 正式版本保持 0.1.2/3；诊断构建显式提升为 4，便于同签名覆盖安装并保留 App 数据。
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "GATEWAY_BASE_URL", "\"$gatewayBaseUrl\"")
        // BACKEND_BASE_URL 在 buildTypes 中按变体注入（见下方 debug / release）
        buildConfigField("String", "GATEWAY_TOKEN", "\"$gatewayToken\"")
        buildConfigField("String", "AI_MODE", "\"$aiMode\"")
        buildConfigField("boolean", "DIAGNOSTIC_MODE", diagnosticMode.toString())
        buildConfigField("String", "DIAGNOSTIC_BUILD_ID", "\"$diagnosticBuildId\"")
    }

    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("internal") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // 本机联调默认：Android 模拟器经 10.0.2.2 访问宿主机后端
            buildConfigField("String", "BACKEND_BASE_URL", "\"$backendBaseUrlDebug\"")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("internal")
            }
            // 正式分发默认：https://bookkeeper.windts.com
            buildConfigField("String", "BACKEND_BASE_URL", "\"$backendBaseUrlRelease\"")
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
