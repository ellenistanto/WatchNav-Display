package com.watchnav.display.domain

import com.watchnav.display.data.model.DirectionType
import com.watchnav.display.data.model.NavigationInstruction
import com.watchnav.display.platform.notification.WatchNotificationManager
import com.watchnav.display.util.Constants
import com.watchnav.display.util.Logger
import kotlin.math.abs

class NavigationProcessor(
    private val notificationManager: WatchNotificationManager? = null,
    var distanceThresholdMeters: Int = Constants.DEFAULT_DISTANCE_THRESHOLD_METERS,
    var showStreetName: Boolean = true,
    var showEta: Boolean = true,
    var showTripDistance: Boolean = true
) {

    companion object {
        val instance by lazy { NavigationProcessor() }
    }

    var lastInstruction: NavigationInstruction? = null
        private set

    var lastEventTimestamp: Long = 0L
        private set

    var lastParserStatus: String = "Idle"
        private set

    var isListenerConnected: Boolean = false

    private val listeners = mutableListOf<(NavigationInstruction) -> Unit>()

    fun addListener(listener: (NavigationInstruction) -> Unit) {
        synchronized(listeners) {
            listeners.add(listener)
        }
    }

    fun removeListener(listener: (NavigationInstruction) -> Unit) {
        synchronized(listeners) {
            listeners.remove(listener)
        }
    }

    /**
     * Processes a new incoming navigation instruction.
     * Returns true if published, false if suppressed by deduplication or unrecognized.
     */
    fun process(newInstruction: NavigationInstruction): Boolean {
        lastEventTimestamp = System.currentTimeMillis()

        if (newInstruction.direction == DirectionType.UNKNOWN && newInstruction.distanceMeters == null) {
            if (newInstruction.instructionText.isBlank() && newInstruction.streetName.isNullOrBlank()) {
                lastParserStatus = "Unrecognized instruction"
                Logger.d("Instruction unrecognized, skipping notification")
                return false
            }
        }

        val previous = lastInstruction
        val shouldPublish = isMateriallyDifferent(previous, newInstruction)

        if (shouldPublish) {
            lastInstruction = newInstruction
            lastParserStatus = "Updated: ${newInstruction.direction} ${newInstruction.distanceMeters ?: 0}m"
            notificationManager?.postOrUpdate(newInstruction, showStreetName)

            synchronized(listeners) {
                for (listener in listeners) {
                    listener(newInstruction)
                }
            }
            return true
        } else {
            val dist = newInstruction.distanceMeters
            lastParserStatus = if (dist != null && dist > distanceThresholdMeters) {
                "Suppressed: ${dist}m > ${distanceThresholdMeters}m alert threshold"
            } else {
                "Suppressed: within deduplication threshold"
            }
            Logger.d("Instruction suppressed: $lastParserStatus")
            return false
        }
    }

    fun isMateriallyDifferent(
        previous: NavigationInstruction?,
        current: NavigationInstruction
    ): Boolean {
        if (previous == null) {
            return true
        }

        // Direction change is always immediately significant
        if (current.direction != previous.direction) {
            return true
        }

        // Street name change is significant
        if (current.streetName != previous.streetName) {
            return true
        }

        // Instruction text change is significant
        if (current.instructionText != previous.instructionText) {
            return true
        }

        // Arrival is always significant
        if (current.direction == DirectionType.ARRIVAL) {
            return true
        }

        // Check distance differences
        val prevDist = previous.distanceMeters
        val currDist = current.distanceMeters

        if (prevDist == null && currDist != null) return true
        if (prevDist != null && currDist == null) return true
        if (prevDist != null && currDist != null) {
            val delta = abs(currDist - prevDist)

            // If currently outside the alert threshold, suppress distance updates to prevent spam
            if (currDist > distanceThresholdMeters) {
                return false
            }

            // Just crossed from outside (> threshold) to inside (<= threshold)
            if (prevDist > distanceThresholdMeters && currDist <= distanceThresholdMeters) {
                return true
            }

            // Inside the alert threshold: continuously update remaining distance in meaningful steps
            val insideThresholdStep = if (distanceThresholdMeters <= 50) 10 else 20
            return delta >= insideThresholdStep
        }

        return false
    }

    fun clearNotification() {
        notificationManager?.cancelNavigationNotification()
        lastParserStatus = "Cleared"
    }
}
