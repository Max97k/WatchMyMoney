# 跨裝置投資組合追蹤精煉與產品級硬化設計規格書

* **作者：** Max97k
* **狀態：** Approved (架構決策已確認)
* **日期：** 2026-10-31

--------------------------------------------------------------------------------

## 1. 概述 (Overview)

WatchMyMoney 正從一個獨立的 Wear OS 工時即時薪資跳錶應用程式，轉型為涵蓋手機伴侶端（`:phone`）與智慧手錶端（`:wear`）的雙核心個人資產監控套件，並透過 `:core-model` 的共用資料合約串聯。

本專案鎖定 2026 年 6 月 16 日正式發布之 **Wear OS 7.0（基於 Android 17，API 37）** 與最新 Android 17 旗艦標準。雖然先前的管線實作（Room 本地資料庫、WorkManager 背景排程、Play Services Wearable Data Layer 跨裝置傳輸與手錶 DataStore 快取）已完成工程驗證原型（PoC），但目前系統在端到端體驗上存在顯著的 UI/UX 斷層、財務計算誤差，以及設計一致性缺失。本規格書旨在將現有管線重構成為具備確定性財務數據計算、即時雙向狀態回饋、垂直整合單一儀表板，以及深度系統整合的產品級個人資產追蹤解決方案。

## 2. 問題陳述 (The Problem)

目前的實作在以下四個維度存在架構、易用性與計算層面的缺陷：

### 2.1 手機端狀態反饋與互動斷層
* 在 `PortfolioScreen.kt` 新增或修改持倉後，畫面完全缺乏即時回饋，使用者無法得知最新市價與匯率是否抓取成功、手錶是否已完成同步。
* `AddHoldingDialog` 採用擁擠的傳統對話框，缺乏即時股票代號驗證、幣別自動偵測，且完全無法對現有持倉進行編輯（只能整筆刪除重填）。
* `PortfolioSyncWorker.kt` 中將基準幣別硬編碼為 `USD`，無法反映台灣使用者的 `TWD` 習慣。

### 2.2 手錶端導覽與穿戴體驗割裂
* 當手錶未設定年薪（`annualSalary <= 0`）時，若使用者點擊投資組合的 Complication 或 Tile 進入手錶 App，會強制被攔截並跳轉至薪資 `OnboardingScreen`，無法瀏覽投資明細。
* `PortfolioTileRenderer.kt` 在啟動 `MainActivity` 的 Intent 中漏傳了 `route=portfolio_detail` 參數，導致點擊 Tile 後打開的卻是薪資跳錶畫面。
* `PortfolioDetailScreen.kt` 將 7 個時間週期排成兩排高度僅約 22dp 的自訂按鈕，遠低於 Wear OS 官方規定的 48dp 最小觸控目標，且缺乏手錶實體旋轉錶冠（Rotary Scroll）支援。
* 手錶持倉明細頁面頂部未配置 Wear OS 規範必備的系統時間元件（`TimeText`）。

### 2.3 財務計算邏輯與快取嚴謹度問題
* `PortfolioMathEngine.kt` 完全未計算買入均價（`costBasis`）的未實現總損益，僅將其作為抓不到市價時的 fallback 備用數值。使用者辛苦輸入成本價，卻看不到真實的總報酬金額與報酬率。
* 多週期歷史報酬率計算使用陣列索引平移（`sortedCloses[size - offset]`），忽略交易日與日曆日的差異，在歷史天數不足時會產生重疊的錯誤報酬率。
* `MarketRemoteDataSource.kt` 在每次 15 分鐘背景輪詢時，都會全量抓取 1 年歷史日 K 線，缺乏本地快取機制，極易觸發 Yahoo Finance 的 HTTP 429 速率限制（Rate-Limiting）。

### 2.4 最新系統版本與官方美學規範落差
* 手機端未實作 Android 17 強制的 Edge-to-Edge（邊到邊全螢幕）版面，未啟用 Material 3 Dynamic Color（動態配色），且 UI 仍直接耦合 Room DB 與 WorkManager，缺乏 `ViewModel` 與 `StateFlow` 架構分層。
* 漲跌色彩硬編碼為西方習慣（綠漲紅跌），未提供台灣習慣的「紅漲綠跌」切換機制。
* 雙模組 SDK 版本不一致（手錶設定為 API 37，手機卻停留在 API 34）。

