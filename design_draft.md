# Cross-Device Portfolio Tracking Refinement & Production Hardening

* **Author:** Max97k
* **Status:** Draft
* **Date:** 2026-10-31

--------------------------------------------------------------------------------

## Overview

WatchMyMoney is transitioning from a standalone Wear OS salary ticker into a dual-purpose financial monitoring suite spanning a companion Android mobile application (`:phone`) and a Wear OS smartwatch application (`:wear`), unified via shared data contracts in `:core-model`. 

While the baseline synchronization pipeline (Room database, WorkManager background polling, Play Services Wearable Data Layer, and Wear OS DataStore caching) functions as an initial proof of concept, the current system exhibits severe usability disconnects, financial calculation inaccuracies, and non-compliance with contemporary Android and Wear OS design standards. This project hardens the pipeline into a production-grade personal wealth tracking experience with deterministic financial metrics, bidirectional user feedback, and native system integration.

## The Problem

The current implementation suffers from architectural, usability, and computational defects across four areas:

1. **User Feedback Void on Mobile**:
   * Adding or modifying holdings in `PortfolioScreen.kt` provides no confirmation of market quote fetching, currency conversion status, or synchronization delivery to the watch.
   * `AddHoldingDialog` uses a rigid dialog with plain text fields, lacking inline validation, ticker search, currency auto-detection, and holding editing capabilities.
   * Base currency is hardcoded to `USD` in `PortfolioSyncWorker.kt`, ignoring local user currency preferences (e.g., `TWD`, `EUR`).

2. **Navigation and Wear OS UX Breakdown**:
   * Launching the Wear OS app via a portfolio complication or tile routes users into the salary `OnboardingScreen` if no annual salary is configured, blocking access to portfolio data.
   * `PortfolioTileRenderer.kt` omits the `route=portfolio_detail` extra in its launch intent, navigating users to the salary ticker screen instead of holding details.
   * `PortfolioDetailScreen.kt` clusters seven period buttons into two rows of sub-24dp touch targets, violating the Wear OS 48dp minimum touch target guideline and lacking hardware rotary input support.
   * `TimeText` is absent on wear detail screens, violating Wear OS platform requirements.

3. **Financial Math & Computational Inaccuracies**:
   * `PortfolioMathEngine.kt` fails to calculate total unrealized return against purchase cost basis (`costBasis`), using cost basis only as an emergency fallback quote.
   * Multi-period return calculations rely on raw index offsets against trading day arrays (`sortedCloses[size - offset]`), resulting in calendar mismatches, fencepost errors on small sample sizes, and duplicate percentages for recently listed assets.
   * `MarketRemoteDataSource.kt` fetches 1 year of daily historical data on every 15-minute background refresh rather than caching historical series locally, creating unthrottled upstream query volume.

4. **Modern Platform Compliance Discrepancy**:
   * Mobile lacks edge-to-edge support (`enableEdgeToEdge()`), Material 3 dynamic color scheme integration, and a decoupled architecture (`ViewModel` with `StateFlow`).
   * Hardcoded color tokens (`0xFF4CAF50`, `0xFFF44336`) ignore regional market conventions (e.g., East Asian red-up/green-down vs. Western green-up/red-down) and system dark themes.
   * Inconsistent SDK alignment across modules (`:wear` configured with experimental API 37 while `:phone` targets API 34).

## Goals

