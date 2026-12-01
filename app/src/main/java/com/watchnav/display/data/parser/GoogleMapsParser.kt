package com.watchnav.display.data.parser

import com.watchnav.display.data.model.DirectionType
import com.watchnav.display.data.model.NavigationInstruction
import com.watchnav.display.util.Constants
import java.util.Locale

class GoogleMapsParser(
    private val directionMapper: DirectionMapper = DirectionMapper(),
    private val distanceParser: DistanceParser = DistanceParser(),
    var language: String = Constants.DEFAULT_LANGUAGE
) {

    // Common prefixes indicating destination street in ID and EN
    private val streetPrefixRegex = Regex(
        """(?:\bmenuju\s+ke\b|\bhead\s+toward\b|\bhead\s+towards\b|\bhead\s+to\b|\bke\b|\bonto\b|\bon\b|\btoward\b|\btowards\b|\bmenuju\b|\barah\b)\s+([^,\n\r]+)""",
        RegexOption.IGNORE_CASE
    )

    fun parse(
        title: String?,
        text: String?,
        subText: String? = null,
        bigText: String? = null
    ): NavigationInstruction? {
        val cleanTitle = title?.trim().orEmpty()
        val cleanText = text?.trim().orEmpty()
        val cleanSubText = subText?.trim().orEmpty()
        val cleanBigText = bigText?.trim().orEmpty()

        val rawFull = listOf(cleanTitle, cleanText, cleanSubText, cleanBigText)
            .filter { it.isNotEmpty() }
            .joinToString("\n")

        if (rawFull.isBlank()) {
            return null
        }

        return parseCombined(cleanTitle, cleanText, cleanSubText, cleanBigText, rawFull)
    }

    fun parseText(combinedText: String): NavigationInstruction? {
        val trimmed = combinedText.trim()
        if (trimmed.isEmpty()) return null

        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val title = lines.getOrNull(0) ?: ""
        val text = lines.getOrNull(1) ?: ""
        val bigText = if (lines.size > 2) lines.drop(2).joinToString(" ") else ""

        return parseCombined(title, text, "", bigText, trimmed)
    }

    private fun parseCombined(
        title: String,
        text: String,
        subText: String,
        bigText: String,
        rawFull: String
    ): NavigationInstruction {
        // 1. Detect Direction
        // Priority: title -> text -> bigText -> rawFull
        var direction = directionMapper.map(title)
        var sourceTextForDirection = title
        if (direction == DirectionType.UNKNOWN && text.isNotEmpty()) {
            direction = directionMapper.map(text)
            if (direction != DirectionType.UNKNOWN) {
                sourceTextForDirection = text
            }
        }
        if (direction == DirectionType.UNKNOWN && bigText.isNotEmpty()) {
            direction = directionMapper.map(bigText)
            if (direction != DirectionType.UNKNOWN) {
                sourceTextForDirection = bigText
            }
        }

        // Fallback: If direction is unknown but title/text indicates active route (e.g. "Head toward", "Menuju")
        if (direction == DirectionType.UNKNOWN) {
            val lower = rawFull.lowercase(Locale.ROOT)
            if (lower.contains("head") || lower.contains("menuju") || lower.contains("lanjutkan") || lower.contains("continue") || lower.contains("proceed")) {
                direction = DirectionType.STRAIGHT
                sourceTextForDirection = if (title.isNotEmpty()) title else rawFull
            }
        }

        // 2. Detect Distance
        // Priority: text -> title -> subText -> bigText -> rawFull
        val distance = distanceParser.parse(text)
            ?: distanceParser.parse(title)
            ?: distanceParser.parse(subText)
            ?: distanceParser.parse(bigText)
            ?: distanceParser.parse(rawFull)

        // 3. Extract Street Name
        val streetName = extractStreetName(title, text, bigText)

        // 4. Clean Instruction Text formatted in chosen language
        val instructionText = buildInstructionText(direction, sourceTextForDirection, rawFull)

        // 5. Extract Estimated Time of Arrival (ETA)
        val eta = extractEta(subText = subText, bigText = bigText, text = text, title = title)

        // 6. Extract Trip Distance (remaining trip length)
        val tripDistance = extractTripDistance(subText = subText, bigText = bigText, maneuverDistanceMeters = distance)

        return NavigationInstruction(
            direction = direction,
            distanceMeters = distance,
            streetName = streetName,
            instructionText = instructionText,
            rawText = rawFull,
            eta = eta,
            tripDistance = tripDistance,
            timestamp = System.currentTimeMillis()
        )
    }

    fun extractTripDistance(
        subText: String? = null,
        bigText: String? = null,
        maneuverDistanceMeters: Int? = null
    ): String? {
        val distanceRegex = Regex(
            """\b(\d+(?:[.,]\d+)?\s*(?:km|m|mi))\b""",
            RegexOption.IGNORE_CASE
        )

        for (source in listOfNotNull(subText, bigText)) {
            if (source.isBlank()) continue

            val explicitMatch = Regex(
                """\b(?:trip|sisa|remaining|jarak)\s*[:.]?\s*(\d+(?:[.,]\d+)?\s*(?:km|m|mi))\b""",
                RegexOption.IGNORE_CASE
            ).find(source)
            if (explicitMatch != null) {
                return explicitMatch.groupValues[1].trim()
            }

            val isTripSummary = source.contains("·") || source.contains("•") ||
                    source.contains("min", ignoreCase = true) ||
                    source.contains("mnt", ignoreCase = true) ||
                    source.contains("jam", ignoreCase = true) ||
                    source.contains("hr", ignoreCase = true)

            val match = distanceRegex.find(source)
            if (match != null) {
                val candidate = match.groupValues[1].trim()
                if (isTripSummary || maneuverDistanceMeters != null) {
                    return candidate
                }
            }
        }
        return null
    }

    fun extractEta(
        subText: String? = null,
        bigText: String? = null,
        text: String? = null,
        title: String? = null
    ): String? {
        val explicitPrefixRegex = Regex(
            """\b(?:eta|arrive|arriving|sampai|tiba)\s*[:.]?\s*([0-2]?\d[:.][0-5]\d(?:\s*(?:[AaPp][Mm]))?)\b""",
            RegexOption.IGNORE_CASE
        )

        val timeRegex = Regex(
            """\b((?:[01]?\d|2[0-3])[:.][0-5]\d(?:\s*(?:[AaPp][Mm]))?)(?!\s*(?:km|m\b|meter|mi\b|mph|kmh|km/h))""",
            RegexOption.IGNORE_CASE
        )

        for (source in listOfNotNull(subText, bigText, text, title)) {
            if (source.isBlank()) continue

            val explicitMatch = explicitPrefixRegex.find(source)
            if (explicitMatch != null) {
                return cleanEtaCandidate(explicitMatch.groupValues[1])
            }

            val timeMatch = timeRegex.find(source)
            if (timeMatch != null) {
                val candidate = cleanEtaCandidate(timeMatch.groupValues[1])
                if (candidate != null) return candidate
            }
        }

        return null
    }

    private fun cleanEtaCandidate(raw: String): String? {
        val trimmed = raw.trim()
        return if (trimmed.isNotEmpty()) trimmed else null
    }

    private fun extractStreetName(title: String, text: String, bigText: String): String? {
        // Strategy A: Look for explicit prefixes "ke Jl. ...", "toward Main St"
        for (source in listOf(title, text, bigText)) {
            val match = streetPrefixRegex.find(source)
            if (match != null) {
                val candidate = cleanStreetCandidate(match.groupValues[1])
                if (candidate != null) return candidate
            }
        }

        // Strategy B: If text or title starts with street abbreviations like "Jl.", "Jalan", "St", "Ave"
        for (source in listOf(text, title)) {
            val candidate = source.trim()
            if (isLikelyStreetName(candidate)) {
                return cleanStreetCandidate(candidate)
            }
        }

        // Strategy C: Split on dash if text is "250 m - Jl. Slamet Riyadi"
        for (source in listOf(text, title)) {
            if (source.contains("-")) {
                val parts = source.split("-")
                for (part in parts) {
                    val candidate = part.trim()
                    if (isLikelyStreetName(candidate)) {
                        return cleanStreetCandidate(candidate)
                    }
                }
            }
        }

        return null
    }

    private fun isLikelyStreetName(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        val streetIndicators = listOf("jl.", "jalan", "gang", "gg.", "street", "st.", "road", "rd.", "ave", "boulevard", "blvd", "highway", "hwy")
        val isIndicatorMatch = streetIndicators.any { lower.startsWith(it) || lower.contains(" $it") }

        // Must not be an instruction keyword or pure distance
        val isDirection = directionMapper.map(text) != DirectionType.UNKNOWN
        val isPureDistance = distanceParser.parse(text) != null && text.length <= 10

        return isIndicatorMatch && !isDirection && !isPureDistance
    }

    private fun cleanStreetCandidate(raw: String): String? {
        var cleaned = raw.trim()
        cleaned = cleaned.replace(Regex("""^(?:menuju\s+ke|menuju|ke|head\s+toward|head\s+towards|head\s+to|toward|towards|onto|on|arah)\s+""", RegexOption.IGNORE_CASE), "").trim()
        cleaned = cleaned.replace(Regex("""[-•|]+$"""), "").trim()
        cleaned = cleaned.replace(Regex("""(?:\s+dalam\s+|\s+in\s+)?\d+(?:[.,]\d+)?\s*(?:km|m)$""", RegexOption.IGNORE_CASE), "").trim()

        return if (cleaned.length in 3..60) cleaned else null
    }

    fun buildInstructionText(
        direction: DirectionType,
        sourceText: String = "",
        rawFull: String = ""
    ): String {
        return if (language == Constants.LANGUAGE_ID) {
            when (direction) {
                DirectionType.ARRIVAL -> "Anda telah tiba"
                DirectionType.REROUTING -> "Menghitung rute baru..."
                DirectionType.LEFT -> "Belok kiri"
                DirectionType.RIGHT -> "Belok kanan"
                DirectionType.STRAIGHT -> {
                    val lower = sourceText.lowercase(Locale.ROOT)
                    when {
                        lower.contains("starting") || lower.contains("memulai") -> "Memulai navigasi"
                        lower.contains("menuju") || lower.contains("head") -> "Lurus ke rute"
                        else -> "Lurus"
                    }
                }
                DirectionType.SLIGHT_LEFT -> "Ambil kiri"
                DirectionType.SLIGHT_RIGHT -> "Ambil kanan"
                DirectionType.U_TURN -> "Putar balik"
                DirectionType.ROUNDABOUT -> "Bundaran"
                DirectionType.UNKNOWN -> {
                    val firstLine = rawFull.lines().firstOrNull()?.trim().orEmpty()
                    if (firstLine.isNotBlank()) firstLine else "Lurus"
                }
            }
        } else {
            // English default
            when (direction) {
                DirectionType.ARRIVAL -> "You have arrived"
                DirectionType.REROUTING -> "Recalculating route..."
                DirectionType.LEFT -> "Turn left"
                DirectionType.RIGHT -> "Turn right"
                DirectionType.STRAIGHT -> {
                    val lower = sourceText.lowercase(Locale.ROOT)
                    when {
                        lower.contains("starting") || lower.contains("memulai") -> "Starting navigation"
                        lower.contains("head") || lower.contains("toward") -> "Head toward route"
                        else -> "Continue straight"
                    }
                }
                DirectionType.SLIGHT_LEFT -> "Keep left"
                DirectionType.SLIGHT_RIGHT -> "Keep right"
                DirectionType.U_TURN -> "Make a U-turn"
                DirectionType.ROUNDABOUT -> "Roundabout"
                DirectionType.UNKNOWN -> {
                    val firstLine = rawFull.lines().firstOrNull()?.trim().orEmpty()
                    if (firstLine.isNotBlank()) firstLine else "Continue straight"
                }
            }
        }
    }
}
