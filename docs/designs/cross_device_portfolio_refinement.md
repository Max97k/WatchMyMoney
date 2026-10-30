# Cross-Device Portfolio Tracking Refinement & Production Hardening

* **Author:** Max97k
* **Status:** Approved (Architecture Decisions Aligned)
* **Date:** 2026-10-31

--------------------------------------------------------------------------------

## Overview

WatchMyMoney is transitioning from a standalone Wear OS salary ticker into a dual-purpose financial monitoring suite spanning a companion Android mobile application (`:phone`) and a Wear OS smartwatch application (`:wear`), unified via shared data contracts in `:core-model`. 

The project strictly targets **Wear OS 7.0 (built on Android 17, API 37)** and contemporary Android 17 flagship standards. While the baseline synchronization pipeline (Room database, WorkManager background polling, Play Services Wearable Data Layer, and Wear OS DataStore caching) functions as an initial proof of concept, the current system exhibits severe usability disconnects, financial calculation inaccuracies, and non-compliance with contemporary Android and Wear OS design standards. This project hardens the pipeline into a production-grade personal wealth tracking experience with deterministic financial metrics, bidirectional user feedback, and native system integration.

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
   * Module SDK target discrepancy (`:wear` targeting API 37 while `:phone` was left at API 34).

## Goals

* **Goal 1: Closed-Loop Mobile Portfolio Management**: Implement an edge-to-edge Material 3 mobile interface featuring a Portfolio Summary Hero Card (total net worth, period returns, last sync timestamp, watch connection badge), a `ModalBottomSheet` for adding and editing holdings with currency selectors and live ticker validation, and user-configurable base currency (`TWD` / `USD` / `EUR` / `JPY`).
* **Goal 2: Rigorous Financial Math Engine**: Calculate total cost basis, absolute unrealized profit/loss, and total return percentage alongside market period returns (1D, 3D, 5D, 1M, 3M, 6M, 1Y, Total). Fix trading-day index offset math and add local caching for historical price series (24h cache invalidation).
* **Goal 3: Unified Financial Glance Home on Wear OS (Option C)**: Implement a single vertical scrollable dashboard (`ScalingLazyColumn`) integrating the real-time salary ticker (top) with investment portfolio valuation (middle) and holdings breakdown (bottom). Smooth-scroll to the portfolio section on deep links without blocking users lacking an annual salary configuration. Suspend the 60fps loop whenever the salary card is scrolled off-screen or during ambient mode to maximize battery life.
* **Goal 4: Modern Android 17 / Wear OS 7 Standards & Settings**: Transition mobile UI to `ViewModel` + `StateFlow` with `collectAsStateWithLifecycle()`. Provide comprehensive App Settings for regional color conventions (TW Red-Up / Green-Down vs. US Green-Up / Red-Down), default return metric (Total Return vs. 1D), and base currency. Align both `:wear` and `:phone` to API 37 (Android 17 / Wear OS 7.0).
* **Goal 5: Glance Widget & System Tile Modernization**: Modernize `PortfolioGlanceWidget` using `GlanceTheme.colors` with interactive refresh actions and deep-link routing.

## Non-Goals

* **Non-Goal 1: Direct Network Connectivity on Wear OS**: The watch module remains 100% offline-first. No HTTP requests, API keys, or socket connections will be initiated from `:wear`.
* **Non-Goal 2: Complex Charting on Smartwatch**: Intraday candlestick or high-density line charts will not be rendered on the watch face or in-app wear screen due to display and battery constraints.
* **Non-Goal 3: Multi-User Cloud Infrastructure**: No centralized backend servers, cloud database sync, or third-party authentication services will be introduced. Storage remains strictly local (Room on phone, DataStore on watch) with transport via Google Play Services Data Layer.
* **Non-Goal 4: Real-Time Sub-Second Market Streaming**: Market data updates remain periodic (WorkManager 15-minute polling or manual user trigger). Sub-second tick-level streaming is out of scope.

## Resolved Architecture Decisions