* **Goal 1: Closed-Loop Mobile Portfolio Management**: Implement an edge-to-edge Material 3 mobile interface featuring a Portfolio Summary Hero Card (total net worth, period returns, last sync timestamp, watch connection badge), a `ModalBottomSheet` for adding and editing holdings with currency selectors and live ticker validation, and user-configurable base currency.
* **Goal 2: Rigorous Financial Math Engine**: Calculate total cost basis, absolute unrealized profit/loss, and total return percentage alongside market period returns (1D, 3D, 5D, 1M, 3M, 6M, 1Y, Total). Fix trading-day index offset math and add local caching for historical price series.
* **Goal 3: Seamless Wear OS Navigation & Touch Architecture**: Fix deep-link intent routing from complications and tiles directly to `portfolio_detail`. Redesign `PortfolioDetailScreen` with compliant touch targets (>=48dp), rotary scroll support for period selection, and persistent `TimeText`.
* **Goal 4: Modern Platform Adherence & Architecture**: Transition mobile UI to `ViewModel` + `StateFlow` with `collectAsStateWithLifecycle()`. Implement dynamic color palettes with configurable regional market color conventions (TW red-up vs. US green-up). Align SDK versions across modules.
* **Goal 5: Glance Widget & System Tile Modernization**: Modernize `PortfolioGlanceWidget` using `GlanceTheme.colors` with interactive refresh actions and deep-link routing.

## Non-Goals

* **Non-Goal 1: Direct Network Connectivity on Wear OS**: The watch module remains 100% offline-first. No HTTP requests, API keys, or socket connections will be initiated from `:wear`.
* **Non-Goal 2: Complex Charting on Smartwatch**: Intraday candlestick or high-density line charts will not be rendered on the watch face or in-app wear screen due to display and battery constraints.
* **Non-Goal 3: Multi-User Cloud Infrastructure**: No centralized backend servers, cloud database sync, or third-party authentication services will be introduced. Storage remains strictly local (Room on phone, DataStore on watch) with transport via Google Play Services Data Layer.
* **Non-Goal 4: Real-Time Sub-Second Market Streaming**: Market data updates remain periodic (WorkManager 15-minute polling or manual user trigger). Sub-second tick-level streaming is out of scope.

## Open Questions

* **Question 1 (Home Screen Architecture on Wear OS)**: How should the watch root interface balance Salary Ticker vs. Portfolio Tracking?
  * *Option A (Salary Priority with Deep Link Routing)*: Salary remains the primary launch screen; portfolio is accessed exclusively via its Watch Face Complication, Tile, or in-app drawer. Deep links directly bypass salary onboarding.
  * *Option B (Horizontal Pager Dual-Home)*: The root Wear OS screen becomes a 2-page `HorizontalPager` with Salary Ticker on page 0 and Portfolio Summary on page 1.
  * *Option C (Unified Financial Glance Home)*: A single scrollable vertical dashboard displaying today's accumulated salary at the top, followed by investment net worth and top movers below.

* **Question 2 (Regional Color Conventions & Total Return Emphasis)**:
  * Should the primary return metric default to Total Return (Cost Basis P&L) rather than 1-Day change?
  * Should market trend colors provide an explicit user setting for Regional Convention (Taiwan: Red Up / Green Down vs. International: Green Up / Red Down)?

* **Question 3 (SDK Version Alignment Boundary)**:
  * `:wear` currently declares `minSdk = 37`, which is synthetic and cannot deploy to real hardware. What target/minimum SDK baseline should unify `:phone` and `:wear` (e.g., `minSdk = 30` for Wear OS 3+ / Android 11, `compileSdk/targetSdk = 35` for Android 15)?

--------------------------------------------------------------------------------

## Technical Plan (Architecture)

### 1. High-Level Data Flow & Component Mapping

