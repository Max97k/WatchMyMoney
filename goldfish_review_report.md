# Goldfish Annotated Review Report

**Status:** resolved
**Target:** [`docs/designs/cross_device_portfolio_tracking.md`](file:///c:/Users/b/WatchMyMoney/docs/designs/cross_device_portfolio_tracking.md) (`full file`)

## Prioritized Findings & AI Suggestions

### 1. AGP 8.0+ Namespace Collision Between `:phone` and `:wear` [`egm-design`] - Severity: High
* **Affected Scope:** [Lines 27, 67, 279, 293](docs/designs/cross_device_portfolio_tracking.md#L27-L293)
* **Discrepancy Description:** Both `:phone` and `:wear` modules are assigned the same package `com.watchmymoney` as their AGP namespace, which triggers a fatal AGP build error during R-class generation.
* **Rationale:** In AGP 8+, each module must have a unique `android.namespace`.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Play Store companion linking relies on `applicationId`, not `namespace`. We can assign `namespace = "com.watchmymoney.phone"` to `:phone` and `namespace = "com.watchmymoney.wear"` to `:wear`, while keeping `applicationId = "com.watchmymoney"` on both.
* ***Proposed Edit:***
  * Location: Section 1 & Section 4
  * Change: Explicitly document `namespace = "com.watchmymoney.phone"` for `:phone` and `namespace = "com.watchmymoney.wear"` for `:wear`, preserving shared `applicationId = "com.watchmymoney"`.

### 2. CI/CD Pipeline & Build Output Breakage on Module Renaming [`egm-codebase-details`, `egm-implementation-readiness`] - Severity: High
* **Affected Scope:** [Lines 269, 293–294; `.github/workflows/deploy-play-store.yml`](docs/designs/cross_device_portfolio_tracking.md#L269-L294)
* **Discrepancy Description:** Renaming `:app` to `:wear` breaks the existing deployment workflow which hardcodes `bundleRelease` and `app/build/outputs/bundle/release`.
* **Rationale:** CI/CD will fail to locate the release bundle.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Add `.github/workflows/deploy-play-store.yml` to the File Inventory and update the build command to `:wear:bundleRelease` with target directory `wear/build/outputs/bundle/release`.
* ***Proposed Edit:***
  * Location: Detailed Implementation Plan, Phase 1 & File Inventory
  * Change: Include `.github/workflows/deploy-play-store.yml` with CI task updates.

### 3. Missing KSP Plugin & Serialization Tooling [`egm-codebase-details`, `egm-implementation-readiness`] - Severity: High
* **Affected Scope:** [Lines 270, 271, 279, 293](docs/designs/cross_device_portfolio_tracking.md#L270-L293)
* **Discrepancy Description:** Kotlin 2.0.20 requires Google KSP for Room compiler; `:wear` also requires `kotlinx.serialization` plugin to deserialize snapshots.
* **Rationale:** Compilation fails without KSP and serialization plugins.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Explicitly declare `com.google.devtools.ksp` and `kotlinx-serialization` in `libs.versions.toml`, root `build.gradle.kts`, and module build scripts.
* ***Proposed Edit:***
  * Location: Detailed Implementation Plan, Root & Build System Configurations
  * Change: Add `ksp` and `kotlinx-serialization` plugin/library definitions to version catalog and module build scripts.

### 4. Non-Existent Static API Call on `ComplicationDataSourceUpdateRequester` [`egm-codebase-details`, `egm-design`] - Severity: High
* **Affected Scope:** [Lines 177, 258](docs/designs/cross_device_portfolio_tracking.md#L177)
* **Discrepancy Description:** `requestUpdateAll()` called statically instead of on an instance.
* **Rationale:** Fails compilation.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Instantiate via `ComplicationDataSourceUpdateRequester.create(context, ComponentName(...)).requestUpdateAll()`.
* ***Proposed Edit:***
  * Location: Technical Plan, Section 4
  * Change: Replace static call with proper factory instantiation.

### 5. Missing Native Currency & Valuation in Shared Contract DTO [`egm-design`] - Severity: High
* **Affected Scope:** [Lines 121–138, 165, 191](docs/designs/cross_device_portfolio_tracking.md#L121-L191)
* **Discrepancy Description:** `HoldingItemSnapshotDto` lacks `nativeCurrency`, `nativeCurrentPrice`, `holdingValueBaseCurrency`, and `todayPnLAmountBaseCurrency`.
* **Rationale:** In multi-currency portfolios (TWD + USD), watch cannot correctly display or calculate total value without native currency info and pre-converted base currency figures.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Add `nativeCurrency`, `nativeCurrentPrice`, `holdingValueBaseCurrency`, and `todayPnLAmountBaseCurrency` to `HoldingItemSnapshotDto`.
* ***Proposed Edit:***
  * Location: Technical Plan, Section 2 (`PortfolioSnapshotDto.kt`)
  * Change: Enrich DTO with explicit native and base currency fields.

### 6. Trading Calendar vs. Wall-Clock Math on Multi-Horizon Calculations [`egm-design`, `egm-comprehension`] - Severity: High
* **Affected Scope:** [Lines 162–164](docs/designs/cross_device_portfolio_tracking.md#L162-L164)
* **Discrepancy Description:** Wall-clock day subtraction $t - \tau$ hits weekends/holidays where no market data exists.
* **Rationale:** 1D return must strictly be measured against the previous trading session's official close.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Redefine calculation around trading session closes and document previous trading day fallback.
* ***Proposed Edit:***
  * Location: Technical Plan, Section 3
  * Change: Replace naive subtraction formula with trading-session close benchmark.

### 7. Runtime Crash in `RangedValue` Complication on Volatility Exceeding 5% [`egm-design`] - Severity: High
* **Affected Scope:** [Line 182](docs/designs/cross_device_portfolio_tracking.md#L182)
* **Discrepancy Description:** Passing values outside `[-5.0, 5.0]` into `RangedValueComplicationData.Builder` triggers an unhandled `IllegalArgumentException`.
* **Rationale:** Volatility >5% crashes the complication service.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Enforce `.coerceIn(-5.0, 5.0)` clamping before building complication data.
* ***Proposed Edit:***
  * Location: Technical Plan, Section 4
  * Change: Add explicit numeric clamping to `RangedValue` complication mapping.

### 8. Navigation Routing Location Contradiction [`egm-codebase-details`, `egm-comprehension`] - Severity: High
* **Affected Scope:** [Lines 263, 300](docs/designs/cross_device_portfolio_tracking.md#L263-L300)
* **Discrepancy Description:** Document claims `MainActivity.kt` contains navigation routing, but actual routing is in `MainScreen.kt`.
* **Rationale:** Incorrect target file in implementation plan.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Target `wear/src/main/java/com/watchmymoney/ui/MainScreen.kt` in the file inventory.
* ***Proposed Edit:***
  * Location: Detailed Implementation Plan, Module `:wear` File Inventory
  * Change: Replace `MainActivity.kt` with `MainScreen.kt`.

### 9. Watch UI Gesture Conflict: Horizontal Pill Row vs. Swipe-to-Dismiss [`egm-design`] - Severity: Medium
* **Affected Scope:** [Lines 187–191](docs/designs/cross_device_portfolio_tracking.md#L187-L191)
* **Discrepancy Description:** Horizontal scrolling pills conflict with Wear OS `SwipeToDismissBox`.
* **Rationale:** Swiping across pills will accidentally close the app.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Replace the horizontal scrolling row with a compact 2-row toggle grid or rotary-driven horizon cycle selector.
* ***Proposed Edit:***
  * Location: Technical Plan, Section 4
  * Change: Update UI design to use rotary-driven or compact safe-zone toggle.

### 10. Redundant 15-Minute Historical Scraping & API Quota Waste [`egm-design`, `egm-zoom-out`] - Severity: Medium
* **Affected Scope:** [Lines 79, 160–161, 166–168](docs/designs/cross_device_portfolio_tracking.md#L79-L168)
* **Discrepancy Description:** Scraping multi-year historical candles every 15 minutes wastes battery and triggers rate limits.
* **Rationale:** Historical closes only change once a day at market close.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Cache historical closing points once every 24 hours at market close; use the 15-minute worker cycle purely for current quotes.
* ***Proposed Edit:***
  * Location: Technical Plan, Section 3
  * Change: Decouple intraday quote polling from daily historical close caching.

### 11. Missing `TransactionEntity` and `TransactionDao` in File Inventory [`egm-codebase-details`, `egm-implementation-readiness`] - Severity: Medium
* **Affected Scope:** [Lines 159, 249, 282–284](docs/designs/cross_device_portfolio_tracking.md#L159-L284)
* **Discrepancy Description:** Architecture mentions `TransactionEntity`, but file inventory omitted transaction files.
* **Rationale:** Implementer would be forced to guess whether transactions are in scope.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** For MVP, streamline to user-entered average cost basis on `HoldingEntity` (`shares`, `costBasis`), explicitly removing speculative `TransactionEntity` to keep the database minimal.
* ***Proposed Edit:***
  * Location: Technical Plan Section 3 & Detailed Implementation Plan
  * Change: Remove `TransactionEntity` and clarify that `HoldingEntity` stores scalar average cost basis.

### 12. Undeclared Dependencies in Version Catalog (`libs.versions.toml`) [`egm-codebase-details`, `egm-implementation-readiness`] - Severity: Medium
* **Affected Scope:** [Line 270](docs/designs/cross_device_portfolio_tracking.md#L270)
* **Discrepancy Description:** Version catalog update omitted `retrofit`, `wear-tiles`, `protolayout`, and mobile Compose `material3`.
* **Rationale:** Missing dependencies cause build errors.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Enumerate all required libraries and plugins in `libs.versions.toml`.
* ***Proposed Edit:***
  * Location: Detailed Implementation Plan, File Inventory
  * Change: Add full list of required library keys to `libs.versions.toml` update.

### 13. Wear OS Complication Semantic Text Tint Invariant [`egm-design`, `egm-codebase-details`] - Severity: Medium
* **Affected Scope:** [Line 181](docs/designs/cross_device_portfolio_tracking.md#L181)
* **Discrepancy Description:** Complication data sources cannot style text colors in `ShortTextComplicationData`.
* **Rationale:** Text color is dictated exclusively by the watch face theme.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Document that the complication outputs plain text strings (e.g. `"+2.4%"`) and an optional monochrome trend icon, delegating color theming to the watch face.
* ***Proposed Edit:***
  * Location: Technical Plan, Section 4
  * Change: Clarify text styling constraints for complications.

### 14. Omission of `setUrgent()` on `Wearable.DataClient` Transfers [`egm-design`, `egm-comprehension`] - Severity: Medium
* **Affected Scope:** [Lines 171–172](docs/designs/cross_device_portfolio_tracking.md#L171-L172)
* **Discrepancy Description:** Standard `putDataItem` without `setUrgent()` is delayed up to 30 minutes over Bluetooth LE.
* **Rationale:** Causes delayed sync on watch.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Mandate calling `putDataMapRequest.asPutDataRequest().setUrgent()` upon manual refreshes and market sync.
* ***Proposed Edit:***
  * Location: Technical Plan, Section 3
  * Change: Add `setUrgent()` to DataClient submission specification.

### 15. Missing Portfolio-Level Multi-Horizon Statistics in Shared DTO [`egm-design`] - Severity: Medium
* **Affected Scope:** [Lines 121–128](docs/designs/cross_device_portfolio_tracking.md#L121-L128)
* **Discrepancy Description:** `PortfolioSnapshotDto` only contains daily P&L figures, missing overall portfolio 1M/1Y statistics.
* **Rationale:** Toggling horizons would only update individual stock items, not overall portfolio performance.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Add `val portfolioHorizons: Map<String, HorizonStatsDto>` to `PortfolioSnapshotDto`.
* ***Proposed Edit:***
  * Location: Technical Plan, Section 2
  * Change: Add `portfolioHorizons` to `PortfolioSnapshotDto`.

### 16. Incomplete Test Inventory Coverage [`egm-implementation-readiness`, `egm-codebase-details`] - Severity: Medium
* **Affected Scope:** [Lines 302–305](docs/designs/cross_device_portfolio_tracking.md#L302-L305)
* **Discrepancy Description:** Test inventory omits DAO, Worker, Tile, and Complication unit tests, and omits `TEST_INFRA.md`.
* **Rationale:** Violates codebase test requirements.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Expand test inventory to include `HoldingDaoTest`, `PortfolioSyncWorkerTest`, `PortfolioComplicationServiceTest`, `PortfolioTileServiceTest`, and list `TEST_INFRA.md`.
* ***Proposed Edit:***
  * Location: Detailed Implementation Plan, Documentation & Testing
  * Change: Add test files and `TEST_INFRA.md` to inventory.

### 17. Skeptical Architect YAGNI Critique on Mobile Glance AppWidget [`egm-zoom-out`] - Severity: Medium
* **Affected Scope:** [Lines 29–30, 81, 170, 253, 289](docs/designs/cross_device_portfolio_tracking.md#L29-L289)
* **Discrepancy Description:** `egm-zoom-out` argued that the mobile Glance AppWidget is scope creep for a Wear OS app.
* **Rationale:** Zoom-out recommends dropping the widget to keep the project focused purely on Wear OS.
* ***AI Suggestion:*** CONTEST
* ***Justification:** The mobile home screen widget was an explicit, non-negotiable functional requirement requested directly by the product owner in chat (*"另外竟然有了APP之後，手機APP的桌面小工具也要可以支援"*). It is in-scope and deliberate.
* ***Proposed Edit:*** None (Retain Glance AppWidget in design).

### 18. Jargon, Clock Abstraction & Precision Nits [`egm-comprehension`, `egm-codebase-details`] - Severity: Low
* **Affected Scope:** [Lines 21, 40, 158, 280, 289](docs/designs/cross_device_portfolio_tracking.md#L21-L289)
* **Discrepancy Description:** Undefined acronyms, unused `targetAllocation` field, missing Glance widget XML metadata, and clock abstraction reuse.
* **Rationale:** Minor code cleanliness and formatting improvements.
* ***AI Suggestion:*** PROPOSE FIX
* ***Justification:** Remove unused `targetAllocation`, define acronyms, add widget XML metadata, and reuse existing `TimeProvider` in tests.
* ***Proposed Edit:***
  * Location: Various sections
  * Change: Clean up terminology, remove `targetAllocation`, specify `TimeProvider` reuse and widget XML.
