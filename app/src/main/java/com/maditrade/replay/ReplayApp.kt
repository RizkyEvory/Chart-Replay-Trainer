package com.maditrade.replay

import android.app.Application
import com.maditrade.replay.di.AppModule

class ReplayApp : Application() {
    lateinit var container: AppModule
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppModule(this)
    }
}
