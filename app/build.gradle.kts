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
        versionCode = 7
        versionName = "0.1.6"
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
    // 檢查更新改用共用 lib AppUpdater（git submodule）：github 版查 GitHub Releases 並下載安裝 APK，
    // play 版接 updater-play，但設定頁不提供任何檢查更新入口。updater-core 由這兩個模組自動帶入。
    "githubImplementation"(project(":updater-github"))
    "playImplementation"(project(":updater-play"))

    // 單元測試（僅測試用，不會打包進 APK）
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}

// 便利指令：GitHub 版 APK 與 Play 版 AAB
tasks.register("releaseGithub") {
    group = "build"
    description = "建置 GitHub 版 APK"
    dependsOn("assembleGithubRelease")
}
tasks.register("releasePlay") {
    group = "build"
    description = "建置 Play 版 AAB"
    dependsOn("bundlePlayRelease")
}
