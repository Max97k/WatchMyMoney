# Cross-Device Investment Portfolio Tracking & Wearable Complications

* **Author:** Max97k
* **Status:** Approved (Resolved with Goldfish Swarm Feedback)
* **Date:** 2026-10-30

--------------------------------------------------------------------------------

## Overview

This project extends `WatchMyMoney` from a standalone Wear OS workday salary ticker into a unified personal finance suite with companion investment portfolio tracking.

The architecture decouples responsibilities between mobile and wearable tiers:
* A refactored companion Android mobile app (`:phone`) serves as the administrative and computational engine. It manages local stock holdings and average cost basis via Room DB, runs periodic market quotes and foreign exchange (FX) rates via WorkManager, computes multi-period cumulative returns against historical trading sessions, and surfaces metrics on the phone home screen via Glance AppWidget.
* The Wear OS smartwatch app (`:wear`) remains an ultra-lightweight, 100% offline-first display consumer. It receives pre-computed snapshot DTOs via the Google Play Services Wearable Data Layer (`Wearable.DataClient`), caches them locally in DataStore Preferences, and renders metrics across Watch Face Complications, Wear OS ProtoLayout Tiles, and an in-app holdings breakdown screen with relative time-skew markers (`🕒 X min ago`).

## The Problem

Users tracking personal investments on smartwatches face a fundamental platform dilemma:
1. **Wear OS Input & Network Friction**: Entering alphanumeric stock tickers (e.g. `2330.TW`, `NVDA`), decimal quantities, and cost-basis prices on small circular smartwatch touchscreens is error-prone and tedious. Furthermore, smartwatches experience intermittent Wi-Fi/LTE connectivity, and direct high-frequency network polling or multi-year candlestick (K-line) JSON parsing causes severe battery drain and UI frame drops.
2. **Current Watch Isolation**: The existing `WatchMyMoney` application operates strictly offline as a single-purpose salary ticker. Users lack a seamless, battery-friendly way to glance at total portfolio valuation, daily profit and loss (P&L), and multi-horizon returns (1D, 3D, 5D, 1M, 3M, 6M, 1Y) on watch faces and tiles without sacrificing watch battery life.

The solution is an asymmetrical companion architecture: the user configures assets on their smartphone, while the smartwatch receives automated, pre-calculated snapshot feeds over the local Wearable Data Layer.

## Goals

* **Goal 1**: Establish a unified multi-module Gradle project structure (`:phone`, `:wear`, `:core-model`) with decoupled AGP namespaces (`com.watchmymoney.phone` and `com.watchmymoney.wear`) sharing the unified Play Store `applicationId = "com.watchmymoney"` and signing configuration.
* **Goal 2**: Provide full portfolio management (tickers, shares, average cost basis) on the mobile phone app using Jetpack Compose and Room DB.
* **Goal 3**: Support background market price and exchange rate updates via WorkManager on the phone, pre-calculating today's P&L and 7 distinct historical return horizons (1D, 3D, 5D, 1M, 3M, 6M, 1Y) anchored to official trading-day closing sessions.
* **Goal 4**: Render an Android Home Screen Glance AppWidget on the mobile device displaying total portfolio value and daily change.
* **Goal 5**: Transmit compact serialized snapshot DTOs (`/portfolio/snapshot`, <50KB) to the smartwatch using `Wearable.DataClient` with `.setUrgent()`.
* **Goal 6**: Implement a Wear OS Watch Face Complication provider (Short Text and Ranged Value) and a Wear OS ProtoLayout Tile displaying total net worth and daily performance.
* **Goal 7**: Implement an in-app Wear OS Jetpack Compose details screen displaying holding breakdowns and a compact safe-zone toggle across the 7 time horizons.
* **Goal 8**: Ensure 100% offline resilience on Wear OS by persisting the latest snapshot in DataStore Preferences and clearly displaying relative data staleness badges (`🕒 X min ago`).

## Non-Goals

* **Non-Goal 1**: Direct HTTP networking, REST client implementations, or API secret storage on the Wear OS smartwatch.
* **Non-Goal 2**: Interactive portfolio data entry, stock ticker searching, or transaction editing directly on the Wear OS watch screen.
* **Non-Goal 3**: Full intraday candlestick or OHLC (Open, High, Low, Close) technical chart rendering on the smartwatch.
* **Non-Goal 4**: Remote multi-user cloud servers, user accounts, or proprietary sync backends outside of local Google Play Services Wearable Data Layer channels.
* **Non-Goal 5**: Modification of existing workday salary ticker algorithms or deprecation of the 60fps salary complication.

