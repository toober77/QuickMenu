import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 簽章設定從 repo 外的 properties 檔讀取；找不到時 release 不簽章（不會失敗）。
val signingPropsPath = System.getenv("QUICKMENU_SIGNING_PROPERTIES")
    ?: System.getenv("KEYSTORE_PROPERTIES")
    ?: "/home/box/keystores/quickmenu.properties"
val signProps = Properties().apply {
    val f = file(signingPropsPath)
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.github.toober77.quickmenu"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.github.toober77.quickmenu"
        minSdk = 28
        targetSdk = 35
        versionCode = 5
        versionName = "0.1.4"
    }

    signingConfigs {
        create("release") {
            val sf = signProps.getProperty("storeFile") ?: System.getenv("QUICKMENU_STORE_FILE")
            if (sf != null) {
                storeFile = file(sf)
                storePassword = signProps.getProperty("storePassword") ?: System.getenv("QUICKMENU_STORE_PASSWORD")
                keyAlias = signProps.getProperty("keyAlias") ?: System.getenv("QUICKMENU_KEY_ALIAS")
                keyPassword = signProps.getProperty("keyPassword") ?: System.getenv("QUICKMENU_KEY_PASSWORD")
            }
        }
    }

    // 發行管道分流：github（GitHub Releases 側載，含設定頁檢查更新）與 play（Google Play，不含自我更新）。
    // 兩者套件名相同，不加 applicationIdSuffix。
    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
        }
        create("play") {
            dimension = "distribution"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val rc = signingConfigs.getByName("release")
            if (rc.storeFile != null) signingConfig = rc
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    // 僅使用 Android 平台 API（SharedPreferences + org.json），不加第三方 UI 套件。
    // androidx.core 只為了 FileProvider（github 變體：設定頁下載更新 APK 後喚起系統安裝），play 變體不需要。
    "githubImplementation"("androidx.core:core:1.15.0")

    // 單元測試（僅測試用，不會打包進 APK）
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
