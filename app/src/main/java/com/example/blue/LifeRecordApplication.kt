package com.example.blue

import android.app.Application
import com.example.blue.core.AppContainer
import com.example.blue.core.DefaultAppContainer
import com.example.blue.feature.sleep.AutoSleepRecorder

class LifeRecordApplication : Application() {
    lateinit var container: AppContainer
        private set

    internal val autoSleep by lazy { AutoSleepRecorder(this) { container.sleepRepository } }

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }
}