```mermaid
flowchart TD
    subgraph MobileApp [Phone Companion :phone]
        UI[PortfolioScreen M3 + ViewModel] -->|Add / Edit / Delete| Repo[PortfolioRepository]
        Repo -->|Persist Holdings| RoomDB[(Room DB: HoldingEntity & PriceCache)]
        Repo -->|Trigger Update| WM[WorkManager: PortfolioSyncWorker]
        WM -->|15m poll / Manual| MarketDS[MarketRemoteDataSource]
        MarketDS -->|Fetch Quotes & FX| YahooAPI[External Market API]
        MarketDS -->|Cache Closes| RoomDB
        WM -->|Compute Metrics| MathEngine[PortfolioMathEngine]
        MathEngine -->|Generate DTO| SyncWorker
        SyncWorker -->|Update Widget State| Glance[PortfolioGlanceWidget]
        SyncWorker -->|putDataItem /portfolio/snapshot| DataClient[Wearable DataClient]
    end

    subgraph WearableOS [Wear OS Smartwatch :wear]
        DataClient -->|Bluetooth / Cloud Sync| Listener[PortfolioDataLayerListenerService]
        Listener -->|Cache JSON DTO| DataStore[(DataStore Preferences)]
        DataStore -->|Reactive Flow| WearRepo[PortfolioRepository]
        WearRepo -->|ComplicationProvider| Complications[PortfolioComplicationService]
        WearRepo -->|ProtoLayout Builder| Tile[PortfolioTileRenderer]
        WearRepo -->|Wear M3 Compose| DetailUI[PortfolioDetailScreen]
        Tile -->|Deep Link extra route=portfolio_detail| MainActivity[MainActivity Router]
        Complications -->|Deep Link extra route=portfolio_detail| MainActivity
        MainActivity -->|Bypass Salary if routed| DetailUI
    end
```

---

### 2. Detailed Subsystem Specifications

#### A. Mobile Presentation & State (`:phone`)
1. **Edge-to-Edge & Dynamic Theming**:
   * In `phone/MainActivity.kt`, invoke `enableEdgeToEdge()` before `setContent`.
   * Bind `MaterialTheme` to `dynamicDarkColorScheme(context)` and `dynamicLightColorScheme(context)` with system dark theme awareness.
2. **ViewModel & State Architecture**:
   * Create `PortfolioViewModel` extending Android `ViewModel`.
   * Expose `uiState: StateFlow<PortfolioUiState>` containing:
     * `holdings: List<HoldingUiItem>` (with live quote, cost basis, unrealized gain, daily change %).
     * `summary: PortfolioSummaryUiModel` (total net worth, total unrealized gain, period return, last sync time, base currency).
     * `syncStatus: SyncStatus` (`Idle`, `Syncing`, `Success`, `Error(message)`).
     * `watchConnectionState: WatchConnectionState` (`Connected(nodeName)`, `Disconnected`, `Syncing`).
   * Observe via `collectAsStateWithLifecycle()` in `PortfolioScreen`.
3. **Hero Card & BottomSheet UI**:
   * **Portfolio Summary Hero Card**: Top-level pinned card showing total net worth formatted in user's base currency, togglable period pill (`1D`, `5D`, `1M`, `6M`, `1Y`, `Total`), relative change badge, and last sync timestamp.
   * **`AddEditHoldingBottomSheet`**: Replace `AddHoldingDialog` with `ModalBottomSheet`.
     * Pre-populates fields when editing an existing holding.
     * Auto-detects currency from ticker suffix (e.g., `.TW` defaults to `TWD`, `.T` to `JPY`, bare tickers to `USD`).
     * Debounced live quote check: queries remote datasource on ticker entry to confirm validity and display current price before saving.
   * **Settings Dialog**: Allows selecting user Base Currency (`TWD`, `USD`, `EUR`, `JPY`) and Color Convention (`TW` Red-Up / Green-Down vs. `US` Green-Up / Red-Down).

#### B. Market Remote DataSource & Historical Caching (`:phone`)
1. **Two-Tier Price Caching**:
   * Create Room entity `HistoricalCloseEntity(symbol: String, date: String, closePrice: Double, updatedAtEpoch: Long)`.
   * **Daily Closes (1Y)**: Fetched only once per 24 hours per symbol. If cached closes exist and are fresh (<24h), skip the 1y query.
   * **Intraday Quotes**: 15-minute background worker only fetches lightweight quote endpoints (`range=1d&interval=5m` or summary quotes), reducing payload size by >90% and eliminating rate-limiting risks.
2. **Proxy URL & Credentials**:
   * Eliminate `System.getenv()` and hardcoded API keys. Route requests through sanitized direct calls with fallback and proper user-agent headers.

