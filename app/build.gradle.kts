plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.github.toober77.appupdater.android-app")
}

// distribution flavor（github / play）、外部 release 簽章、releaseGithub / releasePlay 與 play manifest 權限檢查都由共用外掛提供。
// 簽章讀取逐欄環境變數 QUICKMENU_STORE_FILE / QUICKMENU_STORE_PASSWORD / QUICKMENU_KEY_ALIAS / QUICKMENU_KEY_PASSWORD；
// 未設定時 release 維持未簽章，建置不會失敗。密碼不寫進 repo。
appUpdaterApp {
    signingEnvPrefix.set("QUICKMENU")
}

android {
    namespace = "com.github.toober77.quickmenu"

    defaultConfig {
        applicationId = "com.github.toober77.quickmenu"
        minSdk = 28
        versionCode = 9
        versionName = "0.1.8"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    // 檢查更新使用共用 lib AppUpdater（git submodule）：github 版查 GitHub Releases 並下載安裝 APK，
    // play 版接 updater-play（Play 應用程式內更新，不含 APK 下載）。updater-core 由這兩個模組自動帶入。
    "githubImplementation"(project(":updater-github"))
    "playImplementation"(project(":updater-play"))

    // 單元測試（僅測試用，不會打包進 APK）
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