## 3. 目標 (Goals)

* **目標 1：手機端閉環資產管理介面**：實作符合邊到邊規範的 Material 3 手機介面，包含頂部資產總覽 Hero Card（總淨值、多週期報酬、上次同步時間、手錶連線狀態 Badge）、用於新增/編輯持倉的 `ModalBottomSheet`（具備幣別自動選擇與即時代號驗證），並支援自訂基準幣別（`TWD` / `USD` / `EUR` / `JPY`）。
* **目標 2：嚴謹的財務計算引擎與雙層快取**：計算總投入成本、未實現總損益金額、總報酬率，以及標準交易日歷史報酬（`1D`、`3D`、`5D`、`1M`、`3M`、`6M`、`1Y`、`Total`）。在 Room 中快取歷史日收盤價（24 小時更新一次），15 分鐘輪詢僅抓取輕量即時報價。
* **目標 3：手錶端垂直捲動統一財務儀表板（方案 C）**：手錶首頁採用垂直捲動（`ScalingLazyColumn`）整合薪資即時跳錶（上）與投資組合總覽（中）及持倉明細（下）。當由 Tile 或 Complication 的 Deep Link 進入時，平滑自動捲動至投資組合區塊且不阻擋未填年薪之使用者。當薪資卡片捲出螢幕或處於微光模式時自動暫停 60fps 渲染迴圈以確保極致續航。頂部嵌入標準 `TimeText`，選單支援旋轉錶冠滾動。
* **目標 4：現代 Android 17 / Wear OS 7 架構與偏好設定**：手機端遷移至 `ViewModel` + `StateFlow` + `collectAsStateWithLifecycle()`。加入 App Settings 供使用者自由切換市場漲跌顏色習慣（台股紅漲綠跌 vs. 國際綠漲紅跌）、首頁首要損益指標（未實現總損益 Total Return vs. 當日漲跌 1D）與基準幣別。雙模組全面對齊至 Android 17 / Wear OS 7.0（API 37）。
* **目標 5：Glance 桌面小工具與 Tile 現代化**：小工具採用 `GlanceTheme.colors` 與 `PreferencesGlanceStateDefinition`，支援手動刷新按鈕與點擊跳轉 App。

## 4. 非目標 (Non-Goals)

* **非目標 1：手錶端發起直接網路請求**：手錶端維持 100% 離線架構，不持有任何 API Key，不直接發出 HTTP 請求或建立 Socket 連線。
* **非目標 2：手錶端複雜圖表渲染**：不在手錶圓形小螢幕上渲染即時分鐘 K 線或高密度走勢圖，以保障續航力與排版清晰度。
* **非目標 3：多用戶雲端後端伺服器**：不建立外部伺服器、雲端資料庫或帳號登入系統。資料嚴格存放於裝置本地端（手機 Room、手錶 DataStore），傳輸完全依賴 Google Play Services 藍牙/本機通道。
* **非目標 4：次秒級即時行情串流**：市場行情維持每 15 分鐘背景輪詢或手動單次觸發，不引入毫秒級 WebSocket 推播。

## 5. 已確認之核心設計決策 (Resolved Design Decisions)

### 決策 1：手錶端首頁導覽架構採「方案 C：垂直捲動統一財務總覽儀表板 (Unified Financial Glance Home)」
* 手錶首頁（`MainScreen.kt`）採用單一 `ScalingLazyColumn`：
  1. **頂部區塊**：即時工資跳錶卡片（60fps 滾動跳錶、暫停/繼續按鈕、薪資設定按鈕；若未設定年薪，顯示提示引導設定，但不阻擋下方內容）。
  2. **中部區塊**：個人投資組合總覽卡片（總資產折合基準幣別、首選報酬率指標膠囊、最後更新時間徽章）。
  3. **底部區塊**：持倉明細與 48dp 旋轉錶冠週期選擇器（支援 `1D`、`3D`、`5D`、`1M`、`3M`、`6M`、`1Y`、`Total`）。
