package com.watchnav.display

import android.app.Application
import com.watchnav.display.platform.notification.WatchNotificationManager
import com.watchnav.display.util.Logger

class WatchNavApp : Application() {

    override fun onCreate() {
        super.onCreate()
        Logger.i("WatchNav Display application started")
        WatchNotificationManager(this).createNotificationChannel()
        com.watchnav.display.platform.system.NotificationAccessChecker.rebindListener(this)
    }
}
