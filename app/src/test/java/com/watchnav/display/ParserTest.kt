package com.watchnav.display

import com.watchnav.display.data.model.DirectionType
import com.watchnav.display.data.parser.DirectionMapper
import com.watchnav.display.data.parser.DistanceParser
import com.watchnav.display.data.parser.GoogleMapsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ParserTest {

    private lateinit var directionMapper: DirectionMapper
    private lateinit var distanceParser: DistanceParser
    private lateinit var googleMapsParser: GoogleMapsParser

    @Before
    fun setUp() {
        directionMapper = DirectionMapper()
        distanceParser = DistanceParser()
        googleMapsParser = GoogleMapsParser(directionMapper, distanceParser)
    }

    @Test
    fun testRequiredDirectionAndDistanceMappings() {
        // "Belok kiri dalam 250 m" -> LEFT, 250
        val r1 = googleMapsParser.parseText("Belok kiri dalam 250 m")
        assertNotNull(r1)
        assertEquals(DirectionType.LEFT, r1?.direction)
        assertEquals(250, r1?.distanceMeters)

        // "Belok kanan dalam 80 m" -> RIGHT, 80
        val r2 = googleMapsParser.parseText("Belok kanan dalam 80 m")
        assertNotNull(r2)
        assertEquals(DirectionType.RIGHT, r2?.direction)
        assertEquals(80, r2?.distanceMeters)

        // "1,2 km" -> 1200
        val d1 = distanceParser.parse("1,2 km")
        assertEquals(1200, d1)

        // "Continue straight 500 m" -> STRAIGHT, 500
        val r3 = googleMapsParser.parseText("Continue straight 500 m")
        assertNotNull(r3)
        assertEquals(DirectionType.STRAIGHT, r3?.direction)
        assertEquals(500, r3?.distanceMeters)

        // "Putar balik dalam 100 m" -> U_TURN, 100
        val r4 = googleMapsParser.parseText("Putar balik dalam 100 m")
        assertNotNull(r4)
        assertEquals(DirectionType.U_TURN, r4?.direction)
        assertEquals(100, r4?.distanceMeters)

        // "Anda telah tiba" -> ARRIVAL
        val r5 = googleMapsParser.parseText("Anda telah tiba")
        assertNotNull(r5)
        assertEquals(DirectionType.ARRIVAL, r5?.direction)
    }

    @Test
    fun testLanguageInstructionOutput() {
        // Default English
        val parserEn = GoogleMapsParser(directionMapper, distanceParser, language = "en")
        val rEn = parserEn.parseText("Belok kiri dalam 250 m")
        assertEquals("Turn left", rEn?.instructionText)

        val rArrivalEn = parserEn.parseText("You have arrived")
        assertEquals("You have arrived", rArrivalEn?.instructionText)

        // Indonesian setting
        val parserId = GoogleMapsParser(directionMapper, distanceParser, language = "id")
        val rId = parserId.parseText("Turn left 250 m")
        assertEquals("Belok kiri", rId?.instructionText)

        val rArrivalId = parserId.parseText("Anda telah tiba")
        assertEquals("Anda telah tiba", rArrivalId?.instructionText)
    }

    @Test
    fun testIndonesianPhrases() {
        assertEquals(DirectionType.LEFT, directionMapper.map("belok kiri"))
        assertEquals(DirectionType.RIGHT, directionMapper.map("belok kanan"))
        assertEquals(DirectionType.STRAIGHT, directionMapper.map("lurus"))
        assertEquals(DirectionType.STRAIGHT, directionMapper.map("tetap lurus"))
        assertEquals(DirectionType.SLIGHT_LEFT, directionMapper.map("ambil kiri"))
        assertEquals(DirectionType.SLIGHT_RIGHT, directionMapper.map("ambil kanan"))
        assertEquals(DirectionType.U_TURN, directionMapper.map("putar balik"))
        assertEquals(DirectionType.ROUNDABOUT, directionMapper.map("bundaran"))
        assertEquals(DirectionType.ARRIVAL, directionMapper.map("anda telah tiba"))
    }

    @Test
    fun testEnglishPhrases() {
        assertEquals(DirectionType.LEFT, directionMapper.map("turn left"))
        assertEquals(DirectionType.RIGHT, directionMapper.map("turn right"))
        assertEquals(DirectionType.STRAIGHT, directionMapper.map("straight"))
        assertEquals(DirectionType.STRAIGHT, directionMapper.map("continue straight"))
        assertEquals(DirectionType.SLIGHT_LEFT, directionMapper.map("keep left"))
        assertEquals(DirectionType.SLIGHT_RIGHT, directionMapper.map("keep right"))
        assertEquals(DirectionType.U_TURN, directionMapper.map("u-turn"))
        assertEquals(DirectionType.ROUNDABOUT, directionMapper.map("roundabout"))
        assertEquals(DirectionType.ARRIVAL, directionMapper.map("you have arrived"))
    }

    @Test
    fun testDistanceVariations() {
        assertEquals(80, distanceParser.parse("80 m"))
        assertEquals(250, distanceParser.parse("250 m"))
        assertEquals(1000, distanceParser.parse("1 km"))
        assertEquals(1200, distanceParser.parse("1.2 km"))
        assertEquals(1200, distanceParser.parse("1,2 km"))
        assertEquals(500, distanceParser.parse("500m"))
        assertEquals(2500, distanceParser.parse("2.5km"))
    }

    @Test
    fun testCapitalizationAndWhitespace() {
        val r1 = googleMapsParser.parseText("   BELOK   KIRI   DALAM   250   M   ")
        assertNotNull(r1)
        assertEquals(DirectionType.LEFT, r1?.direction)
        assertEquals(250, r1?.distanceMeters)

        val r2 = googleMapsParser.parse("TURN RIGHT", "  1,2 KM  ")
        assertNotNull(r2)
        assertEquals(DirectionType.RIGHT, r2?.direction)
        assertEquals(1200, r2?.distanceMeters)
    }

    @Test
    fun testMissingStreetName() {
        val r = googleMapsParser.parse("Belok kiri", "250 m")
        assertNotNull(r)
        assertEquals(DirectionType.LEFT, r?.direction)
        assertEquals(250, r?.distanceMeters)
        assertNull(r?.streetName)
    }

    @Test
    fun testWithStreetName() {
        val r = googleMapsParser.parse(
            title = "Belok kiri ke Jl. Slamet Riyadi",
            text = "250 m"
        )
        assertNotNull(r)
        assertEquals(DirectionType.LEFT, r?.direction)
        assertEquals(250, r?.distanceMeters)
        assertEquals("Jl. Slamet Riyadi", r?.streetName)
    }

    @Test
    fun testMissingDistance() {
        val r = googleMapsParser.parse("Lurus", "Jl. Sudirman")
        assertNotNull(r)
        assertEquals(DirectionType.STRAIGHT, r?.direction)
        assertNull(r?.distanceMeters)
        assertEquals("Jl. Sudirman", r?.streetName)
    }

    @Test
    fun testUnsupportedText() {
        val r = googleMapsParser.parseText("Makan siang di restoran terdekat")
        assertNotNull(r)
        assertEquals(DirectionType.UNKNOWN, r?.direction)
        assertNull(r?.distanceMeters)
    }

    @Test
    fun testHeadToward() {
        val r = googleMapsParser.parse(
            title = "Head toward Jl. Kanoman",
            text = null,
            subText = "Arrive 02:32"
        )
        assertNotNull(r)
        assertEquals(DirectionType.STRAIGHT, r?.direction)
        assertEquals("Jl. Kanoman", r?.streetName)
        assertEquals("02:32", r?.eta)
    }

    @Test
    fun testMenujuKe() {
        val r = googleMapsParser.parse(
            title = "Menuju ke Jl. Slamet Riyadi",
            text = null
        )
        assertNotNull(r)
        assertEquals(DirectionType.STRAIGHT, r?.direction)
        assertEquals("Jl. Slamet Riyadi", r?.streetName)
        assertNull(r?.eta)
    }

    @Test
    fun testDistanceInSubText() {
        val r = googleMapsParser.parse(
            title = "Head toward Jl. Kanoman",
            text = null,
            subText = "250 m • Arrive 02:32"
        )
        assertNotNull(r)
        assertEquals(DirectionType.STRAIGHT, r?.direction)
        assertEquals(250, r?.distanceMeters)
        assertEquals("Jl. Kanoman", r?.streetName)
        assertEquals("02:32", r?.eta)
    }

    @Test
    fun testEtaExtraction() {
        // Standard Google Maps subText with duration and distance
        val r1 = googleMapsParser.parse(
            title = "Turn left",
            text = "250 m",
            subText = "18:45 · 25 min · 12 km"
        )
        assertEquals("18:45", r1?.eta)
        assertEquals("12 km", r1?.tripDistance)

        // 12-hour AM/PM format
        val r2 = googleMapsParser.parse(
            title = "Turn right",
            text = "100 m",
            subText = "6:45 PM · 15 min"
        )
        assertEquals("6:45 PM", r2?.eta)
        assertNull(r2?.tripDistance)

        // Indonesian dot time format
        val r3 = googleMapsParser.parse(
            title = "Belok kiri",
            text = "250 m",
            subText = "18.45 · 25 mnt"
        )
        assertEquals("18.45", r3?.eta)

        // Explicit Sampai prefix
        val r4 = googleMapsParser.parse(
            title = "Lurus",
            text = "Jl. Sudirman",
            subText = "Sampai 17.30"
        )
        assertEquals("17.30", r4?.eta)

        // No ETA available
        val r5 = googleMapsParser.parse(
            title = "Turn left",
            text = "250 m"
        )
        assertNull(r5?.eta)
        assertNull(r5?.tripDistance)
    }

    @Test
    fun testTripDistanceExtraction() {
        val r1 = googleMapsParser.parse(
            title = "Turn left",
            text = "250 m",
            subText = "18:45 · 25 min · 12,5 km"
        )
        assertEquals("12,5 km", r1?.tripDistance)

        val r2 = googleMapsParser.parse(
            title = "Continue straight",
            text = "500 m",
            subText = "Trip: 850 m"
        )
        assertEquals("850 m", r2?.tripDistance)

        val r3 = googleMapsParser.parse(
            title = "Keep right",
            text = "1 km",
            subText = "6:45 PM · 15 min · 14 mi"
        )
        assertEquals("14 mi", r3?.tripDistance)
    }

    @Test
    fun testStartingNavigation() {
        val parserEn = GoogleMapsParser(directionMapper, distanceParser, language = "en")
        val rEn = parserEn.parse("Starting navigation", null)
        assertNotNull(rEn)
        assertEquals(DirectionType.STRAIGHT, rEn?.direction)
        assertEquals("Starting navigation", rEn?.instructionText)

        val parserId = GoogleMapsParser(directionMapper, distanceParser, language = "id")
        val rId = parserId.parse("Memulai navigasi", null)
        assertNotNull(rId)
        assertEquals(DirectionType.STRAIGHT, rId?.direction)
        assertEquals("Memulai navigasi", rId?.instructionText)
    }

    @Test
    fun testReroutingDetection() {
        val parserId = GoogleMapsParser(directionMapper, distanceParser, language = "id")
        val rId1 = parserId.parse("Menghitung rute baru...", null)
        assertNotNull(rId1)
        assertEquals(DirectionType.REROUTING, rId1?.direction)
        assertEquals("Menghitung rute baru...", rId1?.instructionText)

        val rId2 = parserId.parse("Google Maps", "Mencari rute alternatif...")
        assertNotNull(rId2)
        assertEquals(DirectionType.REROUTING, rId2?.direction)

        val parserEn = GoogleMapsParser(directionMapper, distanceParser, language = "en")
        val rEn = parserEn.parse("Rerouting...", null)
        assertNotNull(rEn)
        assertEquals(DirectionType.REROUTING, rEn?.direction)
        assertEquals("Recalculating route...", rEn?.instructionText)
    }

    @Test
    fun testMalformedNotificationExtras() {
        assertNull(googleMapsParser.parse(null, null, null, null))
        assertNull(googleMapsParser.parse("", "   ", null, ""))
        assertNull(googleMapsParser.parseText(""))
    }
}
