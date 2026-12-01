package com.watchnav.display.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.watchnav.display.R
import com.watchnav.display.data.model.DirectionType
import com.watchnav.display.data.model.NavigationInstruction
import com.watchnav.display.databinding.ActivityMainBinding
import com.watchnav.display.domain.NavigationProcessor
import com.watchnav.display.platform.notification.WatchNotificationManager
import com.watchnav.display.platform.system.BatteryOptimizationHelper
import com.watchnav.display.platform.system.NotificationAccessChecker
import com.watchnav.display.util.Constants
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var notificationManager: WatchNotificationManager
    private lateinit var prefs: SharedPreferences

    private val thresholdPresetOptions = intArrayOf(30, 50, 100, 200)
    private val autoClearPresetSeconds = intArrayOf(5, 10, 15, 30, 0)

    private val navListener: (NavigationInstruction) -> Unit = {
        runOnUiThread {
            updateStatus()
        }
    }

    private val requestNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        updateStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        notificationManager = WatchNotificationManager(this)
        NavigationProcessor.instance.addListener(navListener)

        setupListeners()
        loadSettings()
        requestNotificationPermissionIfNeeded()
        checkFirstRunCompanionTip()
    }

    override fun onResume() {
        super.onResume()
        NotificationAccessChecker.rebindListener(this)
        loadSettings()
        updateStatus()
    }

    override fun onDestroy() {
        super.onDestroy()
        NavigationProcessor.instance.removeListener(navListener)
    }

    private fun setupListeners() {
        // Quick Simulation Header Action
        binding.btnQuickTest.setOnClickListener {
            sendQuickTestNotification()
        }

        // Section: Settings
        binding.switchPhoneVibration.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(Constants.KEY_PHONE_VIBRATION, isChecked).apply()
            notificationManager.createNotificationChannel()
        }

        binding.switchPhonePopup.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(Constants.KEY_PHONE_POPUP, isChecked).apply()
            notificationManager.createNotificationChannel()
        }

        binding.rowThreshold.setOnClickListener {
            showThresholdDialog()
        }

        binding.rowAutoClear.setOnClickListener {
            showAutoClearDialog()
        }

        binding.switchShowStreet.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(Constants.KEY_SHOW_STREET_NAME, isChecked).apply()
            NavigationProcessor.instance.showStreetName = isChecked
        }

        binding.switchShowEta.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(Constants.KEY_SHOW_ETA, isChecked).apply()
            NavigationProcessor.instance.showEta = isChecked
            updateStatus()
        }

        binding.switchShowTripDistance.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(Constants.KEY_SHOW_TRIP_DISTANCE, isChecked).apply()
            NavigationProcessor.instance.showTripDistance = isChecked
            updateStatus()
        }

        // Section: Help / System
        binding.rowNotificationAccess.setOnClickListener {
            startActivity(NotificationAccessChecker.createNotificationAccessIntent())
        }

        binding.rowAndroidNotif.setOnClickListener {
            if (!NotificationAccessChecker.isPostNotificationGranted(this)) {
                requestNotificationPermissionIfNeeded()
            } else {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                }
                startActivity(intent)
            }
        }

        binding.rowBatteryOptimization.setOnClickListener {
            try {
                startActivity(BatteryOptimizationHelper.createBatteryOptimizationIntent(this))
            } catch (_: Exception) {
                startActivity(BatteryOptimizationHelper.createApplicationDetailsIntent(this))
            }
        }

        binding.rowMaps.setOnClickListener {
            if (NotificationAccessChecker.isPackageInstalled(this, Constants.GOOGLE_MAPS_PACKAGE)) {
                showGoogleMapsSetupDialog()
            } else {
                Toast.makeText(this, R.string.status_maps_not_installed, Toast.LENGTH_SHORT).show()
            }
        }

        binding.rowTestNavigation.setOnClickListener {
            startActivity(Intent(this, TestNavigationActivity::class.java))
        }

        binding.rowCompanionSetup.setOnClickListener {
            showSmartwatchCompanionSetupDialog()
        }

        binding.rowPrivacy.setOnClickListener {
            showPrivacyAndLicensesDialog()
        }
    }

    private fun loadSettings() {
        val showStreet = prefs.getBoolean(Constants.KEY_SHOW_STREET_NAME, true)
        val showEta = prefs.getBoolean(Constants.KEY_SHOW_ETA, Constants.DEFAULT_SHOW_ETA)
        val showTripDistance = prefs.getBoolean(Constants.KEY_SHOW_TRIP_DISTANCE, Constants.DEFAULT_SHOW_TRIP_DISTANCE)
        val threshold = prefs.getInt(Constants.KEY_DISTANCE_THRESHOLD, Constants.DEFAULT_DISTANCE_THRESHOLD_METERS)
        val autoClearSeconds = prefs.getInt(Constants.KEY_AUTO_CLEAR_SECONDS, Constants.DEFAULT_AUTO_CLEAR_SECONDS)
        val phoneVibration = prefs.getBoolean(Constants.KEY_PHONE_VIBRATION, Constants.DEFAULT_PHONE_VIBRATION)
        val phonePopup = prefs.getBoolean(Constants.KEY_PHONE_POPUP, Constants.DEFAULT_PHONE_POPUP)

        binding.switchShowStreet.isChecked = showStreet
        binding.switchShowEta.isChecked = showEta
        binding.switchShowTripDistance.isChecked = showTripDistance
        binding.switchPhoneVibration.isChecked = phoneVibration
        binding.switchPhonePopup.isChecked = phonePopup
        binding.tvThresholdValue.text = "$threshold m"
        updateAutoClearDisplay(autoClearSeconds)
        binding.tvVersion.text = "${getString(R.string.app_name)} v${com.watchnav.display.BuildConfig.VERSION_NAME}"
    }

    private fun updateAutoClearDisplay(seconds: Int) {
        binding.tvAutoClearValue.text = if (seconds > 0) {
            "${seconds}s"
        } else {
            getString(R.string.status_off)
        }
    }

    private fun showAutoClearDialog() {
        val currentSeconds = prefs.getInt(Constants.KEY_AUTO_CLEAR_SECONDS, Constants.DEFAULT_AUTO_CLEAR_SECONDS)
        val options = arrayOf(
            "5s",
            "10s",
            "15s",
            "30s",
            getString(R.string.setting_auto_clear_disabled),
            getString(R.string.setting_auto_clear_custom)
        )

        var checkedIndex = autoClearPresetSeconds.indexOf(currentSeconds)
        if (checkedIndex == -1) {
            checkedIndex = if (currentSeconds > 0) 5 else 4
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.setting_auto_clear_dialog_title)
            .setSingleChoiceItems(options, checkedIndex) { dialog, which ->
                if (which in autoClearPresetSeconds.indices) {
                    val selected = autoClearPresetSeconds[which]
                    prefs.edit().putInt(Constants.KEY_AUTO_CLEAR_SECONDS, selected).apply()
                    updateAutoClearDisplay(selected)
                    dialog.dismiss()
                } else if (which == 5) {
                    dialog.dismiss()
                    showCustomAutoClearDialog()
                }
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun showCustomAutoClearDialog() {
        val current = prefs.getInt(Constants.KEY_AUTO_CLEAR_SECONDS, Constants.DEFAULT_AUTO_CLEAR_SECONDS)
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = getString(R.string.setting_auto_clear_custom_hint)
            if (current > 0) {
                setText(current.toString())
                setSelection(text.length)
            }
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            setHintTextColor(ContextCompat.getColor(context, R.color.text_muted))
        }

        val container = FrameLayout(this).apply {
            val dp24 = (24 * resources.displayMetrics.density).toInt()
            val dp8 = (8 * resources.displayMetrics.density).toInt()
            setPadding(dp24, dp8, dp24, 0)
            addView(input)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.setting_auto_clear_custom_title)
            .setView(container)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val seconds = input.text.toString().trim().toIntOrNull()
                if (seconds != null && seconds in 3..60) {
                    prefs.edit().putInt(Constants.KEY_AUTO_CLEAR_SECONDS, seconds).apply()
                    updateAutoClearDisplay(seconds)
                } else {
                    Toast.makeText(this, R.string.setting_auto_clear_custom_error, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun showThresholdDialog() {
        val current = prefs.getInt(Constants.KEY_DISTANCE_THRESHOLD, Constants.DEFAULT_DISTANCE_THRESHOLD_METERS)
        val options = arrayOf(
            "30 m",
            "50 m",
            "100 m",
            "200 m",
            getString(R.string.setting_distance_threshold_custom)
        )

        var checkedIndex = thresholdPresetOptions.indexOf(current)
        if (checkedIndex == -1) {
            checkedIndex = 4
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.setting_distance_threshold_dialog_title)
            .setSingleChoiceItems(options, checkedIndex) { dialog, which ->
                if (which in thresholdPresetOptions.indices) {
                    val selected = thresholdPresetOptions[which]
                    prefs.edit().putInt(Constants.KEY_DISTANCE_THRESHOLD, selected).apply()
                    NavigationProcessor.instance.distanceThresholdMeters = selected
                    binding.tvThresholdValue.text = "$selected m"
                    dialog.dismiss()
                } else if (which == 4) {
                    dialog.dismiss()
                    showCustomThresholdDialog()
                }
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun showCustomThresholdDialog() {
        val current = prefs.getInt(Constants.KEY_DISTANCE_THRESHOLD, Constants.DEFAULT_DISTANCE_THRESHOLD_METERS)
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = getString(R.string.setting_distance_threshold_custom_hint)
            if (current > 0) {
                setText(current.toString())
                setSelection(text.length)
            }
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            setHintTextColor(ContextCompat.getColor(context, R.color.text_muted))
        }

        val container = FrameLayout(this).apply {
            val dp24 = (24 * resources.displayMetrics.density).toInt()
            val dp8 = (8 * resources.displayMetrics.density).toInt()
            setPadding(dp24, dp8, dp24, 0)
            addView(input)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.setting_distance_threshold_custom_title)
            .setView(container)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val meters = input.text.toString().trim().toIntOrNull()
                if (meters != null && meters in 10..500) {
                    prefs.edit().putInt(Constants.KEY_DISTANCE_THRESHOLD, meters).apply()
                    NavigationProcessor.instance.distanceThresholdMeters = meters
                    binding.tvThresholdValue.text = "$meters m"
                } else {
                    Toast.makeText(this, R.string.setting_distance_threshold_custom_error, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun showPrivacyAndLicensesDialog() {
        val options = arrayOf(
            getString(R.string.privacy_dialog_title),
            getString(R.string.licenses_dialog_title)
        )

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.setting_privacy_licenses_title)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showPrivacyDialog()
                    1 -> showLicensesDialog()
                }
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun showPrivacyDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.privacy_dialog_title)
            .setMessage(R.string.privacy_dialog_content)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun showLicensesDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.licenses_dialog_title)
            .setMessage(R.string.licenses_dialog_content)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun checkFirstRunCompanionTip() {
        val tipShown = prefs.getBoolean(Constants.KEY_COMPANION_TIP_SHOWN, false)
        if (!tipShown) {
            showSmartwatchCompanionSetupDialog {
                prefs.edit().putBoolean(Constants.KEY_COMPANION_TIP_SHOWN, true).apply()
            }
        }
    }

    private fun showSmartwatchCompanionSetupDialog(onDismiss: (() -> Unit)? = null) {
        MaterialAlertDialogBuilder(this)
            .setIcon(R.drawable.ic_watch)
            .setTitle(R.string.onboarding_smartwatch_notif_title)
            .setMessage(R.string.onboarding_smartwatch_notif_message)
            .setPositiveButton(R.string.action_got_it) { dialog, _ ->
                dialog.dismiss()
            }
            .setOnDismissListener {
                onDismiss?.invoke()
            }
            .show()
    }

    private fun showGoogleMapsSetupDialog() {
        MaterialAlertDialogBuilder(this)
            .setIcon(R.drawable.ic_nav_arrow_google_maps)
            .setTitle(R.string.dialog_maps_setup_title)
            .setMessage(R.string.dialog_maps_setup_message)
            .setPositiveButton(R.string.action_open_maps_app_info) { dialog, _ ->
                try {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", Constants.GOOGLE_MAPS_PACKAGE, null)
                    }
                    startActivity(intent)
                } catch (_: Exception) {
                    Toast.makeText(this, "Could not open Maps App Info", Toast.LENGTH_SHORT).show()
                }
                dialog.dismiss()
            }
            .setNeutralButton(R.string.action_launch_maps) { dialog, _ ->
                val launchIntent = packageManager.getLaunchIntentForPackage(Constants.GOOGLE_MAPS_PACKAGE)
                if (launchIntent != null) startActivity(launchIntent)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun sendQuickTestNotification() {
        val isId = prefs.getString(Constants.KEY_NOTIFICATION_LANGUAGE, Constants.DEFAULT_LANGUAGE) == Constants.LANGUAGE_ID
        val showStreet = prefs.getBoolean(Constants.KEY_SHOW_STREET_NAME, true)
        val nowCal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.MINUTE, 25) }
        val testEta = String.format(java.util.Locale.US, "%02d:%02d", nowCal.get(java.util.Calendar.HOUR_OF_DAY), nowCal.get(java.util.Calendar.MINUTE))

        val testInstruction = NavigationInstruction(
            direction = DirectionType.LEFT,
            distanceMeters = 250,
            streetName = "Jl. Slamet Riyadi",
            instructionText = if (isId) "Belok kiri" else "Turn left",
            rawText = if (isId) "Belok kiri dalam 250 m\nJl. Slamet Riyadi" else "Turn left in 250 m\nJl. Slamet Riyadi",
            eta = testEta,
            tripDistance = "12 km"
        )

        NavigationProcessor.instance.process(testInstruction)
        notificationManager.postOrUpdate(testInstruction, showStreet)
        updateStatus()

        Toast.makeText(this, R.string.action_send_test, Toast.LENGTH_SHORT).show()
    }

    private fun updateStatus() {
        val hasListenerAccess = NotificationAccessChecker.isNotificationAccessGranted(this)
        val isServiceConnected = NavigationProcessor.instance.isListenerConnected
        val isMapsInstalled = NotificationAccessChecker.isPackageInstalled(this, Constants.GOOGLE_MAPS_PACKAGE)
        val isPostNotifGranted = NotificationAccessChecker.isPostNotificationGranted(this)
        val isIgnoringBattery = BatteryOptimizationHelper.isIgnoringBatteryOptimizations(this)

        val processor = NavigationProcessor.instance
        val activeInstruction = processor.lastInstruction
        val hasActiveNav = activeInstruction != null

        // 1. Primary Service Status in Header Surface
        if (hasListenerAccess && isServiceConnected) {
            binding.ivServiceDot.setColorFilter(ContextCompat.getColor(this, R.color.status_positive))
            if (hasActiveNav) {
                binding.tvServiceStatus.setText(R.string.status_nav_active)
                binding.tvServiceDesc.setText(R.string.status_active_desc)
            } else {
                binding.tvServiceStatus.setText(R.string.status_service_active)
                binding.tvServiceDesc.setText(R.string.status_ready_desc)
            }
            binding.btnEnableAccess.visibility = View.GONE
        } else if (hasListenerAccess && !isServiceConnected) {
            binding.ivServiceDot.setColorFilter(ContextCompat.getColor(this, R.color.status_warning))
            binding.tvServiceStatus.setText(R.string.status_service_connecting)
            binding.tvServiceDesc.setText(R.string.status_service_connecting_desc)
            binding.btnEnableAccess.visibility = View.VISIBLE
            binding.btnEnableAccess.setText(R.string.action_fix_setup)
            binding.btnEnableAccess.setOnClickListener {
                NotificationAccessChecker.rebindListener(this)
                startActivity(NotificationAccessChecker.createNotificationAccessIntent())
            }
        } else {
            binding.ivServiceDot.setColorFilter(ContextCompat.getColor(this, R.color.status_warning))
            binding.tvServiceStatus.setText(R.string.status_service_inactive)
            binding.tvServiceDesc.setText(R.string.status_inactive_desc)
            binding.btnEnableAccess.visibility = View.VISIBLE
            binding.btnEnableAccess.setText(R.string.action_open_settings)
            binding.btnEnableAccess.setOnClickListener {
                startActivity(NotificationAccessChecker.createNotificationAccessIntent())
            }
        }

        // 2. Primary Navigation Preview
        if (activeInstruction != null) {
            binding.layoutNavActive.visibility = View.VISIBLE
            binding.layoutNavEmpty.visibility = View.GONE

            binding.ivNavDirection.setImageResource(activeInstruction.direction.getIconRes())

            val distanceText = activeInstruction.formatDistance()
            if (distanceText != null) {
                binding.tvNavDistance.text = distanceText
                binding.tvNavDistance.visibility = View.VISIBLE
            } else {
                binding.tvNavDistance.visibility = View.GONE
            }

            binding.tvNavInstruction.text = activeInstruction.instructionText

            if (!activeInstruction.streetName.isNullOrBlank()) {
                binding.tvNavStreet.text = activeInstruction.streetName
                binding.tvNavStreet.visibility = View.VISIBLE
            } else {
                binding.tvNavStreet.visibility = View.GONE
            }

            val showEta = prefs.getBoolean(Constants.KEY_SHOW_ETA, Constants.DEFAULT_SHOW_ETA)
            val showTripDistance = prefs.getBoolean(Constants.KEY_SHOW_TRIP_DISTANCE, Constants.DEFAULT_SHOW_TRIP_DISTANCE)

            val metaParts = mutableListOf<String>()
            if (showEta && !activeInstruction.eta.isNullOrBlank()) {
                metaParts.add("${getString(R.string.label_eta_prefix)} ${activeInstruction.eta}")
            }
            val tripDist = activeInstruction.tripDistance
            if (showTripDistance && !tripDist.isNullOrBlank()) {
                metaParts.add(tripDist.replace(" ", "\u00A0"))
            }

            if (metaParts.isNotEmpty()) {
                binding.tvNavEta.text = metaParts.joinToString("\n")
                binding.tvNavEta.visibility = View.VISIBLE
            } else {
                binding.tvNavEta.visibility = View.GONE
            }
        } else {
            binding.layoutNavActive.visibility = View.GONE
            binding.layoutNavEmpty.visibility = View.VISIBLE
        }

        // 3. Help / System Status Values
        if (hasListenerAccess) {
            binding.tvNotificationStatus.setText(R.string.status_active)
            binding.tvNotificationStatus.setTextColor(ContextCompat.getColor(this, R.color.status_positive))
        } else {
            binding.tvNotificationStatus.setText(R.string.status_action_needed)
            binding.tvNotificationStatus.setTextColor(ContextCompat.getColor(this, R.color.status_warning))
        }

        if (isPostNotifGranted) {
            binding.tvAndroidNotifStatus.setText(R.string.status_enabled)
            binding.tvAndroidNotifStatus.setTextColor(ContextCompat.getColor(this, R.color.status_positive))
        } else {
            binding.tvAndroidNotifStatus.setText(R.string.status_action_needed)
            binding.tvAndroidNotifStatus.setTextColor(ContextCompat.getColor(this, R.color.status_warning))
        }

        if (isIgnoringBattery) {
            binding.tvBatteryStatus.setText(R.string.status_active)
            binding.tvBatteryStatus.setTextColor(ContextCompat.getColor(this, R.color.status_positive))
        } else {
            binding.tvBatteryStatus.setText(R.string.status_review)
            binding.tvBatteryStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        }

        when {
            hasActiveNav -> {
                binding.tvMapsStatus.setText(R.string.status_maps_active)
                binding.tvMapsStatus.setTextColor(ContextCompat.getColor(this, R.color.status_positive))
            }
            isMapsInstalled -> {
                binding.tvMapsStatus.setText(R.string.status_ready)
                binding.tvMapsStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            }
            else -> {
                binding.tvMapsStatus.setText(R.string.status_maps_not_installed)
                binding.tvMapsStatus.setTextColor(ContextCompat.getColor(this, R.color.status_warning))
            }
        }

        // 4. Footer Timestamp
        val lastTs = processor.lastEventTimestamp
        if (lastTs > 0) {
            val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
            binding.tvLastEvent.text = "${getString(R.string.label_last_event_prefix)} · ${sdf.format(Date(lastTs))}"
        } else {
            binding.tvLastEvent.setText(R.string.label_no_events)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