## Critical User Journeys (CUJs)

### CUJ 1: First-Time Portfolio Setup on Phone & Instant Watch Sync
* **Given**: The user has installed both the phone and watch apps. The watch has the portfolio complication and tile added to the active watch face carousel.
* **When**: The user opens the phone app, adds holdings (e.g. 10 shares of `NVDA` at $120.00 and 1000 shares of `2330.TW` at 950 TWD with base currency USD), and saves.
* **Then**: The phone fetches current quotes, calculates total asset value in the user's base currency, and automatically pushes an urgent `PortfolioSnapshotDto` to the watch via `Wearable.DataClient`. The watch Complication and Tile immediately update to reflect the newly computed total value and daily return without opening the watch app.

### CUJ 2: Glancing at Daily P&L and Deep Diving into Multi-Horizon Details on Watch
* **Given**: The watch possesses a cached portfolio snapshot from the morning sync.
* **When**: The user raises their wrist, views the watch face Complication showing today's change (`+2.4%`), swipes to the Tile, and taps "View Holdings".
* **Then**: The watch launches the in-app portfolio screen via `MainScreen.kt`. The user scrolls through their holdings and toggles horizon pills ("1D", "5D", "1M", "1Y") to view specific percentage returns and absolute gains per asset.

### CUJ 3: Offline Disconnected Usage on Smartwatch
* **Given**: The smartwatch is disconnected from the phone (e.g. phone left at home or Bluetooth disabled).
* **When**: The user views the portfolio complication, tile, or in-app detail screen.
* **Then**: The watch displays the cached portfolio figures from DataStore Preferences without displaying blocking error dialogs, accompanied by an explicit freshness indicator (e.g., `🕒 3h ago`).

--------------------------------------------------------------------------------

## Technical Plan (Architecture)

### 1. Multi-Module System Topology

The project transitions from a single-module Wear OS codebase into a 3-module Gradle project sharing the common Play Store identity `com.watchmymoney`:

```mermaid
flowchart TD
    subgraph CoreModel[":core-model (Shared Contract)"]
        DTO["PortfolioSnapshotDto\nHoldingItemSnapshotDto\nHorizonStatsDto"]
        Constants["Sync Constants\n(PATH = '/portfolio/snapshot')"]
    end

    subgraph PhoneModule[":phone (Android Companion)"]
        PhoneUI["Jetpack Compose UI\n(Holdings CRUD, Settings)"]
        RoomDB[("Room Database\n(HoldingEntity)")]
        MarketEngine["MarketEngine\n(Retrofit / OkHttp / Finnhub / Yahoo)"]
        WorkMgr["WorkManager Task\n(Adaptive Market Poller)"]
        GlanceWidget["Glance AppWidget\n(Home Screen P&L)"]
        PhoneDataSender["Wearable.DataClient Sender\n(setUrgent)"]

        PhoneUI --> RoomDB
        WorkMgr --> RoomDB
        WorkMgr --> MarketEngine
        WorkMgr --> PhoneDataSender
        WorkMgr --> GlanceWidget
    end

    subgraph WearModule[":wear (Wear OS Application)"]
        WearReceiver["WearableListenerService\n(OnDataChanged)"]
        WatchDataStore[("DataStore Preferences\n(Cached Snapshot)")]
        PortfolioRepo["PortfolioRepository\n(StateFlow<PortfolioSnapshot>)"]
        ComplicationSvc["PortfolioComplicationService\n(ShortText / RangedValue)"]
        TileSvc["PortfolioTileService\n(ProtoLayout Tile)"]
        WearCompose["PortfolioDetailScreen\n(Safe-zone Grid / Rotary Toggle)"]

        WearReceiver --> WatchDataStore
        WatchDataStore --> PortfolioRepo
        PortfolioRepo --> ComplicationSvc
        PortfolioRepo --> TileSvc
        PortfolioRepo --> WearCompose
    end

    PhoneDataSender -. "Google Play Services\nWearable Data Layer" .-> WearReceiver
    CoreModel -. "Dependency" .-> PhoneModule
    CoreModel -. "Dependency" .-> WearModule
```

