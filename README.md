# QuickMenu 捷徑選單

點擊右下角（或懸浮）的**無障礙功能按鈕**，跳出一個深色懸浮捷徑宮格，點一下就能執行操作，例如**下拉通知列**、快速設定、鎖屏、截圖，或直接開啟指定的 app。宮格內容與位置可在 app 內自行安排。

- 支援 Android 9（API 28）以上
- 使用系統的無障礙功能按鈕，不需要「顯示在其他應用程式上層」權限
- 不讀取螢幕內容；GitHub 版的網路只用於設定頁的「檢查更新」，Google Play 版完全不連網

## 下載

- [QuickMenu-v0.1.6.apk](https://github.com/toober77/QuickMenu/releases/download/v0.1.6/QuickMenu-v0.1.6.apk)
- 舊版：[QuickMenu-v0.1.5.apk](https://github.com/toober77/QuickMenu/releases/download/v0.1.5/QuickMenu-v0.1.5.apk)、[QuickMenu-v0.1.4.apk](https://github.com/toober77/QuickMenu/releases/download/v0.1.4/QuickMenu-v0.1.4.apk)、[QuickMenu-v0.1.3.apk](https://github.com/toober77/QuickMenu/releases/download/v0.1.3/QuickMenu-v0.1.3.apk)、[QuickMenu-v0.1.2.apk](https://github.com/toober77/QuickMenu/releases/download/v0.1.2/QuickMenu-v0.1.2.apk)、[QuickMenu-v0.1.1.apk](https://github.com/toober77/QuickMenu/releases/download/v0.1.1/QuickMenu-v0.1.1.apk)、[QuickMenu-v0.1.0.apk](https://github.com/toober77/QuickMenu/releases/download/v0.1.0/QuickMenu-v0.1.0.apk)

安裝時若出現提示，請允許「安裝不明應用程式」。

## 功能

- 無障礙功能按鈕 → 顯示 / 收合懸浮捷徑宮格（點宮格外或按返回鍵關閉）
- 4×4 共 16 格，可自由決定每一格的位置；懸浮選單只顯示有設定的格子，預設最底排右側為「下拉通知列、快速設定、鎖屏」。舊版 3×3 的配置會自動移到 4×4 的右下角，外觀不變
- 系統動作：下拉通知列、快速設定、鎖屏、截圖、最近使用的應用程式、主畫面、返回、電源選單、取消（只收起選單，不觸發點外圍動作）、媒體靜音（切換媒體音量靜音並顯示音量條）（簡約細線圖示）
- 鎖屏桌面小工具（GitHub 版與 Google Play 版都有）：可水平、垂直調整大小的半透明圓角外框，點一下即鎖屏
- 開啟已安裝的 app，或加入其他 app 提供的傳統捷徑
- 每一格可自訂名稱、選擇是否顯示名稱、選擇是否顯示圖示，也可以把圖示換成 24 個內建通用細線圖示之一（app、捷徑、系統動作都適用）
- 長按格子拖曳到其他格，可移動或互換位置
- 低彩度圖示開關（預設開啟）
- 預覽頁可調整框體大小（65%–130%，預設 100%），右下角即時預覽
- 設定頁底部的「檢查更新」（僅 GitHub 版，由共用元件 AppUpdater 提供）：開啟設定頁時每天最多靜默檢查一次 GitHub Releases，有新版只在該列以小紅點安靜提示；點擊才顯示更新視窗，可查看新版說明並下載安裝新版 APK（顯示下載進度，尚未允許「安裝不明應用程式」時先引導開啟）。不會自動跳更新視窗，按無障礙按鈕叫出捷徑選單或點鎖屏小工具時也不會檢查更新
- 設定頁的「查看更新說明」（GitHub 版與 Google Play 版都有）：隨時查看目前版本的更新內容

## 設定步驟（第一次使用必做）

1. 開啟 QuickMenu，點狀態列右側的「設定」。
2. 在「已下載的應用程式」（或「已安裝的服務」）找到「QuickMenu 捷徑選單」，開啟並允許。
3. 在 QuickMenu 的設定頁中找到捷徑設定，選擇「無障礙功能按鈕」。
   - 三鍵導覽：按鈕在導覽列（通常在右側）。
   - 手勢導覽：使用懸浮的無障礙功能按鈕，可拖曳到右下角。
4. 點擊無障礙功能按鈕，就會跳出捷徑宮格。

> Android 13 以上若開關是灰色的：到「設定 → 應用程式 → QuickMenu」，點右上角 ⋮ 選「允許受限制的設定」，再回去開啟。

## 鎖屏桌面小工具

1. 先開啟 QuickMenu 的無障礙服務。
2. 長按手機桌面空白處，開啟「小工具」，找到 QuickMenu 的「鎖屏」（英文介面為 Lock screen）並加到桌面。
3. 長按已放置的小工具可調整大小；點一下就會透過無障礙服務鎖屏，不會開啟任何畫面、檢查更新或連網。
4. 若無障礙服務尚未開啟，點擊小工具會提示並帶你到系統的無障礙設定。

## 權限說明

| 權限 | 用途 |
| --- | --- |
| 無障礙服務（使用者手動開啟） | 接收無障礙功能按鈕點擊、顯示懸浮宮格、執行下拉通知列等系統動作，以及桌面小工具鎖屏 |
| `INTERNET`（僅 `github` 版） | 僅用於設定頁內的檢查更新與下載安裝 APK，日常透過無障礙按鈕觸發選單時不會檢查更新或連網 |
| `REQUEST_INSTALL_PACKAGES`（僅 `github` 版） | 僅用於設定頁內的檢查更新與下載安裝 APK，日常透過無障礙按鈕觸發選單時不會檢查更新或連網 |

不需要 `SYSTEM_ALERT_WINDOW`（懸浮視窗使用無障礙服務專用的 overlay）、不需要 `QUERY_ALL_PACKAGES`（只透過 `<queries>` 查詢可啟動的 app）。

## 限制

- Android 的「應用程式捷徑」（長按 app 圖示出現的捷徑）只有預設桌面能列出與啟動，一般 app 無法使用，因此以舊式「建立捷徑」與直接開啟 app 代替；並非所有 app 都提供舊式捷徑。

## 發行變體（productFlavors）

專案以 Gradle `productFlavors`（dimension `distribution`）分成兩個發行變體，套件名都是 `com.github.toober77.quickmenu`：

| 變體 | 用途 | 檢查更新 | 權限 |
| --- | --- | --- | --- |
| `github` | GitHub Releases 側載 APK | 有：設定頁底部「檢查更新」、下載 APK、透過 AppUpdater 的 FileProvider 喚起系統安裝 | `INTERNET`、`REQUEST_INSTALL_PACKAGES`（由 AppUpdater 的 `updater-github` 帶入） |
| `play` | Google Play 上架用 AAB | 無：設定頁不出現檢查更新列，不含 APK 下載與安裝程式 | 無（不需要任何權限） |

檢查更新使用共用 lib [AppUpdater](https://github.com/toober77/AppUpdater)，以 git submodule 放在 `AppUpdater/`（目前 v1.0.2）：`github` 變體接 `updater-github`，`play` 變體接 `updater-play`，但 play 版的設定頁不提供檢查更新入口。`app/src/github/` 只放「檢查更新」列（小紅點與手動入口）與 GitHub repo 設定；`app/src/play/` 只有同名的空實作 `UpdateSectionController`。「查看更新說明」兩個變體共用。

下載原始碼請加上 submodule：

```
git clone --recursive https://github.com/toober77/QuickMenu.git

# 已經下載好的：
git submodule update --init
```

## 自行編譯

```
# GitHub Release APK（app/build/outputs/apk/github/release/），等同 assembleGithubRelease
JAVA_HOME=/home/box/jdk/jdk-17.0.20.1+1 ./gradlew releaseGithub

# Google Play AAB（app/build/outputs/bundle/playRelease/），等同 bundlePlayRelease
JAVA_HOME=/home/box/jdk/jdk-17.0.20.1+1 ./gradlew releasePlay

# 單元測試（github 與 play 的 debug / release 全部）
JAVA_HOME=/home/box/jdk/jdk-17.0.20.1+1 ./gradlew test
```

簽章設定從 repo 外的 properties 檔讀取（預設 `/home/box/keystores/quickmenu.properties`，可用環境變數 `QUICKMENU_SIGNING_PROPERTIES` 或 `KEYSTORE_PROPERTIES` 指定，或用 `QUICKMENU_STORE_FILE` / `QUICKMENU_STORE_PASSWORD` / `QUICKMENU_KEY_ALIAS` / `QUICKMENU_KEY_PASSWORD`）。找不到設定檔時 release 會輸出未簽章的 APK。簽章金鑰不會放進 repo。

## 專案結構

```
app/src/main/java/com/github/toober77/quickmenu/
├── MainActivity.kt                     設定頁：4×4 編輯宮格、拖曳、低彩度開關、圖示選擇、檢查更新、查看更新說明
├── QuickMenuApp.kt                     Application：確保 AppUpdater 的更新實作已註冊（不檢查更新、不連網）
├── PreviewActivity.kt                  預覽頁：框體大小滑桿 + 右下角即時預覽
├── data/QuickMenuItem.kt               項目模型（含自訂名稱、顯示名稱）+ BuiltInAction
├── data/QuickMenuRepository.kt         16 格配置與設定（SharedPreferences + org.json），舊版 3×3 自動遷移
├── data/InstalledApps.kt               列出可啟動的 app
├── service/QuickMenuAccessibilityService.kt  無障礙功能按鈕回呼
├── service/ActionExecutor.kt           執行系統動作 / 開啟 app / 捷徑
├── overlay/FloatingMenuController.kt   懸浮宮格（TYPE_ACCESSIBILITY_OVERLAY）
├── widget/LockWidgetProvider.kt        鎖屏桌面小工具與無障礙服務未開啟時的引導
└── ui/MenuGridRenderer.kt              共用宮格繪製（懸浮選單、編輯頁、預覽頁）

app/src/github/                         github 變體：設定頁「檢查更新」列（呼叫 AppUpdater）
├── AndroidManifest.xml                 AppUpdater 的 GITHUB_REPO = toober77/QuickMenu
├── java/.../update/UpdateSectionController.kt  「檢查更新」列、小紅點、靜默檢查與開啟更新視窗
└── res/                                「檢查更新」列的字串

app/src/play/                           play 變體：UpdateSectionController 空實作（不加任何檢查更新 UI）
AppUpdater/                             共用更新 lib（git submodule）
app/src/testGithub/                     github 變體的 AppUpdater 接法測試
app/src/testPlay/                       play 變體：確認空實作不建立更新 UI、manifest 無更新權限
```

## 更新紀錄

### v0.1.6
- 新增「查看更新說明」：設定頁可隨時查看這一版的更新內容（GitHub 版與 Google Play 版都有）
- 檢查更新改用共用元件 AppUpdater，下載進度和安裝引導更穩定；設定頁的「檢查更新」列與新版小紅點維持不變

### v0.1.1
- 移除無法使用的「分割畫面」系統動作；舊版已放在格子裡的分割畫面會在載入時自動清空該格
- 點選捷徑、點選單外部或按返回鍵離開懸浮選單時，加入短促的點擊震動
- 左側整欄都沒有項目時，懸浮選單與預覽頁會往右縮減欄數（維持靠右下角）

### v0.1.2
- 新增「點外圍時執行動作」設定（預設關閉）：點選單外圍收起懸浮選單時，可另外執行一個自訂的系統動作、app 或捷徑
- 懸浮選單與預覽頁只顯示有設定的格子，外框依形狀繪製，外凸與內凹的轉角都改為圓角

### v0.1.3
- 網格從 3×3 擴充為 4×4（16 格）；舊版 3×3 配置自動移到右下角，單格大小維持不變
- 新增系統動作「取消」：只收起懸浮選單，不會觸發點外圍動作
- 新增系統動作「媒體靜音」：切換媒體音量的靜音狀態，並顯示系統音量條
- 每一格可選擇是否顯示圖示，並可換成 24 個通用細線圖示之一

### v0.1.4
- 設定頁底部新增「檢查更新」：顯示目前版本與狀態（點擊檢查／檢查中…／已是最新版本／有新版本）
- 開啟設定頁時每天最多靜默檢查一次 GitHub Releases；有新版只在該列安靜提示，不自動跳視窗，失敗或離線時安靜略過
- 點「檢查更新」可手動檢查；有新版時顯示目前版本、新版本與更新說明，點「下載並安裝」才下載 APK（顯示進度、可取消），再喚起系統安裝畫面；尚未允許「安裝不明應用程式」時會先引導開啟，返回後接續
- 按無障礙按鈕叫出捷徑選單時不會檢查更新或連網
- 新增權限 `INTERNET` 與 `REQUEST_INSTALL_PACKAGES`，僅用於設定頁的檢查更新與下載安裝

### v0.1.5
- 新增鎖屏桌面小工具（GitHub 版與 Google Play 版都有）：可調整大小，無填充的半透明圓角外框，中央為固定大小的電源圖示
- 點擊小工具直接透過無障礙服務鎖屏，不開啟畫面、不檢查更新；無障礙服務未開啟時會引導前往設定
- 未新增任何權限