* **電池續航防護機制**：監控 `LazyListState` 可視範圍。當薪資卡片捲出螢幕頂端、或手錶進入 Ambient 模式時，立即暫停 Choreographer 60fps 渲染迴圈，杜絕背景運算耗電。
* **Deep Link 自動定位**：當使用者由投資組合 Complication 或 Tile 喚醒 App（Intent 帶有 `route=portfolio_detail`）時，畫面透過協程平滑自動捲動（`animateScrollToItem`）至投資組合總覽區塊。

### 決策 2：加入完整 App Settings 使用者自訂偏好
* 於手機端設定介面（透過 DataLayer 自動同步至手錶 DataStore 與 Glance Widget）：
  1. **市場漲跌色彩模式**：使用者可自由切換「台灣/東亞慣用（紅漲綠跌）」或「國際/歐美慣用（綠漲紅跌）」。
  2. **首頁首要報酬指標**：可指定預設顯示「未實現總損益（Total Return / 相對於買入成本）」或「當日市價漲跌（1D Today's Change）」。
  3. **基準幣別（Base Currency）**：支援 `TWD`、`USD`、`EUR`、`JPY`。

### 決策 3：鎖定 Wear OS 7.0（基於 Android 17，API 37）
* 正式對齊 2026 年 6 月 16 日發布之 Wear OS 7（Android 17）：
  * `:wear` 模組：維持並正名 `compileSdk = 37`、`targetSdk = 37`、`minSdk = 37`（純 Wear OS 7 原生運行環境）。
  * `:phone` 模組：全面升級對齊至 `compileSdk = 37`、`targetSdk = 37`，啟用 Android 17 最新邊到邊視窗邊距（WindowInsets）與流暢預測性返回機制。

--------------------------------------------------------------------------------

## 6. 技術方案與架構設計 (Technical Plan)

### 6.1 資料流架構圖

```mermaid
flowchart TD
    subgraph MobileApp [手機伴侶端 :phone (Android 17 / API 37)]
        UI[PortfolioScreen M3 + ViewModel] -->|新增 / 編輯 / 刪除| Repo[PortfolioRepository]
        Settings[App Settings: 幣別 / 色彩 / 預設指標] -->|寫入偏好| DataStorePref[(DataStore Preferences)]
        Repo -->|寫入持倉| RoomDB[(Room DB: HoldingEntity & PriceCache)]
        Repo -->|觸發更新| WM[WorkManager: PortfolioSyncWorker]
        WM -->|15分鐘排程 / 手動刷新| MarketDS[MarketRemoteDataSource]
        MarketDS -->|抓取報價與匯率| YahooAPI[外部市場行情 API]
        MarketDS -->|快取日收盤價| RoomDB
        WM -->|計算成本與多週期報酬| MathEngine[PortfolioMathEngine]
        MathEngine -->|產出完整快照 DTO| SyncWorker[PortfolioSyncWorker]
        SyncWorker -->|更新小工具配色與數值| Glance[PortfolioGlanceWidget]
        SyncWorker -->|putDataItem /portfolio/snapshot| DataClient[Wearable DataClient]
    end

    subgraph WearableOS [手錶端 :wear (Wear OS 7.0 / API 37)]
        DataClient -->|藍牙 / Play Services| Listener[PortfolioWearableListenerService]
        Listener -->|寫入快照與偏好| DataStore[(DataStore Preferences)]
        DataStore -->|Reactive Flow| WearRepo[PortfolioRepository]
        WearRepo -->|提供錶面數據與配色| Complications[PortfolioComplicationService]
        WearRepo -->|建構 Tile 佈局與 DeepLink| Tile[PortfolioTileRenderer]
        WearRepo -->|統一儀表板狀態| MainScreen[MainScreen: 垂直整合儀表板]
        MainScreen -->|頂部卡片| SalaryCard[工資跳錶卡片 (視界外暫停 60fps)]
        MainScreen -->|中部卡片| PortfolioHero[投資總覽 Hero Card]
        MainScreen -->|底部明細| HoldingList[持倉清單與旋轉錶冠週期選單]
        Tile -->|Intent route=portfolio_detail| MainActivity[MainActivity]
        Complications -->|Intent route=portfolio_detail| MainActivity
        MainActivity -->|自動捲動至投資區塊| MainScreen
    end
```

---

### 6.2 各子系統詳細設計

