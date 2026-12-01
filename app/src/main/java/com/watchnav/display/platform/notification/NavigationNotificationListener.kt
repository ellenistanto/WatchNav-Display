package com.watchnav.display.platform.notification

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.watchnav.display.data.parser.GoogleMapsParser
import com.watchnav.display.domain.NavigationProcessor
import com.watchnav.display.util.Constants
import com.watchnav.display.util.Logger

class NavigationNotificationListener : NotificationListenerService() {

    private val parser = GoogleMapsParser()
    private lateinit var notificationManager: WatchNotificationManager

    private val debounceHandler = Handler(Looper.getMainLooper())
    private var pendingDebounceRunnable: Runnable? = null
    private var lastProcessedPostTime: Long = 0L
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        notificationManager = WatchNotificationManager(this)
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WatchNav:NotificationWakeLock")?.apply {
            setReferenceCounted(false)
        }
        Logger.i("NavigationNotificationListener created")
    }

    override fun onDestroy() {
        super.onDestroy()
        pendingDebounceRunnable?.let { debounceHandler.removeCallbacks(it) }
        pendingDebounceRunnable = null
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {}
        Logger.i("NavigationNotificationListener destroyed")
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        NavigationProcessor.instance.isListenerConnected = true
        Logger.i("NavigationNotificationListener connected")

        // Immediately check if Google Maps is already navigating (take only the single latest notification)
        try {
            val active = activeNotifications
            if (active != null) {
                val latestMapsSbn = active
                    .filter { it.packageName == Constants.GOOGLE_MAPS_PACKAGE }
                    .maxByOrNull { it.postTime }

                if (latestMapsSbn != null) {
                    Logger.d("Found existing Google Maps notification on listener connected")
                    lastProcessedPostTime = latestMapsSbn.postTime
                    processGoogleMapsNotification(latestMapsSbn)
                }
            }
        } catch (e: Exception) {
            Logger.e("Error checking active notifications on connect", e)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NavigationProcessor.instance.isListenerConnected = false
        Logger.i("NavigationNotificationListener disconnected, attempting rebind")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                requestRebind(ComponentName(this, NavigationNotificationListener::class.java))
            } catch (e: Exception) {
                Logger.e("Failed to request rebind on disconnect", e)
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return

        // Centralized package filtering: strictly ignore non-Google Maps
        if (sbn.packageName != Constants.GOOGLE_MAPS_PACKAGE) {
            return
        }

        // Drop stale notifications if older than our last processed notification
        if (sbn.postTime < lastProcessedPostTime) {
            Logger.d("Dropping stale notification: postTime ${sbn.postTime} < $lastProcessedPostTime")
            return
        }

        // Acquire WakeLock for up to 5 seconds to ensure CPU doesn't sleep while processing or forwarding via Bluetooth
        try {
            wakeLock?.acquire(5000L)
        } catch (e: Exception) {
            Logger.w("Failed to acquire wakeLock: ${e.message}")
        }

        // Debounce incoming notifications by 350ms to collapse bursts (e.g. upon phone wake-up) into the single latest update
        pendingDebounceRunnable?.let { debounceHandler.removeCallbacks(it) }
        val runnable = Runnable {
            lastProcessedPostTime = sbn.postTime
            processGoogleMapsNotification(sbn)
            pendingDebounceRunnable = null
        }
        pendingDebounceRunnable = runnable
        debounceHandler.postDelayed(runnable, 350L)
    }

    private fun processGoogleMapsNotification(sbn: StatusBarNotification) {
        val prefs = getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        val isMapsEnabled = prefs.getBoolean(Constants.KEY_GOOGLE_MAPS_ENABLED, true)
        if (!isMapsEnabled) {
            return
        }

        try {
            val notification = sbn.notification ?: return
            val extras = notification.extras ?: return

            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                ?: extras.getCharSequence("android.title.big")?.toString()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
            val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()

            val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            val combinedLines = textLines?.joinToString(" ") { it.toString() }

            val effectiveBigText = when {
                !bigText.isNullOrBlank() -> bigText
                !combinedLines.isNullOrBlank() -> combinedLines
                else -> null
            }

            Logger.d("Google Maps notification: id=${sbn.id}, category=${notification.category}, title='$title', text='$text', subText='$subText'")

            val language = prefs.getString(Constants.KEY_NOTIFICATION_LANGUAGE, Constants.DEFAULT_LANGUAGE)
                ?: Constants.DEFAULT_LANGUAGE
            parser.language = language

            val instruction = parser.parse(
                title = title,
                text = text,
                subText = subText,
                bigText = effectiveBigText
            )

            if (instruction != null) {
                val processor = NavigationProcessor.instance
                // Sync user preferences with processor
                processor.distanceThresholdMeters = prefs.getInt(
                    Constants.KEY_DISTANCE_THRESHOLD,
                    Constants.DEFAULT_DISTANCE_THRESHOLD_METERS
                )
                processor.showStreetName = prefs.getBoolean(
                    Constants.KEY_SHOW_STREET_NAME,
                    true
                )
                processor.showEta = prefs.getBoolean(
                    Constants.KEY_SHOW_ETA,
                    true
                )
                processor.showTripDistance = prefs.getBoolean(
                    Constants.KEY_SHOW_TRIP_DISTANCE,
                    true
                )

                val published = processor.process(instruction)
                if (published) {
                    Logger.d("Instruction published: ${instruction.direction.symbol} ${instruction.formatDistance()} - ${instruction.instructionText}")
                    notificationManager.postOrUpdate(instruction, processor.showStreetName)
                } else {
                    Logger.d("Instruction not published: ${processor.lastParserStatus}")
                }
            } else {
                Logger.d("Parser returned null for Google Maps notification")
            }
        } catch (t: Throwable) {
            // Never crash on malformed notifications
            Logger.e("Error processing Google Maps notification", t)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return

        if (sbn.packageName == Constants.GOOGLE_MAPS_PACKAGE) {
            Logger.d("Google Maps notification removed: id=${sbn.id}, category=${sbn.notification?.category}")
            // Cancel any pending debounce
            pendingDebounceRunnable?.let { debounceHandler.removeCallbacks(it) }
            pendingDebounceRunnable = null

            // Only cancel if this was the navigation notification (id == 1 or category == navigation)
            if (sbn.id == 1 || sbn.notification?.category == Notification.CATEGORY_NAVIGATION) {
                lastProcessedPostTime = 0L
                notificationManager.cancelNavigationNotification()
                NavigationProcessor.instance.clearNotification()
            }
        }
    }
}