#### C. Financial Math Engine (`:phone`)
1. **Unrealized Gain & Total Return**:
   * Calculate total investment cost: `totalCost = sum(holding.shares * holding.costBasis * fxRate)`.
   * Calculate current valuation: `totalValue = sum(holding.shares * currentPrice * fxRate)`.
   * Absolute unrealized gain: `totalReturnAmount = totalValue - totalCost`.
   * Unrealized return percentage: `totalReturnRate = if (totalCost > 0) (totalReturnAmount / totalCost) * 100.0 else 0.0`.
2. **Trading Day Historical Offsets**:
   * Replace naive array slicing `sortedCloses[size - offset]`.
   * Match calendar targets (1D = previous trading day, 5D = 5 trading days ago, 1M = 21 trading days ago, 6M = 126 trading days ago, 1Y = 252 trading days ago). If historical data is shorter than the horizon, mark the return as unavailable or calculate since inception with explicit flagging.

#### D. Data Contracts (`:core-model`)
Expand `PortfolioSnapshotDto` to support complete financial metrics:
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
    val colorConvention: String = "TW" // "TW" or "US"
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

#### E. Wear OS Interface & Navigation (`:wear`)
1. **Deep-Link Intent Router**:
   * In `wear/MainActivity.kt`, inspect `intent.getStringExtra("route")`.
   * If `route == "portfolio_detail"`, route directly to `PortfolioDetailScreen` regardless of whether `annualSalary > 0`.
   * Provide an in-app switch or page tab to access the salary ticker without blocking the user.
2. **Tile Click Action Fix**:
   * In `PortfolioTileRenderer.kt`, attach `.addKeyToExtraMapping("route", ActionBuilders.stringExtra("portfolio_detail"))` to `AndroidActivity.Builder`.
3. **Screen Redesign (`PortfolioDetailScreen.kt`)**:
   * Embed `TimeText` in the top scaffold slot.
   * Replace cramped 2-row buttons with an interactive Wear M3 Chip or Crown-scrollable horizon picker (`1D` ➔ `5D` ➔ `1M` ➔ `6M` ➔ `1Y` ➔ `Total`), complying with the 48dp touch target rule.
   * Display total value in base currency, absolute gain/loss, return rate with regional color tokens, and scrollable holding cards.
   * When data is missing, display an empty state card with an "Open on Phone" button via `RemoteActivityHelper`.

#### F. Glance AppWidget (`:phone`)
1. Migrate `PortfolioGlanceWidget` to `PreferencesGlanceStateDefinition` and `GlanceTheme.colors`.
2. Add a manual refresh icon triggering `ActionCallback` that schedules an immediate `OneTimeWorkRequest` for `PortfolioSyncWorker`.
3. Add deep link to open `phone/MainActivity` on widget body tap.

--------------------------------------------------------------------------------

## Alternatives Considered

### Alternative 1: Direct Standalone Network Fetching on Wear OS

* **Pros**: Eliminates dependency on the companion phone; the smartwatch can update portfolio metrics independently when connected to Wi-Fi or LTE without phone proximity.
* **Cons**: Smartwatch hardware has constrained battery capacities (typically 300–450mAh). TLS handshakes, HTTP connections, and parsing multi-year K-line JSON arrays on low-power wearable chipsets consume disproportionate CPU cycles and battery. Furthermore, Wear OS Bluetooth proxy networking is high-latency and prone to connection drops.
* **Reason for Rejection**: Violates the battery and processing constraints of Wear OS. The asymmetric architecture—delegating all network requests, currency conversions, and mathematical computations to the companion mobile device—is vastly more power-efficient and reliable.

### Alternative 2: Full Portfolio Entry & Management on Smartwatch Touchscreen

* **Pros**: Self-contained user experience; users can add or modify stock positions directly from their wrist.
* **Cons**: Typing complex ticker symbols (e.g., `2330.TW`, `NVDA`), decimal share counts (e.g., `12.5`), and exact purchase prices on a 1.2" to 1.4" circular watch screen creates high input friction, high typo rates, and user frustration.
* **Reason for Rejection**: Violates Wear OS design principles prioritizing glanceable, low-interaction consumption. The phone provides a vastly superior text entry and holding management environment.

