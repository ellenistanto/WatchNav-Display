package com.watchnav.display.data.model

import androidx.annotation.DrawableRes
import com.watchnav.display.R

enum class DirectionType(val symbol: String) {
    LEFT("←"),
    RIGHT("→"),
    STRAIGHT("↑"),
    SLIGHT_LEFT("↖"),
    SLIGHT_RIGHT("↗"),
    U_TURN("↶"),
    ROUNDABOUT("⟳"),
    ARRIVAL("✓"),
    REROUTING("🔄"),
    UNKNOWN("•");

    fun isTurnOrChange(): Boolean {
        return this != UNKNOWN
    }

    @DrawableRes
    fun getIconRes(): Int = when (this) {
        LEFT -> R.drawable.ic_nav_turn_left
        RIGHT -> R.drawable.ic_nav_turn_right
        SLIGHT_LEFT -> R.drawable.ic_nav_slight_left
        SLIGHT_RIGHT -> R.drawable.ic_nav_slight_right
        U_TURN -> R.drawable.ic_nav_u_turn
        ROUNDABOUT, REROUTING -> R.drawable.ic_nav_roundabout
        ARRIVAL -> R.drawable.ic_nav_arrival
        STRAIGHT, UNKNOWN -> R.drawable.ic_notification
    }
}