### 2. Shared Data Contract (`:core-model`)

The communication payload between Phone and Watch is an immutable, pre-computed Kotlin `@Serializable` contract. Multi-currency conversions are pre-calculated on the phone so the watch never needs exchange rates:

```kotlin
package com.watchmymoney.model

import kotlinx.serialization.Serializable

@Serializable
data class PortfolioSnapshotDto(
    val timestampMillis: Long,
    val baseCurrency: String,
    val totalValue: Double,
    val todayPnLAmount: Double,
    val todayPnLPercent: Double,
    val portfolioHorizons: Map<String, HorizonStatsDto>, // Portfolio-wide 1D, 3D, 5D, 1M, 3M, 6M, 1Y
    val items: List<HoldingItemSnapshotDto>
)

@Serializable
data class HoldingItemSnapshotDto(
    val symbol: String,
    val name: String,
    val shares: Double,
    val nativeCurrency: String,
    val nativeCurrentPrice: Double,
    val holdingValueBaseCurrency: Double,
    val todayPnLAmountBaseCurrency: Double,
    val todayPnLPercent: Double,
    val horizons: Map<String, HorizonStatsDto> // Keys: "1D", "3D", "5D", "1M", "3M", "6M", "1Y"
)

@Serializable
data class HorizonStatsDto(
    val returnPercent: Double,
    val returnAmount: Double,
    val highPrice: Double,
    val lowPrice: Double
)

object WearSyncConstants {
    const val PATH_PORTFOLIO_SNAPSHOT = "/portfolio/snapshot"
    const val KEY_SNAPSHOT_JSON = "snapshot_json"
    const val PREFS_KEY_SNAPSHOT = "cached_portfolio_snapshot_json"
}
```

### 3. Phone Architecture & Execution Flow (`:phone`)

* **Namespace Configuration**: `android.namespace = "com.watchmymoney.phone"`, `defaultConfig.applicationId = "com.watchmymoney"`.
* **Data Layer (`Room`)**:
  * `HoldingEntity`: Records `id` (PK), `symbol`, `name`, `shares`, `costBasis` (user-entered average purchase price), `currency`.
  * DAO: Provides clean CRUD operations without over-engineered transaction tables for MVP.
* **Market Engine & Polling Strategy**:
  * **Daily Historical Ingestion**: Historical daily closing points (1M, 3M, 6M, 1Y) change once per day. They are fetched once every 24 hours at market close and cached locally in Room/DataStore.
  * **15-Minute Intraday Polling**: WorkManager only queries current prices and today's delta via Cloudflare Proxy (`FinnhubQuoteResponse`) during trading sessions.
  * **Trading Calendar Mathematics**:
    $$\text{Return}_{\text{today}} = \frac{P_{\text{current}} - P_{\text{close, prev}}}{P_{\text{close, prev}}} \times 100$$
    Multi-day horizons ($\tau \in \{3\text{D}, 5\text{D}, 1\text{M}, 3\text{M}, 6\text{M}, 1\text{Y}\}$) compare against the closing price of the $N$-th prior trading day, skipping non-trading weekends and market holidays.
  * **Currency Conversion**: Non-base currency items are converted using real-time FX rates into `holdingValueBaseCurrency` and `todayPnLAmountBaseCurrency`.
* **Wearable Publishing**:
  * Constructs `PutDataMapRequest.create(WearSyncConstants.PATH_PORTFOLIO_SNAPSHOT)`.
  * Calls `putDataMapRequest.asPutDataRequest().setUrgent()` before submitting to `Wearable.getDataClient(context).putDataItem()` to ensure immediate BLE dispatch.

### 4. Wear OS Architecture & Surfaces (`:wear`)

* **Namespace Configuration**: `android.namespace = "com.watchmymoney"` (retains root package to avoid R-class import churn across existing Wear Composables), `defaultConfig.applicationId = "com.watchmymoney"`.
* **Intake & Local Cache**:
  * `PortfolioWearableListenerService`: Extends `WearableListenerService`. Extracts `KEY_SNAPSHOT_JSON`, updates `PortfolioRepository`, and issues update requests:
    ```kotlin
    ComplicationDataSourceUpdateRequester.create(
        context,
        ComponentName(context, PortfolioComplicationService::class.java)
    ).requestUpdateAll()
    TileService.getUpdater(context).requestUpdate(PortfolioTileService::class.java)
    ```
