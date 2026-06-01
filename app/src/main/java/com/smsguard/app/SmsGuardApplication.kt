package com.smsguard.app

import android.app.Application
import com.smsguard.core.AppLogger

class SmsGuardApplication : Application() {
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        AppLogger.init(this)
        appContainer = AppContainer(this)
    }
}
