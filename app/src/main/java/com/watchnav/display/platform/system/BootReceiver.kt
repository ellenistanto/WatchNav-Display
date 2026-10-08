package com.watchnav.display.platform.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.watchnav.display.util.Logger

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        Logger.i("BootReceiver received action: $action")

        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            NotificationAccessChecker.rebindListener(context)
            Logger.d("Rebind requested from BootReceiver")
        }
    }
}