* **Surface 1: Watch Face Complication (`PortfolioComplicationService`)**:
  * **Short Text**: Emits plain text string (e.g. `"+2.4%"`) and optional monochrome arrow icon. Text styling and tint are strictly delegated to the watch face theme.
  * **Ranged Value**: Clamped safely to avoid runtime exceptions:
    ```kotlin
    val clamped = todayPnLPercent.coerceIn(-5.0, 5.0).toFloat()
    ```
* **Surface 2: Wear OS Tile (`PortfolioTileService`)**:
  * Built using `androidx.wear.protolayout`.
  * Displays Total Net Worth in large primary typography, today's delta, and top 2 best/worst moving asset chips with deep-link launch into `MainScreen.kt`.
* **Surface 3: In-App Detail Screen (`PortfolioDetailScreen.kt`)**:
  * Avoids horizontal swipe rows to prevent conflict with `SwipeToDismissBox`.
  * Uses a compact 2-row toggle grid or rotary-driven horizon cycle selector (`1D`, `3D`, `5D`, `1M`, `3M`, `6M`, `1Y`) in the safe screen area.
  * Holding List Item: Displays symbol, native price, base holding value, and selected horizon return.
* **Offline Freshness Logic**:
  * Computes $\Delta t = \text{currentTimeMillis} - \text{snapshot.timestampMillis}$ using `TimeProvider`.
  * Renders `🕒 Xm ago` or `🕒 Xh ago` badge when stale.

--------------------------------------------------------------------------------

## Alternatives Considered

### Alternative 1: Direct Network Fetching & Calculation on Wear OS
* **Mechanism**: Implement OkHttp/Retrofit directly in the smartwatch app.
* **Reason for Rejection**: Smartwatches possess diminutive battery capacities (300–500 mAh). Regular radio wakeups for HTTP polling and parsing multi-year K-line arrays rapidly deplete watch charge and cause UI thread contention.

### Alternative 2: Touchscreen Portfolio Data Entry on Wear OS
* **Mechanism**: Build custom virtual keyboards on the Wear OS Compose screen.
* **Reason for Rejection**: Unacceptable interaction friction on 1.2–1.4" circular screens for entering multi-digit cost figures and alphanumeric tickers.

### Alternative 3: Transient RPC Messaging via Wearable `MessageClient`
* **Mechanism**: Use `Wearable.getMessageClient(context).sendMessage()` for real-time push events.
* **Reason for Rejection**: MessageClient drops packets when the watch is out of Bluetooth range or in Doze mode. `Wearable.getDataClient()` with `setUrgent()` buffers and replays automatically.

### Alternative 4: Cloud-Synchronized Backend (Firebase / Supabase)
* **Mechanism**: Deploy a cloud database for sync.
* **Reason for Rejection**: Over-engineered for a single-user personal utility, introduces recurring infrastructure costs, and violates local-first privacy.

--------------------------------------------------------------------------------

## Detailed Implementation Plan

### 1. Phased Execution Roadmap

* **Phase 1: Multi-Module Project Reorganization & Shared Model (`:core-model`)**
  * Update `settings.gradle.kts` to `include(":core-model", ":phone", ":wear")`.
  * Move existing `app/` codebase to `wear/`, configuring `namespace = "com.watchmymoney.wear"`.
  * Update CI/CD workflow `.github/workflows/deploy-play-store.yml` to build `:wear:bundleRelease`.
  * Define `:core-model` module with `PortfolioSnapshotDto.kt` and `WearSyncConstants.kt`.
  * Configure version catalog `libs.versions.toml` with KSP, Room, Retrofit, Tiles, and Serialization.
* **Phase 2: Mobile Companion Engine & Home Screen Widget (`:phone`)**
  * Configure `phone/build.gradle.kts` with `namespace = "com.watchmymoney.phone"` and `applicationId = "com.watchmymoney"`.
  * Implement Room DB for `HoldingEntity` (symbol, name, shares, average cost basis, currency).
  * Implement `MarketRemoteDataSource` for Cloudflare Proxy and Yahoo Finance historical close caching.
  * Implement `PortfolioMathEngine` for trading-session anchored multi-horizon calculations and FX conversions.
  * Build `PortfolioSyncWorker` with `WorkManager`.
  * Build Android Home Screen Glance AppWidget (`PortfolioGlanceWidget`, receiver, and XML metadata).
  * Build Compose UI for holding management.
