package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.Exchange
import com.example.data.model.Timeframe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cart3rDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cart3r_settings"
)

data class UserSettings(
    val defaultExchange: Exchange = Exchange.BINANCE,
    val defaultTimeframe: Timeframe = Timeframe.M15,
    val accountBalanceUsd: Double = 10_000.0,
    val defaultRiskPercent: Double = 1.0,
    val useWebSocket: Boolean = true,
    val showRiskBanner: Boolean = true
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val EXCHANGE = stringPreferencesKey("default_exchange")
        val TIMEFRAME = stringPreferencesKey("default_timeframe")
        val BALANCE = doublePreferencesKey("account_balance_usd")
        val RISK_PCT = doublePreferencesKey("default_risk_percent")
        val USE_WS = booleanPreferencesKey("use_websocket")
        val SHOW_RISK_BANNER = booleanPreferencesKey("show_risk_banner")
    }

    val settings: Flow<UserSettings> = context.cart3rDataStore.data.map { prefs ->
        UserSettings(
            defaultExchange = Exchange.fromName(prefs[Keys.EXCHANGE]),
            defaultTimeframe = Timeframe.fromLabel(prefs[Keys.TIMEFRAME]),
            accountBalanceUsd = (prefs[Keys.BALANCE] ?: 10_000.0).coerceIn(10.0, 100_000_000.0),
            defaultRiskPercent = (prefs[Keys.RISK_PCT] ?: 1.0).coerceIn(0.1, 10.0),
            useWebSocket = prefs[Keys.USE_WS] ?: true,
            showRiskBanner = prefs[Keys.SHOW_RISK_BANNER] ?: true
        )
    }

    suspend fun updateExchange(exchange: Exchange) {
        context.cart3rDataStore.edit { it[Keys.EXCHANGE] = exchange.name }
    }

    suspend fun updateTimeframe(timeframe: Timeframe) {
        context.cart3rDataStore.edit { it[Keys.TIMEFRAME] = timeframe.label }
    }

    suspend fun updateAccountBalance(balanceUsd: Double) {
        context.cart3rDataStore.edit { it[Keys.BALANCE] = balanceUsd.coerceIn(10.0, 100_000_000.0) }
    }

    suspend fun updateRiskPercent(riskPercent: Double) {
        context.cart3rDataStore.edit { it[Keys.RISK_PCT] = riskPercent.coerceIn(0.1, 10.0) }
    }

    suspend fun updateUseWebSocket(enabled: Boolean) {
        context.cart3rDataStore.edit { it[Keys.USE_WS] = enabled }
    }
}