* **Decision 1 (Wear OS Home Screen: Option C Unified Vertical Dashboard)**:
  * The watch root screen (`MainScreen.kt`) adopts a single `ScalingLazyColumn`:
    1. **Top Section**: Live salary ticker card (60fps rolling digits, pause/resume, salary settings trigger; if annual salary is unconfigured, displays setup banner without blocking lower sections).
    2. **Middle Section**: Portfolio summary hero card (net worth in base currency, preferred metric badge, last updated badge).
    3. **Bottom Section**: Holdings breakdown list with rotary-scrollable 48dp horizon chip (`1D`, `3D`, `5D`, `1M`, `3M`, `6M`, `1Y`, `Total`).
  * **Battery Optimization**: When the user scrolls the salary card out of view, or when the watch enters ambient mode, the 60fps Choreographer ticker loop immediately halts.
  * **Deep Link Auto-Scroll**: Deep links carrying `route=portfolio_detail` trigger an animated smooth-scroll directly to the portfolio summary card.

* **Decision 2 (App Settings for Regional Colors & Preferred Metric)**:
  * Mobile companion exposes settings stored in DataStore and synchronized to Wear OS:
    1. **Color Convention**: Taiwan / East Asia (Red Up / Green Down) vs. International / US (Green Up / Red Down).
    2. **Preferred Metric**: Unrealized Total Return (Cost Basis) vs. 1-Day Change (1D).
    3. **Base Currency**: `TWD`, `USD`, `EUR`, `JPY`.

* **Decision 3 (Platform Baseline: Wear OS 7.0 / Android 17 / API 37)**:
  * Targets the June 16, 2026 Wear OS 7 release built on Android 17.
  * `:wear`: `compileSdk = 37`, `targetSdk = 37`, `minSdk = 37`.
  * `:phone`: Aligned to `compileSdk = 37`, `targetSdk = 37`, with Android 17 predictive back and edge-to-edge system insets.

--------------------------------------------------------------------------------

## Technical Plan (Architecture)

### 1. High-Level Data Flow & Component Mapping

