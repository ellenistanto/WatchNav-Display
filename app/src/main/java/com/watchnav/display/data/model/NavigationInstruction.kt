package com.watchnav.display.data.model

data class NavigationInstruction(
    val direction: DirectionType,
    val distanceMeters: Int?,
    val streetName: String?,
    val instructionText: String,
    val rawText: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun formatCompact(): String {
        val distStr = formatDistance()
        val dirSymbol = direction.symbol
        val dirAndDist = when {
            distStr != null && instructionText.isNotBlank() -> "$dirSymbol $distStr • $instructionText"
            distStr != null -> "$dirSymbol $distStr"
            instructionText.isNotBlank() -> "$dirSymbol $instructionText"
            else -> dirSymbol
        }

        return if (!streetName.isNullOrBlank()) {
            "$dirAndDist\n$streetName"
        } else {
            dirAndDist
        }
    }

    fun formatDistance(): String? {
        val m = distanceMeters ?: return null
        return if (m >= 1000) {
            val km = m / 1000.0
            if (km % 1.0 == 0.0) {
                "${km.toInt()} km"
            } else {
                String.format(java.util.Locale.US, "%.1f km", km)
            }
        } else {
            "$m m"
        }
    }
}
