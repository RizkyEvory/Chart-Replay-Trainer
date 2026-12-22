package com.maditrade.replay.di

import android.content.Context
import com.maditrade.replay.data.db.ReplayDatabase
import com.maditrade.replay.data.keys.KeyVault
import com.maditrade.replay.data.prefs.UserPreferences
import com.maditrade.replay.data.provider.BinanceProvider
import com.maditrade.replay.data.provider.Lq45AssetProvider
import com.maditrade.replay.data.provider.TwelveDataProvider
import com.maditrade.replay.data.provider.YahooProvider
import com.maditrade.replay.data.repo.ReplayRepository

class AppModule(context: Context) {
    private val appContext = context.applicationContext

    val database: ReplayDatabase = ReplayDatabase.getInstance(appContext)
    val keyVault: KeyVault = KeyVault(appContext)
    val preferences: UserPreferences = UserPreferences(appContext)

    private val binanceProvider = BinanceProvider()
    private val yahooProvider = YahooProvider()
    private val twelveDataProvider = TwelveDataProvider(keyVault)
    private val lq45AssetProvider = Lq45AssetProvider(appContext)

    val repository: ReplayRepository = ReplayRepository(
        dao = database.replayDao(),
        binanceProvider = binanceProvider,
        yahooProvider = yahooProvider,
        twelveDataProvider = twelveDataProvider,
        lq45AssetProvider = lq45AssetProvider
    )
}
