package com.watchnav.display

import com.watchnav.display.data.model.DirectionType
import com.watchnav.display.data.model.NavigationInstruction
import com.watchnav.display.domain.NavigationProcessor
import com.watchnav.display.util.Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NavigationProcessorTest {

    private lateinit var processor: NavigationProcessor

    @Before
    fun setUp() {
        processor = NavigationProcessor(
            notificationManager = null,
            distanceThresholdMeters = 50
        )
    }

    @Test
    fun testFirstInstructionIsAlwaysMaterial() {
        val inst = NavigationInstruction(
            direction = DirectionType.LEFT,
            distanceMeters = 250,
            streetName = "Jl. Slamet Riyadi",
            instructionText = "Belok kiri",
            rawText = "Belok kiri 250m"
        )
        assertTrue(processor.isMateriallyDifferent(null, inst))
        assertTrue(processor.process(inst))
        assertEquals(inst, processor.lastInstruction)
    }

    @Test
    fun testDirectionChangeIsAlwaysMaterial() {
        val inst1 = NavigationInstruction(
            direction = DirectionType.LEFT,
            distanceMeters = 250,
            streetName = "Jl. Slamet Riyadi",
            instructionText = "Belok kiri",
            rawText = "Belok kiri 250m"
        )
        processor.process(inst1)

        val inst2 = NavigationInstruction(
            direction = DirectionType.RIGHT,
            distanceMeters = 245,
            streetName = "Jl. Slamet Riyadi",
            instructionText = "Belok kanan",
            rawText = "Belok kanan 245m"
        )
        // Distance delta is only 5m, but direction changed! Initial alert must be sent
        assertTrue(processor.isMateriallyDifferent(inst1, inst2))
        assertTrue(processor.process(inst2))
        assertEquals(DirectionType.RIGHT, processor.lastInstruction?.direction)
    }

    @Test
    fun testDistanceChangeSuppressedWhenFarFromTurn() {
        val inst1 = NavigationInstruction(
            direction = DirectionType.STRAIGHT,
            distanceMeters = 500,
            streetName = "Jl. Sudirman",
            instructionText = "Lurus",
            rawText = "Lurus 500m"
        )
        assertTrue(processor.process(inst1))

        // Distance changes (500m -> 400m) while still far from turn (> 50m threshold)
        val inst2 = NavigationInstruction(
            direction = DirectionType.STRAIGHT,
            distanceMeters = 400,
            streetName = "Jl. Sudirman",
            instructionText = "Lurus",
            rawText = "Lurus 400m"
        )
        assertFalse("Distance above threshold must be suppressed to avoid continuous spam", processor.isMateriallyDifferent(inst1, inst2))
        assertFalse(processor.process(inst2))
        assertEquals(500, processor.lastInstruction?.distanceMeters)
    }

    @Test
    fun testAlertTriggeredWhenEnteringThresholdZoneAndInsideCountdown() {
        val instFar = NavigationInstruction(
            direction = DirectionType.LEFT,
            distanceMeters = 200,
            streetName = "Jl. Sudirman",
            instructionText = "Belok kiri",
            rawText = "Belok kiri 200m"
        )
        assertTrue(processor.process(instFar))

        // Entering threshold zone (200m -> 50m <= 50m threshold)
        val instEntering = NavigationInstruction(
            direction = DirectionType.LEFT,
            distanceMeters = 50,
            streetName = "Jl. Sudirman",
            instructionText = "Belok kiri",
            rawText = "Belok kiri 50m"
        )
        assertTrue("Entering threshold zone must trigger alert", processor.isMateriallyDifferent(instFar, instEntering))
        assertTrue(processor.process(instEntering))
        assertEquals(50, processor.lastInstruction?.distanceMeters)

        // Inside threshold zone: small 3m jitter (50m -> 47m) is suppressed
        val instJitter = NavigationInstruction(
            direction = DirectionType.LEFT,
            distanceMeters = 47,
            streetName = "Jl. Sudirman",
            instructionText = "Belok kiri",
            rawText = "Belok kiri 47m"
        )
        assertFalse("Inside threshold small jitter must be suppressed", processor.process(instJitter))

        // Inside threshold zone: meaningful step (50m -> 35m, delta 15m >= 10m) is published
        val instStep = NavigationInstruction(
            direction = DirectionType.LEFT,
            distanceMeters = 35,
            streetName = "Jl. Sudirman",
            instructionText = "Belok kiri",
            rawText = "Belok kiri 35m"
        )
        assertTrue("Inside threshold step countdown must be published", processor.process(instStep))
        assertEquals(35, processor.lastInstruction?.distanceMeters)
    }

    @Test
    fun testArrivalIsAlwaysMaterial() {
        val inst1 = NavigationInstruction(
            direction = DirectionType.STRAIGHT,
            distanceMeters = 20,
            streetName = "Jl. Sudirman",
            instructionText = "Lurus",
            rawText = "Lurus 20m"
        )
        processor.process(inst1)

        val arrival = NavigationInstruction(
            direction = DirectionType.ARRIVAL,
            distanceMeters = null,
            streetName = null,
            instructionText = "Anda telah tiba",
            rawText = "Anda telah tiba"
        )
        assertTrue(processor.isMateriallyDifferent(inst1, arrival))
        assertTrue(processor.process(arrival))
        assertEquals(DirectionType.ARRIVAL, processor.lastInstruction?.direction)
    }

    @Test
    fun testStreetNameChangeIsMaterial() {
        val inst1 = NavigationInstruction(
            direction = DirectionType.STRAIGHT,
            distanceMeters = 500,
            streetName = "Jl. Sudirman",
            instructionText = "Lurus",
            rawText = "Lurus 500m"
        )
        processor.process(inst1)

        val inst2 = NavigationInstruction(
            direction = DirectionType.STRAIGHT,
            distanceMeters = 500,
            streetName = "Jl. Thamrin",
            instructionText = "Lurus",
            rawText = "Lurus 500m"
        )
        assertTrue(processor.isMateriallyDifferent(inst1, inst2))
        assertTrue(processor.process(inst2))
        assertEquals("Jl. Thamrin", processor.lastInstruction?.streetName)
    }

    @Test
    fun testStableNotificationIdConstant() {
        assertEquals(1001, Constants.NAVIGATION_NOTIFICATION_ID)
    }
}
