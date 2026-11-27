import java.util.Properties
import java.io.FileInputStream
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    id("com.google.gms.google-services")
    // Add the dependency for the Crashlytics Gradle plugin
    id("com.google.firebase.crashlytics")
    alias(libs.plugins.kotlin.serialization)
}

// 1. 讀取 local.properties 的邏輯
val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(FileInputStream(localPropertiesFile))
}
// 取得 Key，如果沒找到則設為空字串 (避免編譯錯誤)
val openAiApiKey = localProperties.getProperty("OPENAI_API_KEY") ?: ""
val geminiApiKey = localProperties.getProperty("GEMINI_API_KEY") ?: ""

val mapsapikey = localProperties.getProperty("MAPS_API_KEY") ?: ""
val keystorePath = localProperties.getProperty("KEYSTORE_PATH") ?: ""
val keystorePassword = localProperties.getProperty("KEYSTORE_PASSWORD") ?: ""
val releaseKeyAlias = localProperties.getProperty("KEY_ALIAS") ?: ""
val releaseKeyPassword = localProperties.getProperty("KEY_PASSWORD") ?: ""


// ✅ 強制解析策略
configurations.all {
    resolutionStrategy {
        force("com.google.protobuf:protobuf-javalite:3.25.8")
        force("io.grpc:grpc-okhttp:1.62.2")
        force("io.grpc:grpc-android:1.62.2")
        force("io.grpc:grpc-protobuf-lite:1.62.2")
        force("io.grpc:grpc-stub:1.62.2")
        force("io.grpc:grpc-core:1.62.2")
        force("io.grpc:grpc-api:1.62.2")
    }

    exclude(group = "com.google.protobuf", module = "protobuf-java")

}