#### A. 手機端介面與狀態管理 (`:phone`)
1. **全螢幕邊到邊（Edge-to-Edge）與 Android 17 動態配色**：
   * `phone/MainActivity.kt` 於 `setContent` 前呼叫 `enableEdgeToEdge()`。
   * 配置 `dynamicLightColorScheme(context)` 與 `dynamicDarkColorScheme(context)`。
2. **ViewModel 與狀態模型**：
   * 建立 `PortfolioViewModel`，封裝 Room 資料庫存取、DataStore 偏好與 WorkManager 排程。
   * 對外暴露 `uiState: StateFlow<PortfolioUiState>`，包含：
     * `holdings: List<HoldingUiItem>`（包含現價、成本價、未實現損益、今日漲跌幅）。
     * `summary: PortfolioSummaryUiModel`（總資產淨值、未實現總損益、選取週期報酬、上次同步時間、基準幣別）。
     * `settings: PortfolioSettings`（色彩偏好、預設指標、基準幣別）。
     * `syncStatus: SyncStatus`（`Idle`、`Syncing`、`Success`、`Error(message)`）。
     * `watchConnectionState: WatchConnectionState`（`Connected(nodeName)`、`Disconnected`、`Syncing`）。
3. **Hero Card、BottomSheet 與 Settings 介面**：
   * **總覽卡片（Hero Card）**：以基準幣別大字顯示總淨值、損益膠囊（`1D`、`3D`、`5D`、`1M`、`3M`、`6M`、`1Y`、`Total`）、上次更新時間與手錶連線狀態燈號。
   * **持倉編輯頁（`AddEditHoldingBottomSheet`）**：採用 `ModalBottomSheet`，點擊現有持倉即可載入舊資料直接編輯；輸入代號自動偵測後綴判斷幣別（如 `.TW` 自動預選 `TWD`），並支援即時連網驗證行情。
   * **App Settings 對話框**：支援切換基準幣別（`TWD`、`USD`、`EUR`、`JPY`）、色彩偏好（台股紅漲綠跌 vs. 國際綠漲紅跌），以及首選指標（Total Return vs. 1D）。

#### B. 行情抓取與兩層快取機制 (`:phone`)
1. **歷史收盤價本地快取**：
   * 建立 Room 資料表 `HistoricalCloseEntity(symbol, date, closePrice, updatedAtEpoch)`。
   * 1 年歷史日 K 線每檔股票每 24 小時僅需抓取一次並寫入本地快取。
   * 15 分鐘的定時背景同步僅需請求即時報價小封包（減少 >90% 頻寬與 CPU 負載），杜絕頻繁請求遭到封鎖的風險。
2. **清除硬編碼憑證**：
   * 移除 `System.getenv()` 與原始碼中的假金鑰，改由標準 HTTP 標頭直接請求公開市場報價。

#### C. 財務數學計算引擎 (`:phone`)
1. **買入成本與未實現損益計算**：
   * 總投入成本：`totalCost = sum(holding.shares * holding.costBasis * fxRate)`。
   * 當前總市值：`totalValue = sum(holding.shares * currentPrice * fxRate)`。
   * 未實現損益金額：`totalReturnAmount = totalValue - totalCost`。
   * 總報酬率：`totalReturnRate = if (totalCost > 0) (totalReturnAmount / totalCost) * 100.0 else 0.0`。
2. **標準交易日週期推算**：
   * 修正陣列平移計算：`1D = 1 個交易日`、`3D = 3 個交易日`、`5D = 5 個交易日`、`1M = 21 個交易日`、`3M = 63 個交易日`、`6M = 126 個交易日`、`1Y = 252 個交易日`。歷史長度不足時進行邊界檢查。

#### D. 共用資料傳輸合約 (`:core-model`)
擴充 `PortfolioSnapshotDto` 以承載完整指標與偏好：
```kotlin
@Serializable
data class PortfolioSnapshotDto(
    val totalValue: Double,
    val baseCurrency: String,
    val totalCostBasis: Double,
    val totalReturnAmount: Double,
    val totalReturnRate: Double,
    val periodReturns: Map<String, Double>, // "1D", "3D", "5D", "1M", "3M", "6M", "1Y", "Total"
    val topHoldings: List<HoldingSnapshotDto>,
    val updatedAtEpochMs: Long,
    val isMarketOpen: Boolean,
    val colorConvention: String = "TW", // "TW" 或 "US"
    val preferredMetric: String = "TOTAL" // "TOTAL" 或 "1D"
)

@Serializable
data class HoldingSnapshotDto(
    val symbol: String,
    val name: String,
    val shares: Double,
    val currentPrice: Double,
    val costBasis: Double,
    val currency: String,
    val unrealizedPnl: Double,
    val returnRate: Double
)
```

