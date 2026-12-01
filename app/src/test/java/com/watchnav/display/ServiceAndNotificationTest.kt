package com.watchnav.display

import com.watchnav.display.data.model.DirectionType
import com.watchnav.display.data.model.NavigationInstruction
import com.watchnav.display.data.parser.GoogleMapsParser
import com.watchnav.display.domain.NavigationProcessor
import com.watchnav.display.util.Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceAndNotificationTest {

    @Test
    fun testPackageFiltering() {
        val googleMapsPkg = "com.google.android.apps.maps"
        val spotifyPkg = "com.spotify.music"
        val whatsappPkg = "com.whatsapp"

        assertTrue("Google Maps package must be accepted", googleMapsPkg == Constants.GOOGLE_MAPS_PACKAGE)
        assertFalse("Spotify package must be ignored", spotifyPkg == Constants.GOOGLE_MAPS_PACKAGE)
        assertFalse("WhatsApp package must be ignored", whatsappPkg == Constants.GOOGLE_MAPS_PACKAGE)
    }

    @Test
    fun testEmptyNotificationIgnored() {
        val parser = GoogleMapsParser()
        assertNull("Empty title and text must produce null instruction", parser.parse(null, null))
        assertNull("Blank title and text must produce null instruction", parser.parse("", "   "))
    }

    @Test
    fun testMalformedNotificationDoesNotCrash() {
        val parser = GoogleMapsParser()
        // Test various edge cases and malformed strings
        val r1 = parser.parse("!@#$%^&*()", "???", "---", "\u0000\u0001")
        assertNotNull(r1)
        assertEquals(DirectionType.UNKNOWN, r1?.direction)

        val r2 = parser.parseText("\n\n\n   \t\t\n")
        assertNull(r2)
    }

    @Test
    fun testStableNotificationId() {
        assertEquals("Stable notification ID must be 1001", 1001, Constants.NAVIGATION_NOTIFICATION_ID)
    }

    @Test
    fun testCompactNotificationFormatting() {
        val inst = NavigationInstruction(
            direction = DirectionType.LEFT,
            distanceMeters = 250,
            streetName = "Jl. Slamet Riyadi",
            instructionText = "Belok kiri",
            rawText = "Belok kiri 250 m",
            eta = "18:45",
            tripDistance = "12 km"
        )
        val formattedFull = inst.formatCompact(showEta = true, showTripDistance = true)
        assertTrue(formattedFull.contains("← 250 m • Belok kiri"))
        assertTrue(formattedFull.contains("Jl. Slamet Riyadi"))
        assertTrue(formattedFull.contains("ETA 18:45"))
        assertTrue(formattedFull.contains("12\u00A0km"))
        // Verify trip distance is placed on line below ETA
        assertTrue(formattedFull.contains("ETA 18:45\n12\u00A0km"))

        val formattedEtaOnly = inst.formatCompact(showEta = true, showTripDistance = false)
        assertTrue(formattedEtaOnly.contains("ETA 18:45"))
        assertTrue(!formattedEtaOnly.contains("12\u00A0km"))

        val formattedTripOnly = inst.formatCompact(showEta = false, showTripDistance = true)
        assertTrue(!formattedTripOnly.contains("ETA 18:45"))
        assertTrue(formattedTripOnly.contains("12\u00A0km"))

        val formattedBare = inst.formatCompact(showEta = false, showTripDistance = false)
        assertTrue(!formattedBare.contains("ETA 18:45"))
        assertTrue(!formattedBare.contains("12\u00A0km"))
    }

    @Test
    fun testDeduplicationSuppression() {
        val processor = NavigationProcessor(distanceThresholdMeters = 30)

        val inst1 = NavigationInstruction(
            direction = DirectionType.LEFT,
            distanceMeters = 250,
            streetName = "Jl. Slamet Riyadi",
            instructionText = "Belok kiri",
            rawText = "Belok kiri 250 m"
        )
        assertTrue("First instruction should be published", processor.process(inst1))

        // Small tick 240 m (delta = 10 m < 30 m)
        val inst2 = NavigationInstruction(
            direction = DirectionType.LEFT,
            distanceMeters = 240,
            streetName = "Jl. Slamet Riyadi",
            instructionText = "Belok kiri",
            rawText = "Belok kiri 240 m"
        )
        assertFalse("Small distance change should be suppressed to avoid spam", processor.process(inst2))

        // Distance 210m is still > 30m threshold, so it remains suppressed to avoid vibration spam
        val inst3 = NavigationInstruction(
            direction = DirectionType.LEFT,
            distanceMeters = 210,
            streetName = "Jl. Slamet Riyadi",
            instructionText = "Belok kiri",
            rawText = "Belok kiri 210 m"
        )
        assertFalse("Distance above threshold must remain suppressed", processor.process(inst3))

        // Entering alert threshold (<= 30 m) triggers notification
        val inst4 = NavigationInstruction(
            direction = DirectionType.LEFT,
            distanceMeters = 30,
            streetName = "Jl. Slamet Riyadi",
            instructionText = "Belok kiri",
            rawText = "Belok kiri 30 m"
        )
        assertTrue("Entering threshold zone must be published", processor.process(inst4))
    }

    @Test
    fun testAutoClearConstants() {
        assertEquals("auto_clear_seconds", Constants.KEY_AUTO_CLEAR_SECONDS)
        assertEquals(10, Constants.DEFAULT_AUTO_CLEAR_SECONDS)
        assertEquals(50, Constants.DEFAULT_DISTANCE_THRESHOLD_METERS)
    }

    @Test
    fun testNavigationChannelId() {
        assertEquals("bandnav_nav_v3", Constants.CHANNEL_ID_NAVIGATION)
        assertEquals("bandnav_nav_silent_v1", Constants.CHANNEL_ID_NAVIGATION_SILENT)
        assertEquals("bandnav_nav_watch_only_v1", Constants.CHANNEL_ID_NAVIGATION_WATCH_ONLY)
        assertEquals("bandnav_nav_vib_no_popup_v1", Constants.CHANNEL_ID_NAVIGATION_VIB_NO_POPUP)
    }

    @Test
    fun testPhoneVibrationConstants() {
        assertEquals("phone_vibration", Constants.KEY_PHONE_VIBRATION)
        assertFalse(Constants.DEFAULT_PHONE_VIBRATION)
    }

    @Test
    fun testPhonePopupConstants() {
        assertEquals("phone_popup", Constants.KEY_PHONE_POPUP)
        assertFalse(Constants.DEFAULT_PHONE_POPUP)
    }
}
