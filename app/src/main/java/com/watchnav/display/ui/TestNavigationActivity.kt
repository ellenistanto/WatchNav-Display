package com.watchnav.display.ui

import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.watchnav.display.R
import com.watchnav.display.data.model.DirectionType
import com.watchnav.display.data.model.NavigationInstruction
import com.watchnav.display.databinding.ActivityTestNavigationBinding
import com.watchnav.display.domain.NavigationProcessor
import com.watchnav.display.platform.notification.WatchNotificationManager
import com.watchnav.display.util.Constants
import com.google.android.material.button.MaterialButton

class TestNavigationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTestNavigationBinding
    private lateinit var notificationManager: WatchNotificationManager

    private var selectedDirection: DirectionType = DirectionType.LEFT
    private var selectedDistance: Int? = 250
    private var currentStreetName: String = "Jl. Slamet Riyadi"

    private val simulationHandler = Handler(Looper.getMainLooper())
    private var isSimulating = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTestNavigationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        notificationManager = WatchNotificationManager(this)

        setupUI()
        updateInstructionAndPreview()
    }

    override fun onDestroy() {
        super.onDestroy()
        simulationHandler.removeCallbacksAndMessages(null)
    }

    private fun isIndonesian(): Boolean {
        val prefs = getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(Constants.KEY_NOTIFICATION_LANGUAGE, Constants.DEFAULT_LANGUAGE) == Constants.LANGUAGE_ID
    }

    private fun getInstructionText(direction: DirectionType): String {
        val isId = isIndonesian()
        return when (direction) {
            DirectionType.LEFT -> if (isId) "Belok kiri" else "Turn left"
            DirectionType.RIGHT -> if (isId) "Belok kanan" else "Turn right"
            DirectionType.STRAIGHT -> if (isId) "Lurus" else "Continue straight"
            DirectionType.SLIGHT_LEFT -> if (isId) "Agak ke kiri" else "Slight left"
            DirectionType.SLIGHT_RIGHT -> if (isId) "Agak ke kanan" else "Slight right"
            DirectionType.U_TURN -> if (isId) "Putar balik" else "Make a U-turn"
            DirectionType.ROUNDABOUT -> if (isId) "Di bundaran" else "At roundabout"
            DirectionType.ARRIVAL -> if (isId) "Anda telah tiba" else "You have arrived"
            DirectionType.REROUTING -> if (isId) "Menghitung rute baru..." else "Recalculating route..."
            DirectionType.UNKNOWN -> if (isId) "Arah berikutnya" else "Next direction"
        }
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            finish()
        }

        // Direction buttons
        binding.btnDirLeft.setOnClickListener { selectDirection(DirectionType.LEFT) }
        binding.btnDirRight.setOnClickListener { selectDirection(DirectionType.RIGHT) }
        binding.btnDirStraight.setOnClickListener { selectDirection(DirectionType.STRAIGHT) }
        binding.btnDirUturn.setOnClickListener { selectDirection(DirectionType.U_TURN) }
        binding.btnDirRoundabout.setOnClickListener { selectDirection(DirectionType.ROUNDABOUT) }
        binding.btnDirArrival.setOnClickListener { selectDirection(DirectionType.ARRIVAL) }

        // Distance buttons
        binding.btnDist500.setOnClickListener { selectDistance(500) }
        binding.btnDist250.setOnClickListener { selectDistance(250) }
        binding.btnDist100.setOnClickListener { selectDistance(100) }
        binding.btnDist50.setOnClickListener { selectDistance(50) }
        binding.btnDist20.setOnClickListener { selectDistance(20) }

        // Street name input
        binding.etStreetName.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                currentStreetName = s?.toString()?.trim().orEmpty()
                updateInstructionAndPreview()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // Primary: Send Notification
        binding.btnSendTest.setOnClickListener {
            val instruction = buildCurrentInstruction()
            sendNotification(instruction)
        }

        // Secondary: Simulate Route
        binding.btnSimulateRoute.setOnClickListener {
            startRouteSimulation()
        }

        // Secondary: Clear Notification
        binding.btnClearTest.setOnClickListener {
            simulationHandler.removeCallbacksAndMessages(null)
            isSimulating = false
            notificationManager.cancelNavigationNotification()
            NavigationProcessor.instance.clearNotification()
            Toast.makeText(this, R.string.action_clear_notification, Toast.LENGTH_SHORT).show()
        }
    }

    private fun selectDirection(direction: DirectionType) {
        selectedDirection = direction
        if (direction == DirectionType.ARRIVAL) {
            selectedDistance = null
        } else if (selectedDistance == null) {
            selectedDistance = 250
        }
        updateInstructionAndPreview()
    }

    private fun selectDistance(distance: Int) {
        selectedDistance = distance
        if (selectedDirection == DirectionType.ARRIVAL) {
            selectedDirection = DirectionType.LEFT
        }
        updateInstructionAndPreview()
    }

    private fun buildCurrentInstruction(): NavigationInstruction {
        val text = getInstructionText(selectedDirection)
        val distText = if (selectedDistance != null) "$selectedDistance m" else ""
        val street = currentStreetName.ifBlank { null }
        val raw = "$text $distText\n${street.orEmpty()}".trim()
        val nowCal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.MINUTE, 25) }
        val testEta = String.format(java.util.Locale.US, "%02d:%02d", nowCal.get(java.util.Calendar.HOUR_OF_DAY), nowCal.get(java.util.Calendar.MINUTE))

        return NavigationInstruction(
            direction = selectedDirection,
            distanceMeters = selectedDistance,
            streetName = street,
            instructionText = text,
            rawText = raw,
            eta = testEta,
            tripDistance = "12 km"
        )
    }

    private fun updateInstructionAndPreview() {
        val instruction = buildCurrentInstruction()
        updatePreview(instruction)
        highlightSelectedButtons()
    }

    private fun highlightSelectedButtons() {
        val dirButtons = mapOf(
            DirectionType.LEFT to binding.btnDirLeft,
            DirectionType.RIGHT to binding.btnDirRight,
            DirectionType.STRAIGHT to binding.btnDirStraight,
            DirectionType.U_TURN to binding.btnDirUturn,
            DirectionType.ROUNDABOUT to binding.btnDirRoundabout,
            DirectionType.ARRIVAL to binding.btnDirArrival
        )

        val distButtons = mapOf(
            500 to binding.btnDist500,
            250 to binding.btnDist250,
            100 to binding.btnDist100,
            50 to binding.btnDist50,
            20 to binding.btnDist20
        )

        val activeStroke = ContextCompat.getColor(this, R.color.accent_primary)
        val normalStroke = ContextCompat.getColor(this, R.color.border_subtle)
        val activeBg = ContextCompat.getColor(this, R.color.surface_elevated)
        val normalBg = ContextCompat.getColor(this, R.color.surface_dark)

        dirButtons.forEach { (type, btn) ->
            if (type == selectedDirection) {
                btn.strokeColor = ColorStateList.valueOf(activeStroke)
                btn.strokeWidth = 2
                btn.backgroundTintList = ColorStateList.valueOf(activeBg)
            } else {
                btn.strokeColor = ColorStateList.valueOf(normalStroke)
                btn.strokeWidth = 1
                btn.backgroundTintList = ColorStateList.valueOf(normalBg)
            }
        }

        distButtons.forEach { (dist, btn) ->
            if (dist == selectedDistance) {
                btn.strokeColor = ColorStateList.valueOf(activeStroke)
                btn.strokeWidth = 2
                btn.backgroundTintList = ColorStateList.valueOf(activeBg)
            } else {
                btn.strokeColor = ColorStateList.valueOf(normalStroke)
                btn.strokeWidth = 1
                btn.backgroundTintList = ColorStateList.valueOf(normalBg)
            }
        }
    }

    private fun updatePreview(instruction: NavigationInstruction) {
        binding.ivPreviewDirection.setImageResource(instruction.direction.getIconRes())

        val dist = instruction.formatDistance()
        if (dist != null) {
            binding.tvPreviewDistance.text = dist
            binding.tvPreviewDistance.visibility = View.VISIBLE
        } else {
            binding.tvPreviewDistance.visibility = View.GONE
        }

        binding.tvPreviewInstruction.text = instruction.instructionText

        if (!instruction.streetName.isNullOrBlank()) {
            binding.tvPreviewStreet.text = instruction.streetName
            binding.tvPreviewStreet.visibility = View.VISIBLE
        } else {
            binding.tvPreviewStreet.visibility = View.GONE
        }
    }

    private fun sendNotification(instruction: NavigationInstruction) {
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            Toast.makeText(this, R.string.status_action_needed, Toast.LENGTH_LONG).show()
        }

        val prefs = getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        val showStreet = prefs.getBoolean(Constants.KEY_SHOW_STREET_NAME, true)

        NavigationProcessor.instance.process(instruction)
        notificationManager.postOrUpdate(instruction, showStreet)

        Toast.makeText(
            this,
            "${instruction.direction.symbol} ${instruction.instructionText}",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun startRouteSimulation() {
        if (isSimulating) {
            simulationHandler.removeCallbacksAndMessages(null)
            isSimulating = false
            Toast.makeText(this, "Simulation stopped", Toast.LENGTH_SHORT).show()
            return
        }

        isSimulating = true
        Toast.makeText(this, "Starting route simulation…", Toast.LENGTH_SHORT).show()

        val street = currentStreetName.ifBlank { "Jl. Slamet Riyadi" }
        val steps = listOf(
            NavigationInstruction(DirectionType.LEFT, 250, street, getInstructionText(DirectionType.LEFT), "Left 250m"),
            NavigationInstruction(DirectionType.LEFT, 100, street, getInstructionText(DirectionType.LEFT), "Left 100m"),
            NavigationInstruction(DirectionType.LEFT, 50, street, getInstructionText(DirectionType.LEFT), "Left 50m"),
            NavigationInstruction(DirectionType.LEFT, 20, street, getInstructionText(DirectionType.LEFT), "Left 20m"),
            NavigationInstruction(DirectionType.ARRIVAL, null, null, getInstructionText(DirectionType.ARRIVAL), "Arrival")
        )

        steps.forEachIndexed { index, instruction ->
            simulationHandler.postDelayed({
                if (isSimulating) {
                    selectedDirection = instruction.direction
                    selectedDistance = instruction.distanceMeters
                    updateInstructionAndPreview()
                    sendNotification(instruction)

                    if (index == steps.lastIndex) {
                        isSimulating = false
                    }
                }
            }, (index * 1500L))
        }
    }
}