android {
    namespace = "com.fuchiang.AI_Travel"
    compileSdk = 36
    ndkVersion = "27.2.12479018"

    defaultConfig {
        applicationId = "com.fuchiang.AI_Travel"
        minSdk = 26
        targetSdk = 36
        versionCode = 16
        versionName = "10.0.7"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        multiDexEnabled = true

        // 2. 將 Key 注入到 BuildConfig
        // 這樣在 Kotlin 程式碼中就可以透過 BuildConfig.OPENAI_API_KEY 存取
        // ✅ 正確的寫法
        buildConfigField("String", "OPENAI_API_KEY", "\"$openAiApiKey\"")
        buildConfigField("String", "MAPS_API_KEY", "\"$mapsapikey\"")
        buildConfigField("String", "GEMINI_API_KEY", "\"$geminiApiKey\"")
        manifestPlaceholders["MAPS_API_KEY"] = mapsapikey
    }

    signingConfigs {
        create("release") {
            storeFile = file(keystorePath)
            storePassword = keystorePassword
            keyAlias = releaseKeyAlias   // 外層變數不能也叫 keyAlias，否則會指到自己（null）導致簽署 NPE
            keyPassword = releaseKeyPassword
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            ndk.debugSymbolLevel = "FULL"
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    useLibrary("org.apache.http.legacy")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        compose = true
        // 3. 確保開啟 BuildConfig 功能
        buildConfig = true
    }

    packaging {
        // 支援 16 KB 記憶體分頁大小（Android 15 要求）
        // .so 檔案以非壓縮方式封裝，確保 ELF 段落正確對齊
        jniLibs {
            useLegacyPackaging = false
        }
        resources {
            excludes += setOf(
                "META-INF/INDEX.LIST",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/license.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/notice.txt",
                "META-INF/ASL2.0",
                "META-INF/*.kotlin_module",
                "META-INF/gradle/incremental.annotation.processors"
            )
            // ✅ 合併重複的 .so 文件
            pickFirsts += setOf(
                "lib/x86/libc++_shared.so",
                "lib/x86_64/libc++_shared.so",
                "lib/armeabi-v7a/libc++_shared.so",
                "lib/arm64-v8a/libc++_shared.so"
            )
        }
    }

    useLibrary("org.apache.http.legacy")
    lint {
        // 即使發現錯誤也繼續編譯，不要中斷 Release 打包
        abortOnError = false
        // 或者是針對特定錯誤不報錯
        disable += "DuplicatePlatformClasses"
        // 建議也關閉 Release 階段的 Lint 檢查以加速打包
        checkReleaseBuilds = false
    }

}

dependencies {
    // Android Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // Compose BOM
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.foundation)
    // ✅ Facebook Login SDK (這行一定要有！)
    implementation("com.facebook.android:facebook-login:18.0.0")
    // Navigation & Icons
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.compose.material:material-icons-extended")

    // ✅ Google AI SDK
    implementation("com.google.genai:google-genai:1.28.0") {
        exclude(group = "com.google.protobuf", module = "protobuf-java")
    }
    implementation("com.google.ai.client.generativeai:generativeai:0.9.0") {
        exclude(group = "com.google.protobuf", module = "protobuf-java")
    }
    // 🔴 新增：Google Location Services (用於 GPS 定位)
    implementation("com.google.android.gms:play-services-location:21.0.1")

    // ✅ Ktor 客戶端 (用於呼叫 Azure API)
    implementation("io.ktor:ktor-client-android:2.3.7")
    implementation("io.ktor:ktor-client-content-negotiation:2.3.7") // 新增內容協商
    implementation("io.ktor:ktor-serialization-kotlinx-json:2.3.7") // 新增 JSON 序列化
    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")

    // Ktor
    implementation("io.ktor:ktor-client-android:2.3.7")
    implementation("io.ktor:ktor-client-okhttp:2.3.7")

    // JSON
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.2")
    implementation("com.google.code.gson:gson:2.10.1")

    // ✅ Firebase BOM
    implementation(platform("com.google.firebase:firebase-bom:33.8.0"))
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")

    // ✅ gRPC 完整依賴套件
    implementation("io.grpc:grpc-okhttp:1.62.2")
    implementation("io.grpc:grpc-android:1.62.2")
    implementation("io.grpc:grpc-protobuf-lite:1.62.2")
    implementation("io.grpc:grpc-stub:1.62.2")
    implementation("io.grpc:grpc-core:1.62.2")
    implementation("io.grpc:grpc-api:1.62.2")

    // ✅ Protobuf
    implementation("com.google.protobuf:protobuf-javalite:3.25.8")

    // ✅ Multidex
    implementation("androidx.multidex:multidex:2.0.1")
    // Google Maps Compose (地圖元件)
    implementation("com.google.maps.android:maps-compose:4.3.3")
    // Google Play Services Maps (底層服務)
    implementation("com.google.android.gms:play-services-maps:19.0.0")
    // ✅ 新增：Coil (用於載入網路圖片)
    implementation("io.coil-kt:coil-compose:2.6.0")
    // ✅ Google Places SDK (用於搜尋地點與獲取照片)
    implementation("com.google.android.libraries.places:places:3.3.0")
    // ✅ Google Play Services Auth (用於 Google 登入)
    implementation("com.google.android.gms:play-services-auth:21.0.0")
    // ✅ Google ML Kit 翻譯 (免費、可離線) - 17.0.3+ 修正 16KB 分頁對齊問題
    implementation("com.google.mlkit:translate:17.0.3")
    // ✅ 加入這行：讓 Google Task (Firebase/Maps/Places) 支援 await()
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1") // 如果還沒加
    implementation(libs.androidx.compose.runtime)
    // ✅ 新增：Firebase Storage (用於上傳圖片)
    implementation("com.google.firebase:firebase-storage")
    implementation("com.google.firebase:firebase-crashlytics")
    implementation("com.google.firebase:firebase-analytics")
    implementation(libs.identity.jvm)
    implementation(libs.androidx.compose.ui.geometry)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.compose.ui.text)
    // ✅ WorkManager (用於排程通知)
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    // ✅ CameraX (用於發票掃描相機預覽)
    implementation("androidx.camera:camera-core:1.4.0")
    implementation("androidx.camera:camera-camera2:1.4.0")
    implementation("androidx.camera:camera-lifecycle:1.4.0")
    implementation("androidx.camera:camera-view:1.4.0")
    // ✅ ML Kit Text Recognition (離線 OCR，支援中日英)
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")
    implementation("com.google.mlkit:text-recognition-japanese:16.0.1")
    // Testing
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}