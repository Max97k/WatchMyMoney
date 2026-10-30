package com.watchmymoney.phone

import android.app.Application
import androidx.work.Configuration
import com.watchmymoney.phone.sync.PortfolioSyncWorker

class PhoneApplication : Application(), Configuration.Provider {

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        try {
            PortfolioSyncWorker.schedulePeriodicSync(this)
        } catch (_: Exception) {
        }
    }
}
