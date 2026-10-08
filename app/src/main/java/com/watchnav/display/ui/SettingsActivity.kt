package com.watchnav.display.ui

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.watchnav.display.R
import com.watchnav.display.databinding.ActivitySettingsBinding
import com.watchnav.display.domain.NavigationProcessor
import com.watchnav.display.platform.notification.WatchNotificationManager
import com.watchnav.display.platform.system.BatteryOptimizationHelper
import com.watchnav.display.platform.system.NotificationAccessChecker
import com.watchnav.display.util.Constants
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: SharedPreferences

    private val thresholdPresetOptions = intArrayOf(30, 50, 100, 200)
    private val autoClearPresetSeconds = intArrayOf(5, 10, 15, 30, 0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)

        setupListeners()
        loadSettings()
    }

    override fun onResume() {
        super.onResume()
        updateSystemStatus()
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.switchShowStreet.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(Constants.KEY_SHOW_STREET_NAME, isChecked).apply()
            NavigationProcessor.instance.showStreetName = isChecked
        }

        binding.rowThreshold.setOnClickListener {
            showThresholdDialog()
        }

        binding.rowAutoClear.setOnClickListener {
            showAutoClearDialog()
        }

        binding.switchPhoneVibration.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(Constants.KEY_PHONE_VIBRATION, isChecked).apply()
            WatchNotificationManager(this).createNotificationChannel()
        }

        binding.rowNotifAccess.setOnClickListener {
            startActivity(NotificationAccessChecker.createNotificationAccessIntent())
        }

        binding.rowPostNotif.setOnClickListener {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
            startActivity(intent)
        }

        binding.rowBatteryOptimization.setOnClickListener {
            try {
                startActivity(BatteryOptimizationHelper.createBatteryOptimizationIntent(this))
            } catch (_: Exception) {
                startActivity(BatteryOptimizationHelper.createApplicationDetailsIntent(this))
            }
        }

        binding.rowPrivacy.setOnClickListener {
            showPrivacyDialog()
        }

        binding.rowLicenses.setOnClickListener {
            showLicensesDialog()
        }
    }

    private fun loadSettings() {
        val showStreet = prefs.getBoolean(Constants.KEY_SHOW_STREET_NAME, true)
        val threshold = prefs.getInt(Constants.KEY_DISTANCE_THRESHOLD, Constants.DEFAULT_DISTANCE_THRESHOLD_METERS)
        val autoClearSeconds = prefs.getInt(Constants.KEY_AUTO_CLEAR_SECONDS, Constants.DEFAULT_AUTO_CLEAR_SECONDS)
        val phoneVibration = prefs.getBoolean(Constants.KEY_PHONE_VIBRATION, Constants.DEFAULT_PHONE_VIBRATION)

        binding.switchShowStreet.isChecked = showStreet
        binding.switchPhoneVibration.isChecked = phoneVibration
        binding.tvThresholdValue.text = "$threshold m"
        updateAutoClearDisplay(autoClearSeconds)
        binding.tvVersionValue.text = com.watchnav.display.BuildConfig.VERSION_NAME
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
            checkedIndex = 4 // Custom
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

    private fun updateSystemStatus() {
        val hasListener = NotificationAccessChecker.isNotificationAccessGranted(this)
        val hasPostNotif = NotificationAccessChecker.isPostNotificationGranted(this)
        val isIgnoringBattery = BatteryOptimizationHelper.isIgnoringBatteryOptimizations(this)

        // System: Notification access
        if (hasListener) {
            binding.tvNotifAccessStatus.setText(R.string.status_active)
            binding.tvNotifAccessStatus.setTextColor(ContextCompat.getColor(this, R.color.status_positive))
        } else {
            binding.tvNotifAccessStatus.setText(R.string.status_action_needed)
            binding.tvNotifAccessStatus.setTextColor(ContextCompat.getColor(this, R.color.status_warning))
        }

        // System: Android notifications
        if (hasPostNotif) {
            binding.tvPostNotifStatus.setText(R.string.status_active)
            binding.tvPostNotifStatus.setTextColor(ContextCompat.getColor(this, R.color.status_positive))
        } else {
            binding.tvPostNotifStatus.setText(R.string.status_disabled)
            binding.tvPostNotifStatus.setTextColor(ContextCompat.getColor(this, R.color.status_warning))
        }

        // System: Battery optimization
        if (isIgnoringBattery) {
            binding.tvBatteryStatus.setText(R.string.status_active)
            binding.tvBatteryStatus.setTextColor(ContextCompat.getColor(this, R.color.status_positive))
        } else {
            binding.tvBatteryStatus.setText(R.string.status_review)
            binding.tvBatteryStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        }
    }
}