### Alternative 3: Ephemeral MessageClient / WebSocket Streaming

* **Pros**: Immediate push updates with minimal local storage overhead on either device.
* **Cons**: `MessageClient` is an RPC-style transient transport that silently drops packets when the watch is out of Bluetooth range or in low-power doze. WebSocket streaming requires persistent background processes that violate modern Android battery optimizations and background execution limits.
* **Reason for Rejection**: Fails store-and-forward reliability. `Wearable.DataClient` automatically queues, syncs, and delivers data items whenever devices reconnect, without requiring bespoke reconnect logic or background wake locks.

### Alternative 4: Centralized Cloud Backend (Firebase / Supabase / Custom API)

* **Pros**: Enables web-based portfolio management, multi-device sync across unrelated platforms, and offloads price polling to a shared server.
* **Cons**: Introduces recurring server infrastructure costs, requires user authentication and accounts, and creates substantial privacy and security liabilities by storing sensitive personal financial holdings on third-party servers.
* **Reason for Rejection**: Violates WatchMyMoney's core privacy-first, 100% offline-first local storage architecture. Single-user local sync via Google Play Services Data Layer requires zero external infrastructure and keeps all financial data strictly on the user's personal devices.

### Alternative 5: Separate Independent Wear OS Application

* **Pros**: Clean codebase isolation; zero risk of portfolio changes destabilizing the 60fps salary ticker loop.
* **Cons**: Fragmented user experience, two separate Play Store listings to maintain, two complication provider namespaces, and prevents a unified personal wealth monitoring dashboard.
* **Reason for Rejection**: Combining labor earnings (salary) and capital earnings (investments) into a unified financial suite under `com.watchmymoney` fulfills the core product vision while sharing build infrastructure and packaging.

--------------------------------------------------------------------------------

## Detailed Implementation Plan

### Target Files to Create / Modify

#### 1. `core-model/src/main/java/com/watchmymoney/model/PortfolioSnapshotDto.kt` (Modify)
* **Scope**: Shared Kotlin Serialization Data Contract.
* **Proposed Changes**: Add `totalCostBasis: Double`, `totalReturnAmount: Double`, `totalReturnRate: Double`, `periodReturns: Map<String, Double>`, and `colorConvention: String` to `PortfolioSnapshotDto`. Expand `HoldingSnapshotDto` with `costBasis: Double`, `unrealizedPnl: Double`, and `returnRate: Double`.

#### 2. `core-model/src/test/java/com/watchmymoney/model/PortfolioSnapshotDtoTest.kt` (Modify)
* **Scope**: Unit Tests.
* **Proposed Changes**: Verify JSON serialization and round-trip deserialization with the new cost basis, multi-period return map, and color convention fields.

#### 3. `phone/build.gradle.kts` (Modify)
* **Scope**: Build Configuration.
* **Proposed Changes**: Upgrade `compileSdk` to 35, `targetSdk` to 35, and ensure Material 3, DataStore Preferences, and Glance dependencies are up to date.

#### 4. `phone/src/main/AndroidManifest.xml` (Modify)
* **Scope**: Manifest Configuration.
* **Proposed Changes**: Update application theme reference to an edge-to-edge Material 3 theme (`android:theme="@style/Theme.WatchMyMoneyPhone"`).

#### 5. `phone/src/main/res/values/themes.xml` (Create)
* **Scope**: Android XML Styles.
* **Proposed Changes**: Define `Theme.WatchMyMoneyPhone` inheriting from `Theme.Material3.DayNight.NoActionBar` with transparent system bars.

#### 6. `phone/src/main/res/values/strings.xml` (Modify)
* **Scope**: Localization Strings.
* **Proposed Changes**: Add UI labels for Hero Card (Total Net Worth, Unrealized Gain/Loss, Syncing, Synced, Disconnected), BottomSheet (Add Holding, Edit Holding, Symbol, Shares, Cost Basis, Currency), and Settings (Base Currency, Color Convention).

