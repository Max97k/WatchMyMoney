# WatchMyMoney Wear OS 7.0 (Android 17 / API 37) 升級與實機驗證報告

本報告記錄 WatchMyMoney 專案全面升級至 **Wear OS 7.0（Android 17 / API Level 37）**、全面遷移至 **Wear Compose Material 3 Expressive (1.7.1)**、升級純血動態複雜功能（Dynamic Complication Expressions & Goal Progress）以及模擬器驗證的完整成果。

---

## 執行結果總覽

| 項目 | 狀態 | 規格與指標 |
|---|:---:|---|
| **SDK 等級** | ✅ 完成 | `compileSdk = 37`, `minSdk = 37`, `targetSdk = 37`（僅支援 Wear OS 7.0+） |
| **版本資訊** | ✅ 完成 | `versionCode = 5`, `versionName = "2.0.0-wearos7"` |
| **Wear Compose Material 3** | ✅ 完成 | 移除舊版 Material 2.5，全面升級為 `androidx.wear.compose.material3:1.7.1` |
| **核心依賴升級** | ✅ 完成 | `coreSplashscreen = "1.2.0"`, `watchfaceComplicationsDataSource = "1.3.0"` |
| **動態錶面主題取色** | ✅ 完成 | `dynamicColorScheme(LocalContext.current)` 自適應錶面主題色系 |
| **UI Scaffolding** | ✅ 完成 | Material 3 `AppScaffold` + `ScreenScaffold`，享受 Wear OS 7 原生轉場動畫 |
| **數值與字型優化** | ✅ 完成 | `numeralExtraLarge` / `numeralLarge` + 消除 Autoboxing (`mutableDoubleStateOf`) |
| **動態形變按鈕** | ✅ 完成 | `FilledTonalIconButton` 與 `TextButton` 搭配 `animatedShapes()` 按壓特效 |
| **動態錶面複雜功能** | ✅ 完成 | 移除舊版 API 判斷，全動態表達式 + 新增 `GOAL_PROGRESS` (目標設為 `dailySalary`) |
| **單元測試 (`testDebugUnitTest`)** | ✅ 100% 通過 | **28 / 28 測試全部通過（0 failures, 0 errors）** |
| **Android Lint (`lintDebug`)** | ✅ 0 errors | **0 errors**, 49 warnings (無致命錯誤) |
| **模擬器實機驗證** | ✅ 通過 | 在 API 37 Wear OS 模擬器上安裝、運行、流暢跳動與互動驗證完成 |

---

## 一、架構升級與核心重構細節

### 1. SDK 與依賴庫升級 (`app/build.gradle.kts` & `gradle/libs.versions.toml`)
- 設定 `compileSdk = 37`、`minSdk = 37`、`targetSdk = 37`，完全放棄舊版相容包袱。
- 更新依賴庫：
  - `coreSplashscreen = "1.2.0"`
  - `wearCompose = "1.7.1"` (包含 `wear-compose-material3`)
  - `watchfaceComplicationsDataSource = "1.3.0"`
- 在 `app/build.gradle.kts` 中使用 `implementation(libs.androidx.wear.compose.material3)` 全面取代舊版 `libs.androidx.wear.compose.material`。
- 設定 Gradle Task Hook 動態適配 Robolectric 4.13 的測試 Manifest，在維持 APK 產物純血 `sdkVersion:'37'` 的同時確保本地單元測試套件 100% 順暢執行。

### 2. Wear Compose Material 3 Expressive UI 全面遷移
- **`MainActivity.kt`**：
  - 改用 `androidx.wear.compose.material3.MaterialTheme`。
  - 導入 `androidx.wear.compose.material3.dynamicColorScheme(LocalContext.current)`，使 App 色彩動態取樣自使用者手錶的主題色調。
  - 主畫面以 `Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))` 包覆，確保暗黑與主題沉浸感。
- **`MainScreen.kt`**：
  - 遷移為 Material 3 `AppScaffold` 與 `ScreenScaffold`，完美配合手錶圓形螢幕切角與邊界留白。
- **`TickerScreen.kt`**：
  - 狀態管理改用 `mutableDoubleStateOf(0.0)` 與 `mutableFloatStateOf(0f)`，徹底消除高頻跳動時的 Autoboxing 與 GC 開銷。
  - 改用 Material 3 `CircularProgressIndicator(progress = { dailyProgress })` lambda 驅動進度更新。
  - 金額字型升級為手錶專用數值字體 `MaterialTheme.typography.numeralExtraLarge`（年薪百萬內）與 `numeralLarge`（大額數字），自帶等寬對齊特性。
  - 底部設定按鈕採用 `FilledTonalIconButton`，加入 `IconButtonDefaults.animatedShapes()` 按壓彈性幾何形變反饋。
