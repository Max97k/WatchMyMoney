// Copyright 2026 Max97k
// SPDX-License-Identifier: MIT
package com.watchmymoney.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class UserConfig(
    val annualSalary: Double = 0.0,
    val currencySymbol: String = "$",
    val resetHour: Int = 0
)

class SalaryRepository(private val dataStore: DataStore<Preferences>) {

    private object Keys {
        val ANNUAL_SALARY = doublePreferencesKey("annual_salary")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val RESET_HOUR = intPreferencesKey("reset_hour")
    }

    val userConfig: Flow<UserConfig> = dataStore.data
        .map { preferences ->
            UserConfig(
                annualSalary = preferences[Keys.ANNUAL_SALARY] ?: 0.0,
                currencySymbol = preferences[Keys.CURRENCY_SYMBOL] ?: "$",
                resetHour = preferences[Keys.RESET_HOUR] ?: 0
            )
        }

    suspend fun updateConfig(
        annualSalary: Double? = null,
        currencySymbol: String? = null,
        resetHour: Int? = null
    ) {
        dataStore.edit { settings ->
            if (annualSalary != null) {
                settings[Keys.ANNUAL_SALARY] = annualSalary
            }
            if (currencySymbol != null) {
                settings[Keys.CURRENCY_SYMBOL] = currencySymbol
            }
            if (resetHour != null) {
                settings[Keys.RESET_HOUR] = resetHour
            }
        }
    }

    suspend fun updateAnnualSalary(salary: Double) {
        updateConfig(annualSalary = salary)
    }

    suspend fun updateCurrencySymbol(symbol: String) {
        updateConfig(currencySymbol = symbol)
    }
    
    suspend fun updateResetHour(hour: Int) {
        updateConfig(resetHour = hour)
    }
}