#### E. 手錶端垂直整合首頁與生命週期最佳化 (`:wear`)
1. **垂直捲動統一財務首頁（`MainScreen.kt` - 方案 C）**：
   * 採用 `ScalingLazyColumn` 統一構建首頁：
     - **上層：工資即時跳錶卡片**：顯示今日累積工資、60fps 位數滾動跳錶、暫停/繼續按鈕。未設定年薪時顯示提示按鈕引導設定，不阻擋下方內容。
     - **中層：投資組合總覽卡片**：以基準幣別呈現總淨值、首選指標膠囊（依設定呈現 Total Return 或 1D）、更新時間與離線徽章。
     - **下層：持倉明細與旋轉錶冠週期選單**：單一 48dp 週期切換元件（支援實體旋轉錶冠滾動切換）與各持股卡片。
   * **60fps 迴圈省電生命週期防護**：
     - 透過 `rememberLazyListState()` 監聽頂部薪資卡片的可視狀態。當使用者向下捲動使薪資卡片完全離開可視區域，或手錶進入 Ambient 模式時，立即暫停 Choreographer 60fps 渲染迴圈，杜絕背景無效運算。
2. **Deep Link 自動平滑定位**：
   * 當手錶由投資組合 Complication 或 Tile 喚醒（帶有 `route=portfolio_detail`）時，`MainActivity` 接收參數，`MainScreen` 觸發 `coroutineScope.launch { listState.animateScrollToItem(portfolioIndex) }` 自動平滑捲動至投資組合區塊。
3. **Tile 點擊導引修正**：
   * 在 `PortfolioTileRenderer.kt` 的 `AndroidActivity.Builder` 補上 `.addKeyToExtraMapping("route", ActionBuilders.stringExtra("portfolio_detail"))`。
4. **系統頂部安全區規範**：
   * 頂部加入標準 `TimeText`，整合 Wear OS 7 彎曲滾動條與邊界響應式邊距。

#### F. Glance 桌面小工具 (`:phone`)
1. 全面改用 `PreferencesGlanceStateDefinition` 與 `GlanceTheme.colors`。
2. 右上角加入手動重新整理按鈕，並支援點擊小工具本體開啟手機 App。

--------------------------------------------------------------------------------

## 7. 替代方案評估 (Alternatives Considered)

### 方案 1：由手錶獨立發起網路連線抓取行情
* **優點**：手機不在身邊時手錶仍能更新數據。
* **缺點**：手錶電池容量極小（300–450mAh），頻繁建立 TLS 與解析大量 JSON 會造成嚴重耗電與發熱；手錶藍牙 Proxy 網路延遲高且不穩定。
* **淘汰原因**：嚴重違背 Wear OS 穿戴裝置的電池續航設計準則。

### 方案 2：在手錶螢幕上直接新增與編輯持倉
* **優點**：手錶具備完整獨立性。
* **缺點**：在 1.2" 圓形螢幕上輸入股票代號（`2330.TW`）、小數股數與價格極度容易誤觸。
* **淘汰原因**：手錶定位為「快速瀏覽（Glanceable）」，手機才是最佳的資料輸入與維護環境。

### 方案 3：首頁採用水平左右分頁（方案 B - HorizontalPager）
* **優點**：薪資與投資組合視覺上完全獨立。
* **缺點**：手錶橫向滑動與系統手勢（如從左緣滑動返回、滑出 Tile 輪播）產生嚴重手勢衝突，容易誤觸返回；且使用者無法在同一眼看到今日勞動收入與資本資產。
* **淘汰原因**：經綜合評估，方案 C（垂直捲動統一儀表板）在手錶操作上更為自然，且搭配旋轉錶冠滾動體驗極佳。

### 方案 4：架設中央雲端伺服器（Firebase / Supabase）
* **優點**：跨平台網頁支援與集中化輪詢。
* **缺點**：需負擔伺服器租金、需要使用者註冊登入，且將敏感個人資產暴露在雲端具有資安隱私風險。
* **淘汰原因**：違背 WatchMyMoney 100% 離線、隱私第一、零雲端成本的核心理念。

