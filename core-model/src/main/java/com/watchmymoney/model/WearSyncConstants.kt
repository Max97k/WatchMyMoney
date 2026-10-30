package com.watchmymoney.model

object WearSyncConstants {
    const val PATH_PORTFOLIO_SNAPSHOT = "/portfolio/snapshot"
    const val KEY_SNAPSHOT_JSON = "snapshot_json"
    const val PREFS_KEY_SNAPSHOT = "cached_portfolio_snapshot_json"
    
    val HORIZONS = listOf("1D", "3D", "5D", "1M", "3M", "6M", "1Y")
}
