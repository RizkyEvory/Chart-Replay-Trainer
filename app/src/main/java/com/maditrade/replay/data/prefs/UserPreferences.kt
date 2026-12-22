package com.maditrade.replay.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.replayDataStore by preferencesDataStore(name = "replay_preferences")

data class AppPrefs(
    val disclaimerAccepted: Boolean = false,
    val defaultBalance: Double = 10_000.0,
    val defaultRiskPct: Double = 1.0,
    val showVolume: Boolean = true,
    val lastSymbol: String = "BBCA.JK",
    val lastTimeframe: String = "1d"
)

class UserPreferences(private val context: Context) {

    val prefs: Flow<AppPrefs> = context.replayDataStore.data.map { p ->
        AppPrefs(
            disclaimerAccepted = p[KEY_DISCLAIMER_ACCEPTED] ?: false,
            defaultBalance = p[KEY_DEFAULT_BALANCE] ?: 10_000.0,
            defaultRiskPct = p[KEY_DEFAULT_RISK_PCT] ?: 1.0,
            showVolume = p[KEY_SHOW_VOLUME] ?: true,
            lastSymbol = p[KEY_LAST_SYMBOL] ?: "BBCA.JK",
            lastTimeframe = p[KEY_LAST_TIMEFRAME] ?: "1d"
        )
    }

    suspend fun setDisclaimerAccepted(accepted: Boolean) {
        context.replayDataStore.edit { it[KEY_DISCLAIMER_ACCEPTED] = accepted }
    }

    suspend fun setDefaultBalance(balance: Double) {
        context.replayDataStore.edit { it[KEY_DEFAULT_BALANCE] = balance.coerceAtLeast(100.0) }
    }

    suspend fun setDefaultRiskPct(riskPct: Double) {
        context.replayDataStore.edit { it[KEY_DEFAULT_RISK_PCT] = riskPct.coerceIn(0.1, 10.0) }
    }

    suspend fun setShowVolume(show: Boolean) {
        context.replayDataStore.edit { it[KEY_SHOW_VOLUME] = show }
    }

    suspend fun setLastSelection(symbol: String, timeframe: String) {
        context.replayDataStore.edit {
            it[KEY_LAST_SYMBOL] = symbol
            it[KEY_LAST_TIMEFRAME] = timeframe
        }
    }

    companion object {
        private val KEY_DISCLAIMER_ACCEPTED = booleanPreferencesKey("disclaimer_accepted")
        private val KEY_DEFAULT_BALANCE = doublePreferencesKey("default_balance")
        private val KEY_DEFAULT_RISK_PCT = doublePreferencesKey("default_risk_pct")
        private val KEY_SHOW_VOLUME = booleanPreferencesKey("show_volume")
        private val KEY_LAST_SYMBOL = stringPreferencesKey("last_symbol")
        private val KEY_LAST_TIMEFRAME = stringPreferencesKey("last_tf")
    }
}
