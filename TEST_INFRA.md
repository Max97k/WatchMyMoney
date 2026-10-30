# E2E Test Infrastructure Guide

This document outlines the testing strategy, test harness architecture, and feature coverage for **WatchMyMoney** across `:core-model`, `:phone`, and `:wear` modules.

## Feature Coverage Map

### 1. Onboarding & Salary Persistence (`:wear`)
* **Overview**: Guides the user through entering their annual salary upon first launch using a custom Wear OS numpad. Ensures the salary is successfully saved to Jetpack DataStore and transitions the UI to the ticker screen.
* **Key Scenarios Tested**:
  * First launch state (displays onboarding prompt when salary is not set).
  * Numpad input formatting (concatenating digits).
  * Leading zero prevention (preventing "0" or "0123" input starting with multiple zeros).
  * Backspace behavior (deleting last character, updating state).
  * Confirm button enabled/disabled state based on valid (>0) numeric input.
  * Successful saving of salary and transitioning layout.

### 2. Ticker & Real-Time Salary Engine (`:wear`)
* **Overview**: Performs calculations of the user's earnings in real-time, based on their annual salary, progress throughout the day, and custom reset hour constraints.
* **Key Scenarios Tested**:
  * Calculation accuracy at different times of day (Noon, Morning, End of Day).
  * Boundary conditions (zero salary, negative salary).
  * Reset hour shifts (e.g., reset hour set to 9 AM, starting the "day" calculation from yesterday 9 AM or today 9 AM depending on the current time).
  * Timezone-specific logic verification.

### 3. Salary & Portfolio Complications (`:wear`)
* **Overview**: Exports real-time watch face complications to display the user's earnings progress and portfolio return.
* **Key Scenarios Tested**:
  * Salary complication: `SHORT_TEXT`, `LONG_TEXT`, and `RANGED_VALUE`.
  * Portfolio complication (`PortfolioComplicationServiceTest`):
    * `SHORT_TEXT` with percentage format (`+2.4%` or `--%` fallback).
    * `RANGED_VALUE` clamping within safe boundaries `[-5.0, 5.0]`.
    * TapAction pending intent routing to `MainActivity` with `"portfolio_detail"`.
    * Preview data verification.

### 4. Wear OS Tiles (`:wear`)
* **Overview**: Fast, glanceable Wear OS ProtoLayout tile rendering total portfolio net worth, intraday delta, and top mover chip (`PortfolioTileServiceTest`).
* **Key Scenarios Tested**:
  * Dynamic layout generation via `PortfolioTileRenderer` with both populated and null snapshots.
  * Timeline entries and resource version stability.

### 5. Portfolio Data Layer & Time Skew (`:wear`)
* **Overview**: Jetpack DataStore caching of snapshot JSON emitted over Wearable Data Layer (`PortfolioRepositoryTest`).
* **Key Scenarios Tested**:
  * Serialization and retrieval of `PortfolioSnapshotDto`.
  * Resilient decoding returning null on corrupt payload.
  * Relative freshness formatting (`Just now`, `15m ago`, `3h ago`, `4d ago`).

### 6. Mobile Companion Room Database (`:phone`)
* **Overview**: Local SQLite/Room persistence for stock/ETF positions (`HoldingDaoTest`).
* **Key Scenarios Tested**:
  * Insertion, updating, and querying of `HoldingEntity` records.
  * Deletion and reactive Flow observation.

### 7. Portfolio Mathematical Engine (`:phone`)
* **Overview**: Pure deterministic calculations for trading-session anchored multi-horizon performance and multi-currency valuation (`PortfolioMathEngineTest`).
* **Key Scenarios Tested**:
  * 1D return anchored to previous close $P_{\text{prev\_close}}$.
  * Multi-day returns (3D, 5D, 1M, 3M, 6M, 1Y) anchored to $N$-th trading day close.
  * Foreign exchange (FX) conversion into target base currency (e.g., USD -> TWD).

---

## Test Harness Architecture

The WatchMyMoney test harness runs on the JVM using Robolectric to simulate the Android SDK environment, facilitating fast, robust local testing.

### 1. Robolectric on JVM
* Tests are located under `<module>/src/test/java/`.
* Test classes are annotated with `@RunWith(RobolectricTestRunner::class)`.
* Robolectric simulates core Android framework components (Context, Intents, PendingIntents, System Services) without requiring a physical device or emulator.

### 2. Compose UI Testing
* Leverages `createComposeRule()` (or `createAndroidComposeRule<ComponentActivity>()`) to mount Wear OS Compose UI elements.
* Uses Compose test semantics to locate nodes (`onNodeWithText`, `onNodeWithContentDescription`) and perform actions (`performClick`).
* Controls the frame rendering loop via `composeTestRule.mainClock` to test animations and frame-by-frame updates without causing test timeouts.

### 3. DataStore Isolation & Lifecycle
* Jetpack DataStore saves files locally to the device's storage. To prevent cross-test state pollution and `IllegalStateException` due to multiple active DataStore instances:
  * In unit tests, preference files are generated dynamically inside JUnit `@Rule val tempFolder = TemporaryFolder()` via `PreferenceDataStoreFactory.create()`.
  * In service tests, cleanups are executed in `@Before` and `@After` hooks:
    ```kotlin
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.filesDir.parentFile?.resolve("datastore")?.deleteRecursively()
    ```

### 4. Running the Verification Suite
```bash
# Run unit & Robolectric tests across all modules
./gradlew :core-model:test :phone:testDebugUnitTest :wear:testDebugUnitTest

# Assemble debug packages
./gradlew :wear:assembleDebug :phone:assembleDebug
```
