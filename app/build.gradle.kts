import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// 正式签名配置：从项目根目录的 keystore.properties 读取（该文件不入 Git）。
// 文件不存在时 release 仍是未签名包，不影响 debug 构建与单元测试。
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.zhike.schedule"
    compileSdk = 34
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.zhike.schedule"
        minSdk = 24
        targetSdk = 34
        // 版本号规则（自 v1.0 起）：
        // versionCode = 主版本*100 + 次版本*10 + 修订号（1.0.0→100，1.0.1→101，1.1.0→110，2.0.0→200）
        // versionName：0.x 为内测；1.x 为正式版，重大更新才升 2.x
        // 每次发版都要在 CHANGELOG.md 顶部补一条，记录改了什么是给用户看的，不是给自己看的
        versionCode = 101
        versionName = "1.0.1"

        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        if (keystoreProps.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")

                // 三种签名方案全开，为国内应用商店上架兜底：
                // · v1（JAR 签名）：AGP 在 minSdk >= 24 时默认关闭，但部分商店审核工具与
                //   渠道包工具会检查它是否存在，缺了可能被以「未使用 v1 签名」拒收；
                // · v2：Android 7+ 实际校验的方案；
                // · v3：支持密钥轮换，为将来换签名留后路。
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")

    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("com.google.code.gson:gson:2.11.0")

    // 教务课表页 HTML 解析。纯 Java 实现，不申请任何网络权限。
    implementation("org.jsoup:jsoup:1.16.1")

    // 解析器是纯 JVM 代码（jsoup 无 Android 依赖），因此用普通单元测试就能验证，
    // 不需要连真机或模拟器。夹具取自真实教务页面，见 app/src/test/resources/html
    testImplementation("junit:junit:4.13.2")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
