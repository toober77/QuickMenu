# QuickMenu 捷徑選單

點擊右下角（或懸浮）的**無障礙功能按鈕**，跳出一個懸浮的小捷徑列表，點一下就能執行操作，例如**下拉通知列**、開啟快速設定、鎖定螢幕、截圖，或直接開啟指定的 app。選單內容可在 app 內自行設定。

- 支援 Android 9（API 28）以上
- 使用系統的無障礙功能按鈕，不需要「顯示在其他應用程式上層」權限
- 不需網路權限、不讀取螢幕內容

> 目前狀態：專案框架（v0.1.0），UI 為骨架樣式，待 UI 設計確認後再調整。尚未發布 release。

## 功能

- 無障礙功能按鈕 → 顯示 / 收合懸浮捷徑選單（點選單外或按返回鍵關閉）
- 系統操作：下拉通知列、快速設定、鎖定螢幕、螢幕截圖、最近使用的應用程式、主畫面、返回、電源選單、分割畫面
- 開啟已安裝的 app
- app 捷徑：透過舊式「建立捷徑」（ACTION_CREATE_SHORTCUT）加入其他 app 提供的捷徑
- 設定頁：顯示無障礙服務狀態、前往無障礙設定、加入 / 移除 / 上下排序項目、預覽懸浮選單

## 設定步驟（第一次使用必做）

1. 開啟 QuickMenu，點「開啟無障礙設定」。
2. 在「已下載的應用程式」（或「已安裝的服務」）找到「QuickMenu 捷徑選單」，開啟並允許。
3. 在 QuickMenu 的設定頁中找到捷徑設定，選擇「無障礙功能按鈕」。
   - 三鍵導覽：按鈕在導覽列（通常在右側）。
   - 手勢導覽：使用懸浮的無障礙功能按鈕，可拖曳到右下角。
4. 點擊無障礙功能按鈕，就會跳出捷徑選單。

> Android 13 以上若開關是灰色的：到「設定 → 應用程式 → QuickMenu」，點右上角 ⋮ 選「允許受限制的設定」，再回去開啟。

## 權限說明

| 權限 | 用途 |
| --- | --- |
| 無障礙服務（使用者手動開啟） | 接收無障礙功能按鈕點擊、顯示懸浮選單、執行下拉通知列等系統操作 |

不需要 `SYSTEM_ALERT_WINDOW`（懸浮視窗使用無障礙服務專用的 overlay）、不需要 `QUERY_ALL_PACKAGES`（只透過 `<queries>` 查詢可啟動的 app）。

## 限制

- Android 的「應用程式捷徑」（長按 app 圖示出現的捷徑）只有預設桌面能列出與啟動，一般 app 無法使用，因此以舊式「建立捷徑」與直接開啟 app 代替；並非所有 app 都提供舊式捷徑。

## 自行編譯

```
JAVA_HOME=/home/box/jdk/jdk-17.0.20.1+1 ./gradlew assembleRelease
```

簽章設定從 repo 外的 properties 檔讀取（預設 `/home/box/keystores/quickmenu.properties`，可用環境變數 `QUICKMENU_SIGNING_PROPERTIES` 或 `KEYSTORE_PROPERTIES` 指定，或用 `QUICKMENU_STORE_FILE` / `QUICKMENU_STORE_PASSWORD` / `QUICKMENU_KEY_ALIAS` / `QUICKMENU_KEY_PASSWORD`）。找不到設定檔時 release 會輸出未簽章的 APK。簽章金鑰不會放進 repo。

## 專案結構

```
app/src/main/java/com/github/toober77/quickmenu/
├── MainActivity.kt                     設定頁（骨架 UI）
├── data/QuickMenuItem.kt               項目模型 + BuiltInAction
├── data/QuickMenuRepository.kt         SharedPreferences + org.json 儲存
├── data/InstalledApps.kt               列出可啟動的 app
├── service/QuickMenuAccessibilityService.kt  無障礙功能按鈕回呼
├── service/ActionExecutor.kt           執行系統操作 / 開啟 app / 捷徑
└── overlay/FloatingMenuController.kt   懸浮選單（TYPE_ACCESSIBILITY_OVERLAY）
```