--------------------------------------------------------------------------------

## 8. 詳細實施步驟與修改檔案清單 (Detailed Implementation Plan)

### 預計建立與修改之檔案清單

#### 1. `core-model/src/main/java/com/watchmymoney/model/PortfolioSnapshotDto.kt` (修改)
* **變更內容**：擴充欄位包含 `totalCostBasis`、`totalReturnAmount`、`totalReturnRate`、`periodReturns`、`colorConvention`、`preferredMetric`，並於 `HoldingSnapshotDto` 增加成本與個別損益。

#### 2. `core-model/src/test/java/com/watchmymoney/model/PortfolioSnapshotDtoTest.kt` (修改)
* **變更內容**：更新單元測試，驗證擴充後 DTO 之序列化與反序列化相容性。

#### 3. `phone/build.gradle.kts` (修改)
* **變更內容**：升級 `compileSdk` 與 `targetSdk` 至 37（對齊 Android 17），確認 DataStore、Glance、Material 3 依賴項版本。

#### 4. `wear/build.gradle.kts` (修改)
* **變更內容**：維持並正名 `compileSdk = 37`、`targetSdk = 37`、`minSdk = 37`（對齊 Wear OS 7.0），優化測試任務配置。

#### 5. `phone/src/main/AndroidManifest.xml` (修改)
* **變更內容**：將主題參照更換為符合邊到邊規範之 Material 3 主題。

#### 6. `phone/src/main/res/values/themes.xml` (建立)
* **變更內容**：定義 `Theme.WatchMyMoneyPhone`，繼承自 `Theme.Material3.DayNight.NoActionBar`，設定透明系統列。

#### 7. `phone/src/main/res/values/strings.xml` (修改)
* **變更內容**：新增 Hero Card、狀態膠囊、BottomSheet 與 Settings（幣別、色彩慣用、首選指標）之英文文字資源。

#### 8. `phone/src/main/res/values-zh-rTW/strings.xml` (建立)
* **變更內容**：提供手機端完整繁體中文在地化字串。

#### 9. `phone/src/main/java/com/watchmymoney/phone/data/local/HistoricalPriceEntity.kt` (建立)
* **變更內容**：Room 歷史收盤價資料表實體（`symbol`, `date`, `closePrice`, `updatedAtEpoch`）。

#### 10. `phone/src/main/java/com/watchmymoney/phone/data/local/HistoricalPriceDao.kt` (建立)
* **變更內容**：歷史收盤價之新增、查詢與過期清理 DAO。

#### 11. `phone/src/main/java/com/watchmymoney/phone/data/local/AppDatabase.kt` (修改)
* **變更內容**：註冊 `HistoricalPriceEntity`，暴露 `historicalPriceDao()`，升級資料庫版本。

#### 12. `phone/src/main/java/com/watchmymoney/phone/data/remote/MarketRemoteDataSource.kt` (修改)
* **變更內容**：引入日 K 線快取防護（24 小時內不重複抓取整年），15 分鐘定時排程改抓輕量報價；清理硬編碼假憑證。

#### 13. `phone/src/main/java/com/watchmymoney/phone/logic/PortfolioMathEngine.kt` (修改)
* **變更內容**：實作未實現總損益與總報酬率計算；修正交易日平移天數與長度不足之邊界處理。

#### 14. `phone/src/main/java/com/watchmymoney/phone/sync/PortfolioSyncWorker.kt` (修改)
* **變更內容**：讀取使用者自訂基準幣別、色彩慣用與首選指標偏好，將計算完備之快照發送至手錶與 Glance 小工具。

#### 15. `phone/src/main/java/com/watchmymoney/phone/data/repository/PhonePortfolioRepository.kt` (建立)
* **變更內容**：封裝 Room 持倉、歷史收盤價、偏好設定、手動刷新排程與手錶連線節點狀態偵測。

#### 16. `phone/src/main/java/com/watchmymoney/phone/ui/PortfolioViewModel.kt` (建立)
* **變更內容**：提供 `StateFlow<PortfolioUiState>`，實現手機端介面與業務邏輯解耦。