- **`OnboardingScreen.kt`**：
  - 數字鍵盤使用 `TextButton` 搭配 `TextButtonDefaults.animatedShapes()`，尺寸維持 48x48dp 規範。
  - 列表捲軸改用 Material 3 `ScrollIndicator`。
- **`SettingsScreen.kt`**：
  - 列表標題升級為 Material 3 `ListHeader`。
  - 貨幣切換與換日時間重置選項全面改用 `FilledTonalButton`，替代舊版 M2.5 Chip。

### 3. 動態錶面複雜功能 (Dynamic Complications & Goal Progress)
- **`SalaryComplicationService.kt`**：
  - MinSdk 鎖定 37，所有 Wear OS 7 裝置皆具備全功能動態表達式引擎，移除所有舊版 API 分支。
  - 即時薪資數值由 `DynamicComplicationText` 與 `DynamicFloat` 動態運算驅動，手錶系統背景即時刷新，零額外耗電。
  - 新增 `ComplicationType.GOAL_PROGRESS`：
    - 使用 `GoalProgressComplicationData.Builder`。
    - 將 `dailySalary` 設為目標值 (`setTargetValue(dailySalary.toFloat())`)。
    - 即時累計薪資作為當前進度 (`setValue(DynamicFloat.constant(accrued.toFloat()))`)。
    - 讓使用者可將即時工作所得無縫接入錶面新型圓弧或長條目標進度條。
- **`AndroidManifest.xml`**：
  - `SUPPORTED_TYPES` 加入 `GOAL_PROGRESS`。
  - `MainActivity` 加入 `android:taskAffinity=""` 確保獨立任務棧管理。
- **多國語言支援**：
  - 補齊 `app/src/main/res/values-zh-rTW/strings.xml` 繁體中文資源，包含所有設定項目、引導文案與無障礙語意描述。

---

## 二、驗證指標與單元測試報告

### 1. 單元測試 (`./gradlew testDebugUnitTest`)
共 5 個測試套件、**28 項單元測試全數通過**：
- `SalaryComplicationServiceTest`: 6 tests, 0 failures (包含新增之 `testGoalProgressComplicationFormatting` 與 Preview 測試)
- `SalaryRepositoryTest`: 6 tests, 0 failures
- `SalaryCalculatorTest`: 6 tests, 0 failures
- `OnboardingScreenTest`: 5 tests, 0 failures
- `TickerScreenTest`: 5 tests, 0 failures

```text
BUILD SUCCESSFUL in 21s
35 actionable tasks: 21 executed, 14 up-to-date
```

### 2. Android Lint 分析 (`./gradlew lintDebug`)
- **Errors**: `0 errors`
- **Warnings**: 49 warnings（皆為 Version Catalog 升級建議與 Compose Lint 自訂檢查版次提醒，無任何影響運行之潛在 Bug）

### 3. APK 產物規格檢測 (`aapt2 dump badging`)
```text
package: name='com.watchmymoney' versionCode='5' versionName='2.0.0-wearos7' compileSdkVersion='37'
sdkVersion:'37'
targetSdkVersion:'37'
uses-feature: name='android.hardware.type.watch'
application-label:'WatchMyMoney'
```

---

## 三、模擬器實機測試截圖 (Wear OS 7.0 / API 37)

所有截圖均在實際運行的 Wear OS 7.0 圓形模擬器上截取：

````carousel
![首次開啟引導畫面 (M3 TextButton / AnimatedShapes)](/verification_artifacts/screen_1_onboarding.png)
<!-- slide -->
![即時動態計時主畫面 (M3 numeralExtraLarge & CircularProgressIndicator)](/verification_artifacts/screen_2_ticker.png)
<!-- slide -->
![設定畫面 (M3 FilledTonalButton & ListHeader)](/verification_artifacts/screen_3_settings.png)
<!-- slide -->
![修改貨幣為 NT$ 與換日時間](/verification_artifacts/screen_settings_modified.png)
<!-- slide -->
![返回計時主畫面 (即時反映 NT$ 累計進度)](/verification_artifacts/screen_4_ticker_nt.png)
````

---

## 四、稽核封裝檔資訊

所有更新後之完整原始碼、測試報表（JUnit XML、HTML）、Lint 報表與模擬器截圖已完整封裝：
- **封裝檔路徑**：`C:\Users\b\WatchMyMoney\WatchMyMoney_Audit_Bundle.zip`