#### 7. `phone/src/main/res/values-zh-rTW/strings.xml` (Create)
* **Scope**: Localization Strings (Traditional Chinese).
* **Proposed Changes**: Provide complete Traditional Chinese translations for all phone UI components.

#### 8. `phone/src/main/java/com/watchmymoney/phone/data/local/HistoricalPriceEntity.kt` (Create)
* **Scope**: Room Persistence Entity.
* **Proposed Changes**: Table storing daily close prices: `symbol: String`, `date: String`, `closePrice: Double`, `updatedAtEpoch: Long`, indexed by `symbol` and `date`.

#### 9. `phone/src/main/java/com/watchmymoney/phone/data/local/HistoricalPriceDao.kt` (Create)
* **Scope**: Room DAO.
* **Proposed Changes**: Provide methods `getClosesForSymbol(symbol: String): List<HistoricalPriceEntity>`, `insertAll(prices: List<HistoricalPriceEntity>)`, and `deleteOlderThan(cutoffEpoch: Long)`.

#### 10. `phone/src/main/java/com/watchmymoney/phone/data/local/AppDatabase.kt` (Modify)
* **Scope**: Room Database.
* **Proposed Changes**: Register `HistoricalPriceEntity`, expose `historicalPriceDao()`, and bump database version to 2 with fallback or migration strategy.

#### 11. `phone/src/main/java/com/watchmymoney/phone/data/remote/MarketRemoteDataSource.kt` (Modify)
* **Scope**: Network DataSource.
* **Proposed Changes**: Implement two-tier query strategy: check `HistoricalPriceDao` cache (<24h) before calling 1y chart; fetch lightweight intraday quote for 15-minute syncs. Remove hardcoded proxy secrets and `System.getenv()`.

#### 12. `phone/src/main/java/com/watchmymoney/phone/logic/PortfolioMathEngine.kt` (Modify)
* **Scope**: Domain Math Engine.
* **Proposed Changes**: Implement `calculateTotalReturn(currentPrice, costBasis, shares)` and aggregate portfolio cost basis. Standardize multi-period trading day counts (1D=1, 5D=5, 1M=21, 6M=126, 1Y=252) with array size bounds checks.

#### 13. `phone/src/main/java/com/watchmymoney/phone/sync/PortfolioSyncWorker.kt` (Modify)
* **Scope**: WorkManager Background Worker.
* **Proposed Changes**: Read base currency and regional color convention from DataStore preferences instead of hardcoded `USD`. Transmit populated `PortfolioSnapshotDto` to Wear OS and update Glance widget.

#### 14. `phone/src/main/java/com/watchmymoney/phone/data/repository/PhonePortfolioRepository.kt` (Create)
* **Scope**: Repository Layer.
* **Proposed Changes**: Centralize data access for holdings, historical prices, user preferences (base currency, color scheme), manual sync dispatching, and watch node discovery via `Wearable.getNodeClient()`.

#### 15. `phone/src/main/java/com/watchmymoney/phone/ui/PortfolioViewModel.kt` (Create)
* **Scope**: UI ViewModel.
* **Proposed Changes**: Expose `uiState: StateFlow<PortfolioUiState>` decoupling UI from direct Room DB and WorkManager calls.

#### 16. `phone/src/main/java/com/watchmymoney/phone/MainActivity.kt` (Modify)
* **Scope**: Activity Entry Point.
* **Proposed Changes**: Invoke `enableEdgeToEdge()` and apply dynamic Material 3 color theme.

#### 17. `phone/src/main/java/com/watchmymoney/phone/ui/PortfolioScreen.kt` (Modify)
* **Scope**: Jetpack Compose Screen.
* **Proposed Changes**: Replace simple list with edge-to-edge layout, Hero Card, holding items displaying quotes and unrealized P&L, swipe/tap actions, and ModalBottomSheet integration.

#### 18. `phone/src/main/java/com/watchmymoney/phone/ui/components/PortfolioHeroCard.kt` (Create)
* **Scope**: Jetpack Compose Component.
* **Proposed Changes**: Render total net worth, selectable horizon chip, absolute and relative gain badge, last sync time, and watch connection status.

