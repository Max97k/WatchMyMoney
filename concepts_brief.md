# Cross-Device Investment Portfolio Tracking & Wearable Complications

* **Author:** Max97k
* **Date:** 2026-10-30

## Overview

This feature integrates personal investment portfolio tracking and glanceable Wear OS complications directly into the `WatchMyMoney` ecosystem.

The system is architected as an integrated multi-module Android project under a unified `com.watchmymoney` namespace. Rather than copying external components verbatim, the phone companion is cleanly integrated and refactored:
1. **Phone Module (`:phone`)**: Provides a native Jetpack Compose interface for portfolio entry (tickers, shares, cost basis), runs background price polling via WorkManager (personal single-user scale), pre-computes multi-period returns (1D, 3D, 5D, 1M, 3M, 6M, 1Y) and currency conversions, and renders an Android Home Screen Glance AppWidget.
2. **Wear OS Module (`:wear` / existing app)**: Acts as a battery-efficient consumer. It receives pre-computed snapshot DTOs via the Google Play Services Wearable Data Layer (`Wearable.DataClient`), caches them locally in DataStore Preferences, and surfaces metrics across three distinct wear layers: Watch Face Complications, Wear OS ProtoLayout Tiles, and an in-app holding detail screen. Disconnected or stale states gracefully display relative time-skew indicators (`🕒 X min ago`).

## Analysis

### 1. UX & Visual Information Hierarchy (Wear OS Screen Constraints)
* **Complication Surface**: Space on circular watch faces is limited to 1-2 metrics (e.g., Total Net Worth or Today's P&L %). Detailed multi-period returns must be deferred to higher-surface components.
* **Wear OS ProtoLayout Tile**: Provides glanceable summaries (Total Value, Today's change, Top 2 mover chips) with a single-tap deep link to open the in-app detail view.
* **In-App Navigation**: Displaying 7 historical horizons (1D, 3D, 5D, 1M, 3M, 6M, 1Y) on a 1.2–1.4" circular screen requires a segmented pill picker or rotary scroll selector rather than complex full-size candlestick charts.

### 2. Synchronization & Architecture (Asymmetrical Producer-Consumer)
* **Decoupled Work Distribution**: Direct network calls and JSON parsing on the smartwatch are eliminated. The watch remains 100% offline-first, updating purely on push events from `WearableListenerService`.
* **Reliability via DataClient**: By using `DataClient.putDataItem()` with `/portfolio/snapshot` instead of transient `MessageClient` pings, Google Play Services guarantees store-and-forward syncing whenever the watch reconnects.
* **Payload Boundary**: The snapshot DTO must be serialized as a compact payload (<50KB), excluding historical transaction logs and raw tick data.

### 3. Integrated Refactoring & Identity Alignment
* **Unified Packaging**: Both phone and wear modules reside within this repository under the shared `com.watchmymoney` package name and shared signing configuration, satisfying Google Play Services Wearable Data Layer requirements.
* **Coexistence with Salary Ticker**: The portfolio feature is isolated within a dedicated domain (`com.watchmymoney.portfolio.*`), preserving the existing 60fps salary ticker loop and DataStore repository without regression.
* **API Quota & Resource Scaling**: Tailored for single-user personal deployment. While external API rate limits are relaxed due to single-user volume, local historical caching and adaptive polling are retained to optimize mobile battery life.

## Goals vs. Non-Goals

* **In-Scope Goals:**
  * Clean refactoring of the phone module into `WatchMyMoney` (`com.watchmymoney`).
  * Phone App: Portfolio management (tickers, shares, cost basis) backed by Room DB.
  * Phone App: WorkManager periodic market price and exchange rate updates.
  * Phone App: Multi-horizon return calculation (1D, 3D, 5D, 1M, 3M, 6M, 1Y).
  * Phone App: Glance AppWidget for Android home screen.
  * Sync Pipeline: Push pre-computed `PortfolioSnapshotDto` via `Wearable.DataClient` (`/portfolio/snapshot`).
  * Watch App: `WearableListenerService` caching snapshots to DataStore Preferences.
  * Watch App: Wear OS Complication provider (Short Text / Ranged Value for asset value / daily P&L).
  * Watch App: Wear OS Tile (ProtoLayout) for glanceable portfolio summaries.
  * Watch App: Wear OS Compose screen displaying holding details and period toggles (1D to 1Y).
  * Watch App: Offline grace handling with relative time-skew badge (`🕒 15m ago`).

* **Out-of-Scope Non-Goals:**
  * Direct network fetching, HTTP requests, or API keys on the Wear OS watch.
  * Stock ticker and cost-basis input on the watch touchscreen.
  * Real-time intraday candlestick chart rendering on Wear OS.
  * External cloud accounts or third-party cloud sync outside local Google Play Services Data Layer.

## Alternatives Weighed

* **Direct Fetching on Wear OS**:
  * *Rejected*: Handheld watches have severe battery constraints, unstable Wi-Fi/LTE connections, and high latency over Bluetooth proxy. Parsing multi-year K-line JSON arrays on low-power watch chips causes severe frame drops.
* **Watch UI Portfolio Entry**:
  * *Rejected*: Typing tickers (e.g., `2330.TW`, `NVDA`), decimal shares, and cost prices on a 1.2" circular touch keyboard creates unacceptable input friction.
* **Transient Socket / MessageClient Sync**:
  * *Rejected*: `MessageClient` drops packets when the watch is disconnected. `DataClient.putDataItem()` provides automated buffering and synchronization upon reconnection.

## Key Decisions & Staging for Next Steps

* **Decision 1 (Unified Multi-Module Structure)**: Reorganize the project into a cohesive multi-module Gradle structure:
  * `:phone` — Companion Android mobile application (portfolio entry, math engine, WorkManager, Glance widget).
  * `:wear` — Existing Wear OS smartwatch application (complications, tiles, compose viewer).
  * `:core-model` (or shared DTO) — Shared serialized data contracts (`PortfolioSnapshotDto`).
* **Decision 2 (Compact Shared DTO)**: Establish a shared Kotlin Serialization DTO containing only summary aggregates and pre-calculated percentage returns per horizon.
* **Decision 3 (Staged Delivery)**:
  * Milestone 1: Multi-module Gradle reorganization & shared DTO contract.
  * Milestone 2: Refactored Phone Module (`:phone`) with Room, WorkManager, and Glance AppWidget.
  * Milestone 3: Wearable Data Layer sync & Watch DataStore caching.
  * Milestone 4: Watch Complication + Tile + In-App Detail View with multi-horizon toggle.
