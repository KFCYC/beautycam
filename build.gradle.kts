plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.example.beautycam"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.beautycam"
        minSdk = 24          // Android 7.0
        targetSdk = 34       // 兼容 Android 13 / 澎湃OS
        versionCode = 1
        versionName = "1.0"
        vectorDrawables { useSupportLibrary = true }
        // 小米10S 为 arm64-v8a；保留 x86_64 便于模拟器调试，按需可精简
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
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

    buildFeatures {
        compose = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    // —— Jetpack Compose（BOM 统一版本）——
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    // —— 图像处理：OpenCV 官方 Maven AAR（自动下载，含各 ABI 原生库）——
    implementation("org.opencv:opencv:4.9.0")

    // —— 机器学习：MediaPipe Tasks Vision（人脸关键点 + 自拍分割）——
    implementation("com.google.mediapipe:tasks-vision:0.10.14")

    debugImplementation("androidx.compose.ui:ui-tooling")
}

// ============ 自动下载 MediaPipe 模型到 assets（首次构建自动完成，无需手动下载） ============
val modelFiles = mapOf(
    "face_landmarker.task" to
        "https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task",
    "selfie_segmenter.tflite" to
        "https://storage.googleapis.com/mediapipe-models/image_segmenter/selfie_segmenter/float16/latest/selfie_segmenter.tflite"
)

tasks.register("downloadModels") {
    doLast {
        val assetsDir = file("src/main/assets")
        assetsDir.mkdirs()
        modelFiles.forEach { (name, url) ->
            val target = File(assetsDir, name)
            if (!target.exists() || target.length() < 1000L) {
                println("Downloading model: $name")
                java.net.URL(url).openStream().use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
    }
}

tasks.named("preBuild") {
    dependsOn("downloadModels")
}