#### 19. `phone/src/main/java/com/watchmymoney/phone/ui/components/AddEditHoldingBottomSheet.kt` (Create)
* **Scope**: Jetpack Compose Component.
* **Proposed Changes**: Material 3 `ModalBottomSheet` for adding and editing positions with auto-currency detection and live ticker check.

#### 20. `phone/src/main/java/com/watchmymoney/phone/widget/PortfolioGlanceWidget.kt` (Modify)
* **Scope**: Glance AppWidget.
* **Proposed Changes**: Migrate to `GlanceTheme.colors`, add manual refresh action callback, and support tap-to-open `MainActivity`.

#### 21. `wear/build.gradle.kts` (Modify)
* **Scope**: Wear Build Configuration.
* **Proposed Changes**: Unify SDK targets (`compileSdk = 35`, `targetSdk = 35`, `minSdk = 30` or `34`), eliminating synthetic manifest regex replacements.

#### 22. `wear/src/main/java/com/watchmymoney/MainActivity.kt` (Modify)
* **Scope**: Wear Activity Entry Point.
* **Proposed Changes**: Extract `route` extra from launch intent and forward it to `MainScreen`.

#### 23. `wear/src/main/java/com/watchmymoney/ui/MainScreen.kt` (Modify)
* **Scope**: Wear Navigation Host.
* **Proposed Changes**: Route directly to `portfolio_detail` when specified in intent, bypassing the salary onboarding check.

#### 24. `wear/src/main/java/com/watchmymoney/portfolio/ui/PortfolioDetailScreen.kt` (Modify)
* **Scope**: Wear Jetpack Compose Screen.
* **Proposed Changes**: Embed `TimeText`, implement single 48dp rotary-scrollable horizon picker, display cost basis and unrealized gain/loss with regional color tokens, and add "Open on Phone" empty state.

#### 25. `wear/src/main/java/com/watchmymoney/portfolio/tile/PortfolioTileRenderer.kt` (Modify)
* **Scope**: Wear Tile Renderer.
* **Proposed Changes**: Attach `.addKeyToExtraMapping("route", ActionBuilders.stringExtra("portfolio_detail"))` to `AndroidActivity.Builder`.

#### 26. `wear/src/main/java/com/watchmymoney/portfolio/complication/PortfolioComplicationService.kt` (Modify)
* **Scope**: Wear Complication Provider.
* **Proposed Changes**: Support rendering base currency, total valuation, and total return / daily return with regional color tokens.

#### 27. `wear/src/main/res/values-zh-rTW/strings.xml` (Modify)
* **Scope**: Wear Localization Strings.
* **Proposed Changes**: Provide Traditional Chinese translations for all portfolio text, empty states, and tile labels.

#### 28. `phone/src/test/java/com/watchmymoney/phone/PortfolioMathEngineTest.kt` (Modify)
* **Scope**: Unit Tests.
* **Proposed Changes**: Test cases covering total cost basis, unrealized gain calculations, trading day bounds, and foreign currency conversion.

#### 29. `wear/src/test/java/com/watchmymoney/portfolio/ui/PortfolioDetailScreenTest.kt` (Create)
* **Scope**: Wear Robolectric / Compose Test.
* **Proposed Changes**: Verify rotary scroll behavior, touch target sizing, and TimeText placement.

---

### Verification Plan

* **Unit & Robolectric Tests**:
  * Execute `./gradlew test` across all modules (`:core-model`, `:phone`, `:wear`).
  * Verify `PortfolioMathEngineTest` covers positive, negative, and zero gain scenarios, as well as short-history assets.
* **Static Analysis & Lint**:
  * Execute `./gradlew lintDebug` to verify edge-to-edge compliance, resource references, and Wear OS touch target sizing.
* **Build Verification**:
  * Execute `./gradlew assembleDebug` to verify end-to-end multi-module compilation and packaging.

--------------------------------------------------------------------------------
