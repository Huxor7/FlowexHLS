import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose.compiler)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

android {
    namespace = "com.makise.flowexhls"
    compileSdk = 37
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.makise.flowexhls"
        minSdk = 26
        targetSdk = 37
        // 版本规范：每次发布递增 versionCode，并按语义化更新 versionName，
        // 同时在 app/src/main/java/com/makise/flowexhls/core/Changelog.kt 追加对应版本更新日志。
        versionCode = 18
        versionName = "2.4.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // 仅打包主流 ABI，控制安装包体积（当前实现为纯 Java，无原生 .so）
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        release {
            // 开启 R8 代码压缩 + 资源压缩：自动剔除 material-icons-extended 中未引用的图标类，显著降低包体积
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // 沿用 debug 签名证书：与历史发布的 APK 签名一致，可直接覆盖安装升级（release 构建产物仍为混淆瘦身版）
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Robolectric 运行时下载 android-all 时走阿里云镜像，避免直连 Maven Central 超时
                it.systemProperty("robolectric.dependency.repo.url", "https://maven.aliyun.com/repository/central")
                it.systemProperty("robolectric.dependency.repo.id", "aliyun")
            }
        }
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    debugImplementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    // 原生 Material 3 组件 + MaterialKolor HCT 动态取色（Material You）
    implementation("androidx.compose.material3:material3")
    implementation(libs.material.kolor)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)

    // 应用内 m3u8 预览（HLS 播放）
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.ui)
    // 纯 Java/Media3 实现的 HLS → MP4 封装与本地音视频合并，替代旧版 ffmpeg-kit 原生库
    implementation(libs.androidx.media3.extractor)
    implementation(libs.androidx.media3.datasource)
    implementation(libs.androidx.media3.muxer)
    implementation(libs.androidx.media3.transformer)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
