# Goldfish Consolidated Review Report

**Target Document:** [`docs/designs/cross_device_portfolio_tracking.md`](file:///c:/Users/b/WatchMyMoney/docs/designs/cross_device_portfolio_tracking.md)  
**Date:** 2026-10-30  
**Review Preset:** Consolidated report with all review rubrics (Uninterrupted Full Flow)  
**Reviewers Executed:** `egm-zoom-out`, `egm-comprehension`, `egm-design`, `egm-implementation-readiness`, `egm-codebase-details`

---

## 1. Executive Summary

The Goldfish reviewer swarm conducted an exhaustive audit across high-altitude simplicity (Zoom Out), reader comprehension, systems architecture & Wear OS constraints (Design Critic), implementation readiness, and codebase consistency. 

While the fundamental concept (Phone as calculation producer + Wear OS as offline consumer via Google Play Services Wearable Data Layer) is sound, the review revealed **8 Critical Blockers** (such as AGP namespace collisions, compile-time API errors, and multi-currency DTO math defects) and **10 Major architectural oversights** that must be resolved before implementation.

---

## 2. Consolidated Findings by Priority

### 🔴 Blocker Findings (Must Be Resolved Before Implementation)

1. **AGP 8.0+ Namespace Collision Between `:phone` and `:wear`**  
   * **Source:** `egm-design` (Lines 27, 67, 279, 293)
   * **Issue:** Android Gradle Plugin (AGP) 8.0+ enforces unique `android.namespace` values per module. Assigning `com.watchmymoney` to both `:phone` and `:wear` will cause an immediate fatal Gradle build failure during R-class generation.
   * **Action Required:** Decouple AGP namespace from Play Store `applicationId`. Configure `:phone` with `namespace = "com.watchmymoney.phone"` and `:wear` with `namespace = "com.watchmymoney.wear"`, while retaining the identical `applicationId = "com.watchmymoney"` and shared signing key for Data Layer pairing.

2. **CI/CD Pipeline & Build Output Breakage on Module Renaming**  
   * **Source:** `egm-codebase-details`, `egm-implementation-readiness` (Lines 269, 293–294; `.github/workflows/deploy-play-store.yml`)
   * **Issue:** Renaming `:app` to `:wear` breaks the existing GitHub Actions deployment workflow, which hardcodes `./gradlew bundleRelease` and `releaseDirectory: app/build/outputs/bundle/release`.
   * **Action Required:** Add `.github/workflows/deploy-play-store.yml` to the File Inventory. Update Phase 1 to migrate CI/CD tasks to `:wear:bundleRelease` and target `wear/build/outputs/bundle/release`.

3. **Missing KSP Plugin & Serialization Tooling for Room and Wear**  
   * **Source:** `egm-codebase-details`, `egm-implementation-readiness` (Lines 270, 271, 279, 293)
   * **Issue:** The project uses Kotlin 2.0.20. Room annotation processing requires Google KSP (`com.google.devtools.ksp`), which is missing from `libs.versions.toml`. Additionally, `:wear` needs the `kotlinx.serialization` plugin and runtime dependency to deserialize cached snapshots in `PortfolioRepository`.
   * **Action Required:** Add `ksp` and `kotlinx-serialization` to `gradle/libs.versions.toml`, root `build.gradle.kts`, and module build scripts.

4. **Non-Existent Static API Call on `ComplicationDataSourceUpdateRequester`**  
   * **Source:** `egm-codebase-details`, `egm-design` (Lines 177, 258)
   * **Issue:** Line 177 calls `ComplicationDataSourceUpdateRequester.requestUpdateAll(context)`. In the AndroidX Wear Watchface API, `requestUpdateAll()` is strictly an instance method. Calling it statically fails compilation.
   * **Action Required:** Update code specification to instantiate the requester via:
     ```kotlin
     ComplicationDataSourceUpdateRequester.create(
         context, ComponentName(context, PortfolioComplicationService::class.java)
     ).requestUpdateAll()
     ```

5. **Missing Native Currency & Valuation in Shared Contract DTO**  
   * **Source:** `egm-design` (Lines 121–138, 165, 191)
   * **Issue:** `HoldingItemSnapshotDto` lacks `nativeCurrency`, `nativeCurrentPrice`, `holdingValueBaseCurrency`, and `todayPnLAmountBaseCurrency`. In multi-currency portfolios (e.g. `2330.TW` in TWD alongside `NVDA` in USD), multiplying shares by current price on the watch corrupts valuation by 30x.
   * **Action Required:** Update `HoldingItemSnapshotDto` to include explicit native currency values and pre-converted base currency valuation. The watch must never attempt currency conversion.

6. **Trading Calendar vs. Wall-Clock Math on Multi-Horizon Calculations**  
   * **Source:** `egm-design`, `egm-comprehension` (Lines 162–164)
   * **Issue:** Using naive calendar time subtraction ($t - \tau$) fails on Mondays and holidays because financial markets are closed ($P_{t-\tau} = \text{null}$). 1D return must strictly be measured against the previous trading session's official close ($P_{\text{prev\_close}}$), and multi-day horizons must reference prior trading session closes.
   * **Action Required:** Redefine calculation logic around trading session closes and document prior-trading-day fallback.

7. **Runtime Crash in `RangedValue` Complication on Volatility Exceeding 5%**  
   * **Source:** `egm-design` (Line 182)
   * **Issue:** In `RangedValueComplicationData`, values exceeding the `[min, max]` bound trigger an unhandled `IllegalArgumentException`, crashing the watch complication service.
   * **Action Required:** Explicitly clamp the percentage value before passing it to the complication builder:
     ```kotlin
     val clamped = todayPnLPercent.coerceIn(-5.0, 5.0).toFloat()
     ```

8. **Navigation Routing Location Contradiction**  
   * **Source:** `egm-codebase-details`, `egm-comprehension` (Lines 263, 300)
   * **Issue:** The document lists modifying `MainActivity.kt` for Wear navigation routing. In this codebase, `MainActivity.kt` only hosts `MainScreen()`. The actual navigation router (`SwipeDismissableNavHost`) is located in `app/src/main/java/com/watchmymoney/ui/MainScreen.kt`.
   * **Action Required:** Target `wear/src/main/java/com/watchmymoney/ui/MainScreen.kt` in the file inventory and define the entry routing hierarchy.

---

### 🟡 Major Findings

9. **Watch UI Gesture Conflict: Horizontal Pill Row vs. Swipe-to-Dismiss**  
   * **Source:** `egm-design` (Lines 187–191)
   * **Issue:** Placing a horizontally scrolling row of 7 pills inside Wear OS Compose causes touch gesture conflicts with `SwipeToDismissBox`, causing accidental app dismissal when swiping across horizons.
   * **Action Required:** Replace horizontal scrolling with a compact vertical rotary cycle picker or a 2-row compact toggle grid within safe screen boundaries.

10. **Redundant 15-Minute Historical Scraping & API Quota Waste**  
    * **Source:** `egm-design`, `egm-zoom-out` (Lines 79, 160–161, 166–168)
    * **Issue:** Historical closing prices for 1M/3M/1Y do not change intraday. Scraping historical candle charts every 15 minutes triggers HTTP 429 rate limits on Yahoo Finance and drains phone battery.
    * **Action Required:** Decouple quote polling: fetch and cache historical daily close series once every 24 hours at market close; use the 15-minute worker cycle solely to update current quotes and calculate deltas against cached historical closes.

11. **Missing `TransactionEntity` and `TransactionDao` in File Inventory**  
    * **Source:** `egm-codebase-details`, `egm-implementation-readiness`, `egm-comprehension` (Lines 159, 249, 282–284)
    * **Issue:** The architecture specifies tracking transaction history, but `TransactionEntity.kt` and `TransactionDao.kt` were omitted from the file inventory.
    * **Action Required:** Explicitly add `TransactionEntity.kt` and `TransactionDao.kt` to the inventory, or specify that MVP uses user-entered average cost basis on `HoldingEntity`.

12. **Undeclared Dependencies in Version Catalog (`libs.versions.toml`)**  
    * **Source:** `egm-codebase-details`, `egm-implementation-readiness` (Line 270)
    * **Issue:** `libs.versions.toml` lacks entries for `retrofit`, `retrofit-kotlinx-serialization-converter`, `wear-tiles`, `protolayout`, and mobile Compose `material3`.
    * **Action Required:** Fully enumerate all required library and plugin versions in the catalog update.

13. **Wear OS Platform Invariant Violation: Complication Semantic Text Tinting**  
    * **Source:** `egm-design`, `egm-codebase-details` (Line 181)
    * **Issue:** Wear OS Complication data providers cannot control text color in `ShortTextComplicationData`. Typography styling is controlled exclusively by the active watch face theme.
    * **Action Required:** Clarify that the complication outputs plain text strings (e.g. `"+2.4%"`) and an optional monochrome trend icon; semantic color styling is restricted to the Tile and in-app Compose screen.

14. **Omission of `setUrgent()` on `Wearable.DataClient` Transfers**  
    * **Source:** `egm-design`, `egm-comprehension` (Lines 171–172)
    * **Issue:** Standard `putDataItem()` calls without `setUrgent()` are delayed up to 30 minutes over Bluetooth Low Energy by Google Play Services.
    * **Action Required:** Explicitly call `putDataMapRequest.asPutDataRequest().setUrgent()` upon manual refreshes and market quote syncs.

15. **Missing Portfolio-Level Multi-Horizon Statistics in Shared DTO**  
    * **Source:** `egm-design` (Lines 121–128)
    * **Issue:** `PortfolioSnapshotDto` only contains daily P&L figures (`todayPnLPercent`), with no portfolio-wide multi-horizon statistics (`1M`, `1Y`). Toggling horizons would only update individual stock items, not total portfolio performance.
    * **Action Required:** Add `val portfolioHorizons: Map<String, HorizonStatsDto>` to `PortfolioSnapshotDto`.

16. **WorkManager Adaptive Scheduling Feasibility Across Non-Overlapping Exchanges**  
    * **Source:** `egm-design`, `egm-comprehension` (Lines 167–168)
    * **Issue:** A single `PeriodicWorkRequest` cannot dynamically mutate its repeat interval, and TWSE (01:00–05:30 UTC) and US markets (13:30–20:00 UTC) have no overlapping hours.
    * **Action Required:** Clarify the scheduling engine using chained or separate `PeriodicWorkRequest` tasks configured for trading days vs off-market periods.

17. **Incomplete Test Inventory Coverage**  
    * **Source:** `egm-implementation-readiness`, `egm-codebase-details` (Lines 302–305)
    * **Issue:** Test inventory only specifies two test files. Unit/Robolectric tests for `HoldingDao`, `PortfolioSyncWorker`, `PortfolioComplicationService`, and `PortfolioTileService` are missing, and `TEST_INFRA.md` is omitted.
    * **Action Required:** Expand the test inventory and include `TEST_INFRA.md` in the documentation inventory.

18. **YAGNI Architecture Review on Mobile Glance AppWidget and Double Caching**  
    * **Source:** `egm-zoom-out`
    * **Issue:** `egm-zoom-out` flagged that Phone Glance Widget is scope creep for a Wear OS app, and storing DataItem payloads into DataStore Preferences is a double-caching tier on Wear OS.
    * **Assessment:** The phone widget was explicitly requested by the user in chat. However, the double-caching mechanism on the watch can be streamlined: keep the DataStore persistence as an offline fallback repository, but ensure in-memory StateFlow updates directly from `DataClient` events without redundant disk roundtrips.

---

### 🟢 Nit Findings

19. **Financial Jargon Definitions:** Define acronyms upon first use (`P&L`, `FX`, `K-line / Candlestick`, `OHLC`).
20. **Unused Speculative Fields:** Remove `targetAllocation` from `HoldingEntity` unless portfolio rebalancing is in scope.
21. **Glance Widget Metadata:** Add `PortfolioGlanceWidgetReceiver.kt` and `res/xml/portfolio_glance_widget_info.xml` to the file inventory.
22. **Clock Abstraction Reuse:** Reuse the existing [`TimeProvider`](file:///c:/Users/b/WatchMyMoney/app/src/main/java/com/watchmymoney/logic/TimeProvider.kt#L3) utility in new unit tests instead of reinventing time providers.
23. **Floating Point Precision:** Ensure the presentation layer formats currency and percentages via `DecimalFormat` to avoid IEEE 754 precision artifacts.

---

## 3. Traceability Matrix

| Raw Finding | Source Reviewer | Severity | Consolidated Action Item |
|---|---|---|---|
| AGP Namespace Collision | `egm-design` | 🔴 Blocker | Item 1: Split namespaces into `com.watchmymoney.phone` & `.wear` |
| CI/CD Pipeline Breakage | `egm-codebase-details`, `egm-readiness` | 🔴 Blocker | Item 2: Update `.github/workflows/deploy-play-store.yml` to `:wear` |
| Missing KSP & Serialization | `egm-codebase-details`, `egm-readiness` | 🔴 Blocker | Item 3: Add KSP and Kotlinx Serialization to build toolchain |
| Static Complication API Call | `egm-codebase-details`, `egm-design` | 🔴 Blocker | Item 4: Instantiate `ComplicationDataSourceUpdateRequester.create()` |
| Missing Currency in DTO | `egm-design` | 🔴 Blocker | Item 5: Add native/base currency fields to `HoldingItemSnapshotDto` |
| Wall-Clock vs Trading Days | `egm-design`, `egm-comprehension` | 🔴 Blocker | Item 6: Anchor 1D to previous trading close; fix calendar math |
| RangedValue Volatility Crash | `egm-design` | 🔴 Blocker | Item 7: Clamp daily return within `[-5.0, 5.0]` before builder call |
| Navigation Target Error | `egm-codebase-details`, `egm-comprehension` | 🔴 Blocker | Item 8: Target `MainScreen.kt` instead of `MainActivity.kt` |
| Horizontal Pill Swipe Conflict | `egm-design` | 🟡 Major | Item 9: Replace horizontal pill scroll with vertical/rotary toggle |
| 15-Min Historical Scraping | `egm-design`, `egm-zoom-out` | 🟡 Major | Item 10: Cache historical series once/day; poll only current quotes |
| Missing Transaction Files | `egm-codebase-details`, `egm-readiness` | 🟡 Major | Item 11: Add `TransactionEntity.kt` / `Dao` or scope to scalar cost |
| Missing Catalog Dependencies | `egm-codebase-details`, `egm-readiness` | 🟡 Major | Item 12: Add Retrofit, OkHttp, Tiles, ProtoLayout to catalog |
| Complication Semantic Tint | `egm-design`, `egm-codebase-details` | 🟡 Major | Item 13: Delegate text coloring to watch face theme |
| Omission of `setUrgent()` | `egm-design`, `egm-comprehension` | 🟡 Major | Item 14: Mandate `putDataMapRequest.asPutDataRequest().setUrgent()` |
| Missing Portfolio-Level Stats | `egm-design` | 🟡 Major | Item 15: Add `portfolioHorizons` map to `PortfolioSnapshotDto` |
| Multi-Exchange Schedule | `egm-design`, `egm-comprehension` | 🟡 Major | Item 16: Clarify WorkManager schedule across distinct timezones |
| Incomplete Test Inventory | `egm-readiness`, `egm-codebase-details` | 🟡 Major | Item 17: Add DAO, Worker, Tile, Complication tests & `TEST_INFRA.md` |
| Glance Widget / Caching YAGNI | `egm-zoom-out` | 🟡 Major | Item 18: Streamline in-memory caching while keeping requested widget |
| Acronyms, KSP, Precision Nits | All Reviewers | 🟢 Nit | Items 19–23: Fix definitions, metadata XML, and precision formatting |