#### 17. `phone/src/main/java/com/watchmymoney/phone/MainActivity.kt` (修改)
* **變更內容**：呼叫 `enableEdgeToEdge()` 並套用 Android 17 Material 3 動態配色主題。

#### 18. `phone/src/main/java/com/watchmymoney/phone/ui/PortfolioScreen.kt` (修改)
* **變更內容**：全面升級為邊到邊版面，整合 Hero Card、持倉卡片損益資訊、下拉刷新、ModalBottomSheet 與 Settings 對話框。

#### 19. `phone/src/main/java/com/watchmymoney/phone/ui/components/PortfolioHeroCard.kt` (建立)
* **變更內容**：渲染總資產淨值、損益膠囊、上次更新時間與手錶連線狀態燈號。

#### 20. `phone/src/main/java/com/watchmymoney/phone/ui/components/AddEditHoldingBottomSheet.kt` (建立)
* **變更內容**：新增與編輯持倉專用之 Material 3 ModalBottomSheet。

#### 21. `phone/src/main/java/com/watchmymoney/phone/ui/components/PortfolioSettingsDialog.kt` (建立)
* **變更內容**：設定對話框，提供基準幣別、紅綠色彩模式、首選損益指標切換。

#### 22. `phone/src/main/java/com/watchmymoney/phone/widget/PortfolioGlanceWidget.kt` (修改)
* **變更內容**：採用 `GlanceTheme.colors`，依設定呈現紅綠色彩，新增手動刷新圖示與點擊跳轉行為。

#### 23. `wear/src/main/java/com/watchmymoney/MainActivity.kt` (修改)
* **變更內容**：解析傳入 Intent 之 `route` 參數並傳入 `MainScreen`。

#### 24. `wear/src/main/java/com/watchmymoney/ui/MainScreen.kt` (修改)
* **變更內容**：實作方案 C 垂直整合儀表板（薪資卡片在上，投資總覽在中，明細在下）。監聽滾動位置在薪資卡片不可視時暫停 60fps 迴圈；接收 `route=portfolio_detail` 自動平滑捲動至投資區塊。

#### 25. `wear/src/main/java/com/watchmymoney/portfolio/ui/PortfolioDetailScreen.kt` (修改/整合)
* **變更內容**：提取組件整合入 `MainScreen` 儀表板，嵌入 `TimeText`，支援 48dp 旋轉錶冠週期切換元件與個人化色彩模式。

#### 26. `wear/src/main/java/com/watchmymoney/portfolio/tile/PortfolioTileRenderer.kt` (修改)
* **變更內容**：修復點擊 Action，補入 `route=portfolio_detail`。

#### 27. `wear/src/main/java/com/watchmymoney/portfolio/complication/PortfolioComplicationService.kt` (修改)
* **變更內容**：支援基準幣別、首選指標與紅綠漲跌語意色呈現。

#### 28. `wear/src/main/res/values-zh-rTW/strings.xml` (修改)
* **變更內容**：補全所有投資組合明細、Tile 與 Complication 繁體中文字串。

#### 29. `phone/src/test/java/com/watchmymoney/phone/PortfolioMathEngineTest.kt` (修改)
* **變更內容**：驗證總報酬、成本基礎、交易日平移與幣別轉換之單元測試。

#### 30. `wear/src/test/java/com/watchmymoney/ui/MainScreenUnifiedDashboardTest.kt` (建立)
* **變更內容**：Robolectric UI 測試，驗證垂直儀表板捲動、Deep Link 自動定位與 TimeText 存在性。

---

## 9. 驗證計畫 (Verification Plan)

* **單元測試與 Robolectric 測試**：
  * 執行 `./gradlew test`，涵蓋三個模組的所有測試案例。
  * 驗證 `PortfolioMathEngineTest` 涵蓋正報酬、負報酬、零報酬以及歷史天數不足之極端情況。
* **靜態分析與 Lint 檢查**：
  * 執行 `./gradlew lintDebug`，檢查 Edge-to-Edge 邊界間隔、資源參照完整度與 Wear OS 觸控尺寸規範。
* **編譯驗證**：
  * 執行 `./gradlew assembleDebug`，驗證全模組打包與簽名相容性。

--------------------------------------------------------------------------------

*Drafted with EGM*