```mermaid
flowchart TD
    subgraph MobileApp [Phone Companion :phone (Android 17 / API 37)]
        UI[PortfolioScreen M3 + ViewModel] -->|Add / Edit / Delete| Repo[PortfolioRepository]
        Settings[App Settings: Currency / Colors / Metric] -->|Persist| DataStorePref[(DataStore Preferences)]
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

    subgraph WearableOS [Wear OS Smartwatch :wear (Wear OS 7.0 / API 37)]
        DataClient -->|Bluetooth / Cloud Sync| Listener[PortfolioDataLayerListenerService]
        Listener -->|Cache JSON DTO & Settings| DataStore[(DataStore Preferences)]
        DataStore -->|Reactive Flow| WearRepo[PortfolioRepository]
        WearRepo -->|ComplicationProvider| Complications[PortfolioComplicationService]
        WearRepo -->|ProtoLayout Builder| Tile[PortfolioTileRenderer]
        WearRepo -->|Wear M3 Compose| MainScreen[MainScreen: Unified Dashboard Option C]
        MainScreen -->|Top Item| SalaryCard[Salary Ticker: Off-Screen 60fps Pause]
        MainScreen -->|Middle Item| PortfolioHero[Portfolio Hero Card]
        MainScreen -->|Bottom Item| HoldingList[Holdings & Rotary Period Selector]
        Tile -->|Intent route=portfolio_detail| MainActivity[MainActivity]
        Complications -->|Intent route=portfolio_detail| MainActivity
        MainActivity -->|Auto Scroll to Portfolio| MainScreen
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
     * `settings: PortfolioSettings` (color convention, preferred metric, base currency).
     * `syncStatus: SyncStatus` (`Idle`, `Syncing`, `Success`, `Error(message)`).
     * `watchConnectionState: WatchConnectionState` (`Connected(nodeName)`, `Disconnected`, `Syncing`).
   * Observe via `collectAsStateWithLifecycle()` in `PortfolioScreen`.
3. **Hero Card, BottomSheet & Settings UI**:
   * **Portfolio Summary Hero Card**: Top-level pinned card showing total net worth formatted in user's base currency, togglable period pill (`1D`, `3D`, `5D`, `1M`, `3M`, `6M`, `1Y`, `Total`), relative change badge, and last sync timestamp.
   * **`AddEditHoldingBottomSheet`**: Replace `AddHoldingDialog` with `ModalBottomSheet`.
     * Pre-populates fields when editing an existing holding.
     * Auto-detects currency from ticker suffix (e.g., `.TW` defaults to `TWD`, `.T` to `JPY`, bare tickers to `USD`).
     * Debounced live quote check: queries remote datasource on ticker entry to confirm validity and display current price before saving.
   * **Settings Dialog**: Allows selecting user Base Currency (`TWD`, `USD`, `EUR`, `JPY`), Color Convention (`TW` Red-Up / Green-Down vs. `US` Green-Up / Red-Down), and Preferred Metric (`Total Return` vs. `1D`).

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
   * Match calendar targets (1D = previous trading day, 3D = 3 trading days, 5D = 5 trading days, 1M = 21 trading days, 3M = 63 trading days, 6M = 126 trading days, 1Y = 252 trading days). If historical data is shorter than the horizon, mark the return as unavailable or calculate since inception with explicit flagging.

#### D. Data Contracts (`:core-model`)
Expand `PortfolioSnapshotDto` to support complete financial metrics and settings:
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
    val colorConvention: String = "TW", // "TW" or "US"
    val preferredMetric: String = "TOTAL" // "TOTAL" or "1D"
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

#### E. Wear OS Unified Dashboard (`:wear`)
1. **Unified Vertical Dashboard (`MainScreen.kt` - Option C)**:
   * Built via `ScalingLazyColumn`:
     - **Top**: Live salary ticker card with rolling digits and pause toggle.
     - **Middle**: Investment portfolio summary card with total valuation in base currency and preferred metric badge.
     - **Bottom**: Holdings list with single 48dp rotary-scrollable horizon chip (`1D`, `3D`, `5D`, `1M`, `3M`, `6M`, `1Y`, `Total`).
   * **60fps Battery Protection**: Observe `listState.layoutInfo.visibleItemsInfo`. When the salary item index is not visible, or when in ambient mode, pause the Choreographer 60fps ticker loop.
2. **Deep-Link Auto-Scroll**:
   * When `intent.getStringExtra("route") == "portfolio_detail"`, trigger `listState.animateScrollToItem(portfolioIndex)`.
3. **Tile Click Action Fix**:
   * Attach `.addKeyToExtraMapping("route", ActionBuilders.stringExtra("portfolio_detail"))` to `AndroidActivity.Builder`.
4. **TimeText & Screen Scaffold**:
   * Top-level `TimeText` with Wear OS 7 responsive content padding and curved scroll indicators.

#### F. Glance AppWidget (`:phone`)
1. Migrate `PortfolioGlanceWidget` to `PreferencesGlanceStateDefinition` and `GlanceTheme.colors`.
2. Add a manual refresh icon triggering `ActionCallback` that schedules an immediate `OneTimeWorkRequest` for `PortfolioSyncWorker`.
3. Add deep link to open `phone/MainActivity` on widget body tap.

--------------------------------------------------------------------------------

## Detailed Implementation Plan

### Target Files to Create / Modify

1. **`core-model/src/main/java/com/watchmymoney/model/PortfolioSnapshotDto.kt`** (Modify): Expand DTO with cost basis, total return, period returns, color convention, and preferred metric.
2. **`core-model/src/test/java/com/watchmymoney/model/PortfolioSnapshotDtoTest.kt`** (Modify): Unit tests for serialization/deserialization.
3. **`phone/build.gradle.kts`** (Modify): Upgrade `compileSdk` and `targetSdk` to 37 (Android 17).
4. **`wear/build.gradle.kts`** (Modify): Confirm `compileSdk = 37`, `targetSdk = 37`, `minSdk = 37` (Wear OS 7.0).
5. **`phone/src/main/AndroidManifest.xml`** (Modify): Update theme to Material 3 Edge-to-Edge.
6. **`phone/src/main/res/values/themes.xml`** (Create): Define `Theme.WatchMyMoneyPhone`.
7. **`phone/src/main/res/values/strings.xml`** (Modify): UI labels for hero card, settings dialog, and bottom sheet.
8. **`phone/src/main/res/values-zh-rTW/strings.xml`** (Create): Full Traditional Chinese localization for phone.
9. **`phone/src/main/java/com/watchmymoney/phone/data/local/HistoricalPriceEntity.kt`** (Create): Room entity for daily closing price caching.
10. **`phone/src/main/java/com/watchmymoney/phone/data/local/HistoricalPriceDao.kt`** (Create): Room DAO for historical price operations.
11. **`phone/src/main/java/com/watchmymoney/phone/data/local/AppDatabase.kt`** (Modify): Register entity and DAO, increment schema version.
12. **`phone/src/main/java/com/watchmymoney/phone/data/remote/MarketRemoteDataSource.kt`** (Modify): Two-tier price fetching with 24h caching; remove hardcoded secrets.
13. **`phone/src/main/java/com/watchmymoney/phone/logic/PortfolioMathEngine.kt`** (Modify): Implement total cost basis, unrealized gain, and trading-day period returns.
14. **`phone/src/main/java/com/watchmymoney/phone/sync/PortfolioSyncWorker.kt`** (Modify): Read base currency, color convention, and preferred metric from preferences.
15. **`phone/src/main/java/com/watchmymoney/phone/data/repository/PhonePortfolioRepository.kt`** (Create): Repository layer encapsulating Room, DataStore preferences, and Wearable NodeClient.
16. **`phone/src/main/java/com/watchmymoney/phone/ui/PortfolioViewModel.kt`** (Create): ViewModel managing `StateFlow<PortfolioUiState>`.
17. **`phone/src/main/java/com/watchmymoney/phone/MainActivity.kt`** (Modify): `enableEdgeToEdge()` and Android 17 dynamic colors.
18. **`phone/src/main/java/com/watchmymoney/phone/ui/PortfolioScreen.kt`** (Modify): Edge-to-edge UI with Hero Card, holding cards, swipe actions, and bottom sheet.
19. **`phone/src/main/java/com/watchmymoney/phone/ui/components/PortfolioHeroCard.kt`** (Create): Summary Hero Card.
20. **`phone/src/main/java/com/watchmymoney/phone/ui/components/AddEditHoldingBottomSheet.kt`** (Create): Material 3 modal bottom sheet.
21. **`phone/src/main/java/com/watchmymoney/phone/ui/components/PortfolioSettingsDialog.kt`** (Create): Settings dialog for currency, colors, and preferred metric.
22. **`phone/src/main/java/com/watchmymoney/phone/widget/PortfolioGlanceWidget.kt`** (Modify): Modernize with GlanceTheme.colors and manual refresh action.
23. **`wear/src/main/java/com/watchmymoney/MainActivity.kt`** (Modify): Receive `route` extra and delegate to `MainScreen`.
24. **`wear/src/main/java/com/watchmymoney/ui/MainScreen.kt`** (Modify): Implement Option C vertical dashboard with 60fps off-screen pause and auto-scroll deep link.
25. **`wear/src/main/java/com/watchmymoney/portfolio/tile/PortfolioTileRenderer.kt`** (Modify): Add `route=portfolio_detail` to click intent.
26. **`wear/src/main/java/com/watchmymoney/portfolio/complication/PortfolioComplicationService.kt`** (Modify): Support preferred metric, base currency, and color convention.
27. **`wear/src/main/res/values-zh-rTW/strings.xml`** (Modify): Traditional Chinese strings for Wear OS portfolio UI.
28. **`phone/src/test/java/com/watchmymoney/phone/PortfolioMathEngineTest.kt`** (Modify): Unit tests for financial math calculations.
29. **`wear/src/test/java/com/watchmymoney/ui/MainScreenUnifiedDashboardTest.kt`** (Create): Robolectric test for vertical dashboard scrolling, deep link, and TimeText.

---

### Verification Plan

* **Unit & Robolectric Tests**: `./gradlew test` across all modules (`:core-model`, `:phone`, `:wear`).
* **Lint Checks**: `./gradlew lintDebug`.
* **Build Verification**: `./gradlew assembleDebug`.

--------------------------------------------------------------------------------

*Drafted with EGM*
