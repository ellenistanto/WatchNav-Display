package com.watchnav.display.data.parser

import java.util.Locale
import kotlin.math.roundToInt

class DistanceParser {

    // Matches numbers with optional decimal (dot or comma) followed by m or km
    // Examples: "250 m", "80m", "1.2 km", "1,2km", "0.5 km"
    private val distanceRegex = Regex(
        """(?:\b|dalam\s+|in\s+)?(\d+(?:[.,]\d+)?)\s*(km|m)\b""",
        RegexOption.IGNORE_CASE
    )

    fun parse(text: String): Int? {
        val normalized = text.lowercase(Locale.ROOT).trim()
        val match = distanceRegex.find(normalized) ?: return null

        val numberString = match.groupValues[1].replace(',', '.')
        val unit = match.groupValues[2].lowercase(Locale.ROOT)

        val value = numberString.toDoubleOrNull() ?: return null

        return when (unit) {
            "km" -> (value * 1000.0).roundToInt()
            "m" -> value.roundToInt()
            else -> null
        }
    }
}