* **Phase 3: Wearable Data Layer Pipeline & Synchronization**
  * Wire `WearDataSender` in `:phone` using `putDataMapRequest.asPutDataRequest().setUrgent()`.
  * Implement `PortfolioWearableListenerService` in `:wear` and update `PortfolioRepository`.
* **Phase 4: Wear OS Presentation Tier & Verification (`:wear`)**
  * Implement `PortfolioComplicationService` with clamped `RangedValue` and un-tinted `ShortText`.
  * Implement `PortfolioTileService` (ProtoLayout Tile).
  * Build `PortfolioDetailScreen` in Wear OS Compose with rotary/grid horizon selector.
  * Integrate navigation routing into `MainScreen.kt`.
  * Complete test suite (`HoldingDaoTest`, `PortfolioSyncWorkerTest`, `PortfolioComplicationServiceTest`, `PortfolioTileServiceTest`, `PortfolioRepositoryTest`, `PortfolioMathEngineTest`).

### 2. Comprehensive File Inventory

#### Root & Build System Configurations
* `settings.gradle.kts` (Modified): Update module includes to `include(":core-model", ":phone", ":wear")`.
* `gradle/libs.versions.toml` (Modified): Add version definitions for `ksp`, `play-services-wearable`, `workmanager`, `glance`, `room`, `kotlinx-serialization`, `retrofit`, `wear-tiles`, `protolayout`, and `androidx-compose-material3`.
* `build.gradle.kts` (Root) (Modified): Configure `ksp` and `kotlinx.serialization` plugin aliases.
* `.github/workflows/deploy-play-store.yml` (Modified): Update release build step to `:wear:bundleRelease` and path to `wear/build/outputs/bundle/release`.

#### Module `:core-model` (Shared Contract)
* `core-model/build.gradle.kts` (New): Gradle build script configuring Kotlin JVM library and serialization runtime.
* `core-model/src/main/java/com/watchmymoney/model/PortfolioSnapshotDto.kt` (New): Defines `@Serializable` DTOs with native currency, base valuation, and portfolio-wide horizons.
* `core-model/src/main/java/com/watchmymoney/model/WearSyncConstants.kt` (New): Constants for data layer paths and preference keys.

#### Module `:phone` (Companion Android Phone App)
* `phone/build.gradle.kts` (New): Android application module configuration targeting SDK 34 (`namespace = "com.watchmymoney.phone"`, `applicationId = "com.watchmymoney"`), configured with Compose, Room, KSP, Retrofit, WorkManager, Glance, and `:core-model`.
* `phone/src/main/AndroidManifest.xml` (New): Application manifest with `INTERNET`, `ACCESS_NETWORK_STATE`, launcher Activity, and Glance AppWidget receiver.
* `phone/src/main/res/xml/portfolio_glance_widget_info.xml` (New): Glance AppWidget metadata XML.
* `phone/src/main/java/com/watchmymoney/phone/PhoneApplication.kt` (New): Application class initializing WorkManager background sync.
* `phone/src/main/java/com/watchmymoney/phone/MainActivity.kt` (New): Mobile Jetpack Compose host Activity.
* `phone/src/main/java/com/watchmymoney/phone/data/local/AppDatabase.kt` (New): Room Database instance.
* `phone/src/main/java/com/watchmymoney/phone/data/local/HoldingEntity.kt` (New): Room table for stock/ETF positions (`id`, `symbol`, `name`, `shares`, `costBasis`, `currency`).
* `phone/src/main/java/com/watchmymoney/phone/data/local/HoldingDao.kt` (New): Room DAO providing CRUD operations and reactive Flow queries.
* `phone/src/main/java/com/watchmymoney/phone/data/remote/MarketRemoteDataSource.kt` (New): Remote data client fetching real-time quotes via Cloudflare Proxy and daily close series via Yahoo Finance.
* `phone/src/main/java/com/watchmymoney/phone/logic/PortfolioMathEngine.kt` (New): Math engine computing trading-session anchored multi-horizon returns (1D, 3D, 5D, 1M, 3M, 6M, 1Y) and FX conversions.
* `phone/src/main/java/com/watchmymoney/phone/sync/PortfolioSyncWorker.kt` (New): `CoroutineWorker` executing periodic quote polling, math calculation, Glance widget updates, and urgent DataClient publishing.
* `phone/src/main/java/com/watchmymoney/phone/sync/WearDataSender.kt` (New): Helper wrapping `Wearable.getDataClient(context).putDataItem()` with `setUrgent()`.
* `phone/src/main/java/com/watchmymoney/phone/widget/PortfolioGlanceWidget.kt` (New): Android Home Screen Glance AppWidget.
* `phone/src/main/java/com/watchmymoney/phone/widget/PortfolioGlanceWidgetReceiver.kt` (New): `GlanceAppWidgetReceiver` implementation.
* `phone/src/main/java/com/watchmymoney/phone/ui/PortfolioScreen.kt` (New): Mobile Jetpack Compose screen for managing holdings.

