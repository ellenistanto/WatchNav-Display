package com.watchnav.display.util

object Constants {
    const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"

    const val CHANNEL_ID_NAVIGATION = "bandnav_nav_v3"
    const val CHANNEL_ID_NAVIGATION_SILENT = "bandnav_nav_silent_v1"
    const val CHANNEL_ID_NAVIGATION_WATCH_ONLY = "bandnav_nav_watch_only_v1"
    const val CHANNEL_ID_NAVIGATION_VIB_NO_POPUP = "bandnav_nav_vib_no_popup_v1"
    const val NAVIGATION_NOTIFICATION_ID = 1001

    const val DEFAULT_DISTANCE_THRESHOLD_METERS = 50

    const val PREFS_NAME = "bandnav_settings"
    const val KEY_GOOGLE_MAPS_ENABLED = "google_maps_enabled"
    const val KEY_SHOW_STREET_NAME = "show_street_name"
    const val KEY_SHOW_ETA = "show_eta"
    const val DEFAULT_SHOW_ETA = true
    const val KEY_SHOW_TRIP_DISTANCE = "show_trip_distance"
    const val DEFAULT_SHOW_TRIP_DISTANCE = true
    const val KEY_DISTANCE_THRESHOLD = "distance_threshold"
    const val KEY_NOTIFICATION_LANGUAGE = "notification_language"
    const val KEY_AUTO_CLEAR_SECONDS = "auto_clear_seconds"
    const val DEFAULT_AUTO_CLEAR_SECONDS = 10
    const val KEY_PHONE_VIBRATION = "phone_vibration"
    const val DEFAULT_PHONE_VIBRATION = false
    const val KEY_PHONE_POPUP = "phone_popup"
    const val DEFAULT_PHONE_POPUP = false
    const val KEY_COMPANION_TIP_SHOWN = "companion_tip_shown"

    const val LANGUAGE_EN = "en"
    const val LANGUAGE_ID = "id"
    const val DEFAULT_LANGUAGE = LANGUAGE_EN
}
