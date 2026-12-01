package com.watchnav.display.data.parser

import com.watchnav.display.data.model.DirectionType
import java.util.Locale

class DirectionMapper {

    private data class MappingRule(
        val keywords: List<String>,
        val type: DirectionType
    )

    // Ordered by specificity: slight turns, sharp turns, u-turns, arrival, then straight/heading
    private val rules: List<MappingRule> = listOf(
        // Arrival
        MappingRule(
            listOf(
                "anda telah tiba",
                "anda sudah tiba",
                "telah tiba di tujuan",
                "sudah sampai",
                "telah sampai",
                "tujuan ada di",
                "tujuan di",
                "you have arrived",
                "you've arrived",
                "arrived at destination",
                "destination is on",
                "destination on"
            ),
            DirectionType.ARRIVAL
        ),

        // Rerouting / Recalculating
        MappingRule(
            listOf(
                "menghitung rute baru",
                "menghitung ulang rute",
                "menghitung ulang",
                "menghitung rute",
                "mencari rute baru",
                "mencari rute alternatif",
                "mencari rute",
                "rerouting",
                "re-routing",
                "recalculating route",
                "recalculating",
                "finding route",
                "finding alternative route"
            ),
            DirectionType.REROUTING
        ),

        // U-turn
        MappingRule(
            listOf(
                "putar balik",
                "u-turn",
                "make a u-turn",
                "make a uturn",
                "uturn"
            ),
            DirectionType.U_TURN
        ),

        // Roundabout
        MappingRule(
            listOf(
                "bundaran",
                "di bundaran",
                "roundabout",
                "at the roundabout",
                "rotary",
                "traffic circle"
            ),
            DirectionType.ROUNDABOUT
        ),

        // Slight Left / Keep Left
        MappingRule(
            listOf(
                "belok sedikit ke kiri",
                "ambil jalur kiri",
                "jalur sebelah kiri",
                "ambil kiri",
                "tetap di kiri",
                "jalur kiri",
                "keep left",
                "slight left",
                "bear left",
                "stay left"
            ),
            DirectionType.SLIGHT_LEFT
        ),

        // Slight Right / Keep Right
        MappingRule(
            listOf(
                "belok sedikit ke kanan",
                "ambil jalur kanan",
                "jalur sebelah kanan",
                "ambil kanan",
                "tetap di kanan",
                "jalur kanan",
                "keep right",
                "slight right",
                "bear right",
                "stay right"
            ),
            DirectionType.SLIGHT_RIGHT
        ),

        // Sharp Left
        MappingRule(
            listOf(
                "belok tajam ke kiri",
                "sharp left"
            ),
            DirectionType.LEFT
        ),

        // Sharp Right
        MappingRule(
            listOf(
                "belok tajam ke kanan",
                "sharp right"
            ),
            DirectionType.RIGHT
        ),

        // Left
        MappingRule(
            listOf(
                "belok kiri",
                "turn left",
                "ke kiri",
                "left"
            ),
            DirectionType.LEFT
        ),

        // Right
        MappingRule(
            listOf(
                "belok kanan",
                "turn right",
                "ke kanan",
                "right"
            ),
            DirectionType.RIGHT
        ),

        // Straight / Heading (including initial route instructions like "Head toward", "Menuju ke", "Starting navigation")
        MappingRule(
            listOf(
                "starting navigation",
                "memulai navigasi",
                "navigasi dimulai",
                "navigation started",
                "head toward",
                "head towards",
                "head to",
                "head north",
                "head south",
                "head east",
                "head west",
                "head northeast",
                "head northwest",
                "head southeast",
                "head southwest",
                "head straight",
                "head",
                "menuju ke",
                "menuju",
                "ke arah",
                "arah",
                "ke barat",
                "ke timur",
                "ke utara",
                "ke selatan",
                "lanjutkan ke",
                "lanjutkan di",
                "lanjutkan",
                "continue straight",
                "continue on",
                "continue to",
                "continue",
                "proceed to",
                "proceed onto",
                "proceed",
                "ikuti jalan",
                "tetap di jalan",
                "stay on",
                "tetap lurus",
                "terus lurus",
                "lurus terus",
                "lurus",
                "keep straight",
                "go straight",
                "straight"
            ),
            DirectionType.STRAIGHT
        )
    )

    fun map(text: String): DirectionType {
        val normalized = text.lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")
            .trim()

        if (normalized.isEmpty()) {
            return DirectionType.UNKNOWN
        }

        for (rule in rules) {
            for (keyword in rule.keywords) {
                // Check if keyword matches as word boundary or exact match
                if (containsKeyword(normalized, keyword)) {
                    return rule.type
                }
            }
        }

        return DirectionType.UNKNOWN
    }

    private fun containsKeyword(text: String, keyword: String): Boolean {
        // Direct containment with boundary or space check
        val index = text.indexOf(keyword)
        if (index < 0) return false

        val beforeOk = index == 0 || !text[index - 1].isLetterOrDigit()
        val end = index + keyword.length
        val afterOk = end == text.length || !text[end].isLetterOrDigit()

        return beforeOk && afterOk
    }
}
