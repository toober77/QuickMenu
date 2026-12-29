pluginManagement {
    // 共用建置外掛 AppUpdater build-logic（git submodule，tag v1.1.0）
    includeBuild("AppUpdater/build-logic")
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "QuickMenu"
include(":app")

// 共用更新元件 AppUpdater（git submodule，固定在 tag v1.1.0）
include(":updater-core", ":updater-github", ":updater-play")
project(":updater-core").projectDir = file("AppUpdater/updater-core")
project(":updater-github").projectDir = file("AppUpdater/updater-github")
project(":updater-play").projectDir = file("AppUpdater/updater-play")
