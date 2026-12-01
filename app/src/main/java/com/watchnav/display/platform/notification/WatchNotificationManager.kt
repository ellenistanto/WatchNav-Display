package com.watchnav.display.platform.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.watchnav.display.R
import com.watchnav.display.data.model.DirectionType
import com.watchnav.display.data.model.NavigationInstruction
import com.watchnav.display.ui.MainActivity
import com.watchnav.display.util.Constants
import com.watchnav.display.util.Logger

class WatchNotificationManager(
    private val context: Context
) {

    companion object {
        private val clearHandler = Handler(Looper.getMainLooper())
        private val lock = Any()
        private var pendingClearRunnable: Runnable? = null
        private var pendingPostRunnable: Runnable? = null
    }

    private val notificationManager = NotificationManagerCompat.from(context)

    fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            // Clean up older channels if present
            try {
                manager.deleteNotificationChannel("bandnav_navigation")
                manager.deleteNotificationChannel("bandnav_nav_v2")
            } catch (_: Exception) {}

            // Standard channel with phone vibration & pop-up
            val vibChannel = NotificationChannel(
                Constants.CHANNEL_ID_NAVIGATION,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_desc)
                setShowBadge(true)
                enableVibration(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(vibChannel)

            // Silent channel with pop-up banner, without phone vibration
            val silentChannel = NotificationChannel(
                Constants.CHANNEL_ID_NAVIGATION_SILENT,
                context.getString(R.string.notif_channel_silent_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_silent_desc)
                setShowBadge(true)
                enableVibration(false)
                vibrationPattern = longArrayOf(0)
                setSound(null, null)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(silentChannel)

            // Watch-only channel: No pop-up banner, silent on phone
            val watchOnlyChannel = NotificationChannel(
                Constants.CHANNEL_ID_NAVIGATION_WATCH_ONLY,
                context.getString(R.string.notif_channel_watch_only_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notif_channel_watch_only_desc)
                setShowBadge(false)
                enableVibration(false)
                vibrationPattern = longArrayOf(0)
                setSound(null, null)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(watchOnlyChannel)

            // Vibration without pop-up channel: Vibrate phone, but no pop-up banner
            val vibNoPopupChannel = NotificationChannel(
                Constants.CHANNEL_ID_NAVIGATION_VIB_NO_POPUP,
                context.getString(R.string.notif_channel_vib_no_popup_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_vib_no_popup_desc)
                setShowBadge(false)
                enableVibration(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(vibNoPopupChannel)
        }
    }

    fun postOrUpdate(instruction: NavigationInstruction, showStreetName: Boolean = true) {
        if (!notificationManager.areNotificationsEnabled()) {
            Logger.w("Cannot post notification: notifications disabled for WatchNav Display")
            return
        }

        // Ensure channel exists
        createNotificationChannel()

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        val phoneVibration = prefs.getBoolean(Constants.KEY_PHONE_VIBRATION, Constants.DEFAULT_PHONE_VIBRATION)
        val phonePopup = prefs.getBoolean(Constants.KEY_PHONE_POPUP, Constants.DEFAULT_PHONE_POPUP)

        val channelId = when {
            phonePopup && phoneVibration -> Constants.CHANNEL_ID_NAVIGATION
            phonePopup && !phoneVibration -> Constants.CHANNEL_ID_NAVIGATION_SILENT
            !phonePopup && phoneVibration -> Constants.CHANNEL_ID_NAVIGATION_VIB_NO_POPUP
            else -> Constants.CHANNEL_ID_NAVIGATION_WATCH_ONLY
        }

        val priority = when {
            phonePopup -> NotificationCompat.PRIORITY_HIGH
            phoneVibration -> NotificationCompat.PRIORITY_DEFAULT
            else -> NotificationCompat.PRIORITY_LOW
        }

        val lang = prefs.getString(Constants.KEY_NOTIFICATION_LANGUAGE, Constants.DEFAULT_LANGUAGE)
            ?: Constants.DEFAULT_LANGUAGE
        val isId = lang == Constants.LANGUAGE_ID
        val showEta = prefs.getBoolean(Constants.KEY_SHOW_ETA, Constants.DEFAULT_SHOW_ETA)
        val showTripDistance = prefs.getBoolean(Constants.KEY_SHOW_TRIP_DISTANCE, Constants.DEFAULT_SHOW_TRIP_DISTANCE)

        val title = formatTitle(instruction)
        val body = formatBody(instruction, showStreetName, showEta, showTripDistance, isId)

        val iconRes = getDirectionIconRes(instruction.direction)

        // NOTE: setOngoing MUST be false because wearable companion apps
        // explicitly filter out FLAG_ONGOING_EVENT notifications to prevent persistent task spam.
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(iconRes)
            .setColor(ContextCompat.getColor(context, R.color.bg_dark))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(body)
            )
            .setPriority(priority)
            .setOngoing(false)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(pendingIntent)

        if (!phoneVibration) {
            builder.setVibrate(longArrayOf(0))
            builder.setSound(null)
        }

        synchronized(lock) {
            // Cancel any pending delayed post
            pendingPostRunnable?.let { clearHandler.removeCallbacks(it) }
            pendingPostRunnable = null

            // Cancel any pending auto-clear
            pendingClearRunnable?.let { clearHandler.removeCallbacks(it) }
            pendingClearRunnable = null

            // 1. Immediately cancel existing notification so wearable companion apps
            // receive onNotificationRemoved and remove the old message from the smartwatch screen and inbox.
            try {
                notificationManager.cancel(Constants.NAVIGATION_NOTIFICATION_ID)
                Logger.d("Previous notification cancelled before posting new update")
            } catch (e: Exception) {
                Logger.e("Failed to cancel previous notification", e)
            }

            // 2. Post new notification after 100ms transition delay so companion app finishes
            // processing the removal command over Bluetooth before receiving the new message.
            val postRunnable = Runnable {
                try {
                    notificationManager.notify(Constants.NAVIGATION_NOTIFICATION_ID, builder.build())
                    Logger.d("Notification posted: $title | $body")
                    scheduleAutoClear()
                } catch (e: SecurityException) {
                    Logger.e("SecurityException when posting notification", e)
                } catch (e: Exception) {
                    Logger.e("Failed to post notification", e)
                } finally {
                    synchronized(lock) {
                        pendingPostRunnable = null
                    }
                }
            }
            pendingPostRunnable = postRunnable
            clearHandler.postDelayed(postRunnable, 100L)
        }
    }

    private fun scheduleAutoClear() {
        val prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        val autoClearSeconds = prefs.getInt(
            Constants.KEY_AUTO_CLEAR_SECONDS,
            Constants.DEFAULT_AUTO_CLEAR_SECONDS
        )

        synchronized(lock) {
            pendingClearRunnable?.let { clearHandler.removeCallbacks(it) }
            pendingClearRunnable = null

            if (autoClearSeconds > 0) {
                val runnable = Runnable {
                    cancelNavigationNotification()
                    Logger.d("Notification auto-cleared after $autoClearSeconds s")
                }
                pendingClearRunnable = runnable
                clearHandler.postDelayed(runnable, autoClearSeconds * 1000L)
            }
        }
    }

    fun cancelNavigationNotification() {
        synchronized(lock) {
            pendingPostRunnable?.let { clearHandler.removeCallbacks(it) }
            pendingPostRunnable = null

            pendingClearRunnable?.let { clearHandler.removeCallbacks(it) }
            pendingClearRunnable = null
        }
        try {
            notificationManager.cancel(Constants.NAVIGATION_NOTIFICATION_ID)
            Logger.d("Navigation notification cancelled")
        } catch (e: Exception) {
            Logger.e("Failed to cancel notification", e)
        }
    }

    private fun formatTitle(instruction: NavigationInstruction): String {
        val symbol = instruction.direction.symbol
        val distance = instruction.formatDistance()
        val text = instruction.instructionText

        return when {
            distance != null && text.isNotBlank() -> "$symbol $distance • $text"
            distance != null -> "$symbol $distance"
            text.isNotBlank() -> "$symbol $text"
            else -> symbol
        }
    }

    private fun formatBody(
        instruction: NavigationInstruction,
        showStreetName: Boolean,
        showEta: Boolean,
        showTripDistance: Boolean,
        isId: Boolean
    ): String {
        val street = instruction.streetName
        val baseText = if (showStreetName && !street.isNullOrBlank()) {
            street
        } else {
            when (instruction.direction) {
                DirectionType.ARRIVAL -> if (isId) "Telah sampai di tujuan" else "Destination reached"
                DirectionType.REROUTING -> if (isId) "Mencari jalur alternatif" else "Finding alternative route"
                DirectionType.STRAIGHT -> if (isId) "Ikuti petunjuk rute" else "Follow the route"
                DirectionType.LEFT, DirectionType.SLIGHT_LEFT -> if (isId) "Belok kiri di depan" else "Turn left ahead"
                DirectionType.RIGHT, DirectionType.SLIGHT_RIGHT -> if (isId) "Belok kanan di depan" else "Turn right ahead"
                DirectionType.U_TURN -> if (isId) "Putar balik di depan" else "Make a U-turn ahead"
                DirectionType.ROUNDABOUT -> if (isId) "Masuk ke bundaran" else "Enter roundabout"
                DirectionType.UNKNOWN -> {
                    if (instruction.instructionText.isNotBlank()) {
                        instruction.instructionText
                    } else {
                        if (isId) "Ikuti petunjuk rute" else "Follow the route"
                    }
                }
            }
        }

        val lines = mutableListOf<String>()
        if (baseText.isNotBlank()) {
            lines.add(baseText)
        }

        if (showEta && !instruction.eta.isNullOrBlank()) {
            lines.add("ETA ${instruction.eta}")
        }

        val tripDistance = instruction.tripDistance
        if (showTripDistance && !tripDistance.isNullOrBlank()) {
            lines.add(tripDistance.replace(" ", "\u00A0"))
        }

        return lines.joinToString("\n")
    }

    @DrawableRes
    private fun getDirectionIconRes(direction: DirectionType): Int {
        return direction.getIconRes()
    }
}
