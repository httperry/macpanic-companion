package com.macpanic.companion

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.macpanic.companion.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: SharedPreferences

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        syncScreenOffServiceState()
    }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == PanicConfig.KEY_LAST_GESTURE ||
            key == PanicConfig.KEY_SINGLE_COUNT ||
            key == PanicConfig.KEY_DOUBLE_COUNT ||
            key == PanicConfig.KEY_LAST_RAW ||
            key == PanicConfig.KEY_LAST_STATUS
        ) {
            runOnUiThread { updateLiveDetectionUI() }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = PanicConfig.prefs(this)
        loadSavedValues()
        setupListeners()
        syncScreenOffServiceState()
    }

    override fun onResume() {
        super.onResume()
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        updateServiceStatuses()
        updateLiveDetectionUI()
    }

    override fun onPause() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        super.onPause()
    }

    private fun loadSavedValues() {
        binding.serverUrlInput.setText(PanicConfig.getServerUrl(this))
        binding.authTokenInput.setText(PanicConfig.getAuthToken(this))
        binding.enabledSwitch.isChecked = PanicConfig.isEnabled(this)
        binding.consumeKeysSwitch.isChecked = PanicConfig.shouldConsumeKeys(this)
        binding.hapticSwitch.isChecked = PanicConfig.isHapticEnabled(this)
        binding.screenOffSwitch.isChecked = PanicConfig.isScreenOffEnabled(this)
        binding.relayEnabledSwitch.isChecked = PanicConfig.isRelayEnabled(this)
    }

    private fun setupListeners() {
        binding.openAccessibilityButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        binding.screenOffSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(PanicConfig.KEY_SCREEN_OFF_ENABLED, isChecked).apply()
            if (isChecked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    return@setOnCheckedChangeListener
                }
            }
            syncScreenOffServiceState()
        }

        binding.saveButton.setOnClickListener {
            saveSettings()
        }

        binding.testSingleButton.setOnClickListener {
            BothButtonDetector.simulate(this, isDouble = false)
        }

        binding.testDoubleButton.setOnClickListener {
            BothButtonDetector.simulate(this, isDouble = true)
        }
    }

    private fun syncScreenOffServiceState() {
        if (PanicConfig.isScreenOffEnabled(this)) {
            ScreenOffVolumeService.start(this)
        } else {
            ScreenOffVolumeService.stop(this)
        }
        updateServiceStatuses()
    }

    private fun saveSettings() {
        prefs.edit()
            .putString(PanicConfig.KEY_SERVER_URL, binding.serverUrlInput.text?.toString()?.trim() ?: "")
            .putString(PanicConfig.KEY_AUTH_TOKEN, binding.authTokenInput.text?.toString()?.trim() ?: "")
            .putBoolean(PanicConfig.KEY_ENABLED, binding.enabledSwitch.isChecked)
            .putBoolean(PanicConfig.KEY_CONSUME_KEYS, binding.consumeKeysSwitch.isChecked)
            .putBoolean(PanicConfig.KEY_HAPTIC, binding.hapticSwitch.isChecked)
            .putBoolean(PanicConfig.KEY_SCREEN_OFF_ENABLED, binding.screenOffSwitch.isChecked)
            .putBoolean(PanicConfig.KEY_RELAY_ENABLED, binding.relayEnabledSwitch.isChecked)
            .apply()

        if (!binding.relayEnabledSwitch.isChecked) {
            PanicConfig.setLastStatus(this, "Relay: Disabled (local detection mode)")
        }

        syncScreenOffServiceState()
        Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show()
    }

    private fun updateLiveDetectionUI() {
        binding.lastGestureText.text = PanicConfig.getLastGesture(this)
        val single = PanicConfig.getSingleCount(this)
        val dbl = PanicConfig.getDoubleCount(this)
        binding.countsText.text = "Single: $single   |   Double: $dbl"
        binding.rawDebugText.text = PanicConfig.getLastRaw(this)
        binding.lastResultText.text = PanicConfig.getLastStatus(this)
    }

    private fun updateServiceStatuses() {
        val accEnabled = isAccessibilityServiceEnabled()
        binding.serviceStatusText.text = if (accEnabled) {
            "Screen-ON Listener (Accessibility): ENABLED"
        } else {
            "Screen-ON Listener (Accessibility): DISABLED (Tap below to enable)"
        }

        binding.screenOffStatusText.text = if (ScreenOffVolumeService.isRunning) {
            "Screen-OFF Listener (Foreground Service): RUNNING"
        } else if (PanicConfig.isScreenOffEnabled(this)) {
            "Screen-OFF Listener: Starting..."
        } else {
            "Screen-OFF Listener: STOPPED"
        }
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expectedComponent = ComponentName(this, PanicAccessibilityService::class.java)
        val fullName = expectedComponent.flattenToString()
        val shortName = expectedComponent.flattenToShortString()
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        return enabledServices
            .split(':')
            .any { it.equals(fullName, ignoreCase = true) || it.equals(shortName, ignoreCase = true) }
    }
}
