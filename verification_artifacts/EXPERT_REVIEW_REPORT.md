# WatchMyMoney 專家改版評估報告

本報告針對上傳的專家改版壓縮包進行了完整的代碼對比、工具鏈構建、靜態分析與模擬器適配測試。

---

## 執行結論：**目前無法直接編譯與模擬器運行**

> [!CAUTION]
> **構建結果：BUILD FAILED**  
> 專家提供的修改包處於**未完成 / 遺漏關鍵代碼與資源**的半成品狀態。存在 **3 大阻礙編譯的致命問題**，修復前無法生成 APK，亦無法在模擬器上部署與測試。

---

## 致命問題深度剖析

### 1. 代碼遺漏：缺少 `SalaryViewModel` 與 `SettingsScreen`（Kotlin 編譯崩潰）
在 [`MainScreen.kt`](file:///C:/Users/b/WatchMyMoney/temp_zip_extract/app/src/main/java/com/watchmymoney/ui/MainScreen.kt) 中：
- 第 20 行引用了 `viewModel: SalaryViewModel = viewModel()`
- 第 57 行引用了 `SettingsScreen(...)`
- 第 63/66/76 行調用了 `viewModel.updateCurrencySymbol`、`viewModel.updateResetHour`、`viewModel.updateAnnualSalary`
- **問題**：在整個專案目錄及壓縮包中，**完全沒有任何 `SalaryViewModel.kt` 或 `SettingsScreen.kt` 文件**，導致 Kotlin 編譯器拋出 20 多個 `Unresolved reference` 錯誤。

```text
e: MainScreen.kt:20:16 Unresolved reference 'SalaryViewModel'.
e: MainScreen.kt:57:17 Unresolved reference 'SettingsScreen'.
e: MainScreen.kt:63:35 Unresolved reference 'updateCurrencySymbol'.
e: MainScreen.kt:66:35 Unresolved reference 'updateResetHour'.
e: MainScreen.kt:76:35 Unresolved reference 'updateAnnualSalary'.
```

---

### 2. 資源遺漏：缺少主題樣式與 Complication 圖標（AAPT2 資源打包失敗）
在 [`AndroidManifest.xml`](file:///C:/Users/b/WatchMyMoney/temp_zip_extract/app/src/main/AndroidManifest.xml) 與 [`SalaryComplicationService.kt`](file:///C:/Users/b/WatchMyMoney/temp_zip_extract/app/src/main/java/com/watchmymoney/complication/SalaryComplicationService.kt) 中：
- `AndroidManifest.xml` 設定了 `android:theme="@style/Theme.App"` 與 `@style/Theme.App.Starting`
- 清單與錶盤服務引用了 `@drawable/ic_complication`
- **問題**：在 `app/src/main/res/values/` 下**沒有任何** `themes.xml` 或 `styles.xml`；在 `app/src/main/res/drawable/` 下**只有 `ic_launcher.xml`，根本沒有 `ic_complication.xml`**。
- **AAPT2 錯誤日誌**：
```text
ERROR: AAPT: error: resource style/Theme.App not found.
ERROR: AAPT: error: resource style/Theme.App.Starting not found.
ERROR: AAPT: error: resource drawable/ic_complication not found.
```

---

### 3. 依賴與 SDK 版本衝突（AAR Metadata 檢查失敗）
在 [`gradle/libs.versions.toml`](file:///C:/Users/b/WatchMyMoney/temp_zip_extract/gradle/libs.versions.toml) 與 [`app/build.gradle.kts`](file:///C:/Users/b/WatchMyMoney/temp_zip_extract/app/build.gradle.kts) 中：
- 專家將 Splash Screen 依賴更新為：
  ```toml
  coreSplashscreen = "1.2.0"
  ```
- **衝突點**：
  - `androidx.core:core-splashscreen:1.2.0` 強制要求 `compileSdk >= 35` 且 `AGP >= 8.6.0`。
  - 但專家配置的 `app/build.gradle.kts` 中 `compileSdk = 34`，`AGP = 8.5.2`。
  - 觸發 Gradle 構建中斷：
  ```text
  Execution failed for task ':app:checkDebugAarMetadata'.
  > Dependency 'androidx.core:core-splashscreen:1.2.0' requires libraries and applications to compile against version 35 or later of the Android APIs.
  > Dependency 'androidx.core:core-splashscreen:1.2.0' requires Android Gradle plugin 8.6.0 or higher.
  ```
  *(注：若調整為穩定的 `1.0.1` 則可相容 compileSdk 34)*。

---

### 4. Java 運行環境相容性說明
- 本地機器安裝的 Android Studio JBR 為 **Java 25 (25.0.3)**。
- 專家版本指定的 Gradle 8.7 內建的 Kotlin DSL 無法解析 Java 25 版本字串（`IllegalArgumentException: 25.0.3`）。
- 我們已在本地配置了 **Eclipse Temurin JDK 17**，後續編譯必須指定 `JAVA_HOME` 指向 JDK 17。

---

## 專家改版的設計亮點（值得肯定的方向）

雖然專家在交付文件時遺漏了源代碼，但改版的架構方向非常優秀且符合 Wear OS 官方最佳實踐：

1. **手錶端導航與路由**：
   - 引入 `SwipeDismissableNavHost`，支援手勢滑動返回，並將功能清晰切分為 `ticker`（計數）、`onboarding`（初次薪資引導）、`settings`（貨幣與換日小時設置）。
2. **無障礙優化（TalkBack Accessibility）**：
   - 在 [`TickerScreen.kt`](file:///C:/Users/b/WatchMyMoney/temp_zip_extract/app/src/main/java/com/watchmymoney/ui/TickerScreen.kt) 的 60Hz 動畫中，將微秒與小數點的 semantics 遮蔽，僅暴露穩定整數值給無障礙服務，解決了 TalkBack 語音合成崩潰問題。
3. **Wear OS 動態表達式錶盤 Complication**：
   - 在 [`SalaryComplicationService.kt`](file:///C:/Users/b/WatchMyMoney/temp_zip_extract/app/src/main/java/com/watchmymoney/complication/SalaryComplicationService.kt) 中引入 `DynamicInstant` 與 `DynamicFloat`，手錶表面可以直接在系統平台層依硬體時間計算累積薪資，無需手錶頻繁喚醒 CPU，大幅降低耗電。
4. **WO-V2 手錶觸控規範**：
   - 將鍵盤按鈕與設置圖標嚴格約束至最低 48x48dp 觸控面積。

---

## 模擬器測試狀態說明

- 目前本地已配置的手機模擬器：`aar_pixel8pro`、`Medium_Phone_2`、`medium_phone` 等。
- **Wear OS 模擬器需求**：
  - 本專案宣告了 `<uses-feature android:name="android.hardware.type.watch" />`，雖然可在手機模擬器上以一般 Activity 啟動除錯，但**無法測試手錶旋轉輸入（Rotary Input）、圓形邊緣進度條排版、手勢返回以及最重要的「手錶錶盤複雜功能（Complication）」**。
  - 建議在修復編譯後，於 Android Studio 中啟動或建立一個 **Wear OS (Round / Square, API 33~34)** 模擬器進行測試。

---

## 建議後續行動方案

可選擇以下任一方案推進：

- **方案 A（推薦：由我為您補齊缺少的代碼並完成模擬器編譯與測試）**：
  1. 我將編寫補全缺失的 `SalaryViewModel.kt`（整合 DataStore 與 StateFlow）。
  2. 編寫補全缺失的 `SettingsScreen.kt`（手錶端貨幣與換日時間設定頁面）。
  3. 補齊 `themes.xml`（Splash Screen 主題）與 `ic_complication.xml` 向量圖示。
  4. 將 `coreSplashscreen` 調整為穩定的 `1.0.1`。
  5. 執行完整編譯與單元測試，並在模擬器上啟動驗證。

- **方案 B（向專家索取完整版代碼）**：
  - 向提供該版本的專家反映其遺漏了 `SalaryViewModel.kt`、`SettingsScreen.kt`、`themes.xml` 與 `ic_complication.xml`。
