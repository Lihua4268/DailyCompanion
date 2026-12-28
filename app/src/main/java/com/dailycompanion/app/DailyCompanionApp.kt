package com.dailycompanion.app

import android.app.Application
import com.dailycompanion.app.data.local.AppDatabase
import com.dailycompanion.app.data.prefs.AppSettings
import com.dailycompanion.app.scheduler.NotificationHelper
import com.dailycompanion.app.scheduler.WorkAlarmScheduler

class DailyCompanionApp : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var settings: AppSettings
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        settings = AppSettings(this)
        NotificationHelper.createChannels(this)
        WorkAlarmScheduler.syncWorkAlarms(this, settings.state.value)
    }
}