#### Module `:wear` (Wear OS Smartwatch App)
* `wear/build.gradle.kts` (Moved/Modified from `app/build.gradle.kts`): Configures `namespace = "com.watchmymoney.wear"`, `applicationId = "com.watchmymoney"`, adds `:core-model`, `play-services-wearable`, `wear-tiles`, `protolayout`, and `kotlinx-serialization`.
* `wear/src/main/AndroidManifest.xml` (Moved/Modified from `app/src/main/AndroidManifest.xml`): Registers `PortfolioWearableListenerService`, `PortfolioComplicationService`, and `PortfolioTileService`.
* `wear/src/main/java/com/watchmymoney/portfolio/data/PortfolioRepository.kt` (New): Wraps DataStore Preferences to read and write cached `PortfolioSnapshotDto`, exposing reactive `StateFlow`.
* `wear/src/main/java/com/watchmymoney/portfolio/sync/PortfolioWearableListenerService.kt` (New): Extends `WearableListenerService` to receive `/portfolio/snapshot` DataItems and trigger complication/tile updates via factory instances.
* `wear/src/main/java/com/watchmymoney/portfolio/complication/PortfolioComplicationService.kt` (New): Wear OS Complication provider for Short Text (un-tinted) and Ranged Value (clamped to `[-5.0, 5.0]`).
* `wear/src/main/java/com/watchmymoney/portfolio/tile/PortfolioTileService.kt` (New): Wear OS ProtoLayout Tile rendering glanceable net worth and top mover chips.
* `wear/src/main/java/com/watchmymoney/portfolio/ui/PortfolioDetailScreen.kt` (New): Wear OS Compose screen rendering holdings with rotary/grid horizon selector and relative freshness badges.
* `wear/src/main/java/com/watchmymoney/ui/MainScreen.kt` (Modified): Updates Wear OS Compose navigation to route between Salary Ticker and Portfolio Detail view.

#### Documentation & Testing
* `phone/src/test/java/com/watchmymoney/phone/PortfolioMathEngineTest.kt` (New): Unit tests verifying trading session 1D–1Y percentage formulas and multi-currency conversion accuracy using `TimeProvider`.
* `phone/src/test/java/com/watchmymoney/phone/data/local/HoldingDaoTest.kt` (New): In-memory Room database CRUD test.
* `phone/src/test/java/com/watchmymoney/phone/sync/PortfolioSyncWorkerTest.kt` (New): WorkManager execution test.
* `wear/src/test/java/com/watchmymoney/portfolio/PortfolioRepositoryTest.kt` (New): Unit tests verifying snapshot JSON serialization, DataStore caching, and relative time-skew badge formatting using `TimeProvider`.
* `wear/src/test/java/com/watchmymoney/portfolio/complication/PortfolioComplicationServiceTest.kt` (New): Unit tests verifying complication data generation and numerical clamping.
* `wear/src/test/java/com/watchmymoney/portfolio/tile/PortfolioTileServiceTest.kt` (New): Unit tests verifying ProtoLayout Tile layout generation.
* `AGENTS.md` (Modified): Updates codebase architecture map, module directories, and development guidelines to reflect multi-module structure.
* `TEST_INFRA.md` (Modified): Documents new test suites for Phone Room DB, WorkManager, and Wear OS Tile/Complication test harnesses.
