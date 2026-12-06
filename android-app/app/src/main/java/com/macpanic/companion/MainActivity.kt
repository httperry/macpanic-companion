package com.macpanic.companion

import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.provider.Settings
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.macpanic.companion.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: SharedPreferences

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == PanicConfig.KEY_LAST_STATUS) {
            runOnUiThread {
                binding.lastResultText.text = PanicConfig.getLastStatus(this)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = PanicConfig.prefs(this)
        setupSpinners()
        loadSavedValues()
        setupListeners()
    }

    override fun onResume() {
        super.onResume()
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        updateAccessibilityStatus()
        binding.lastResultText.text = PanicConfig.getLastStatus(this)
    }

    override fun onPause() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        super.onPause()
    }

    private fun setupSpinners() {
        val labels = PanicConfig.COMBO_OPTIONS.map { it.label }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        binding.killComboSpinner.adapter = adapter
        binding.hideComboSpinner.adapter = adapter
    }

    private fun loadSavedValues() {
        binding.serverUrlInput.setText(PanicConfig.getServerUrl(this))
        binding.authTokenInput.setText(PanicConfig.getAuthToken(this))
        binding.enabledSwitch.isChecked = PanicConfig.isEnabled(this)
        binding.consumeKeysSwitch.isChecked = PanicConfig.shouldConsumeKeys(this)
        binding.hapticSwitch.isChecked = PanicConfig.isHapticEnabled(this)

        val killCode = PanicConfig.getKillCombo(this)
        val hideCode = PanicConfig.getHideCombo(this)
        binding.killComboSpinner.setSelection(
            PanicConfig.COMBO_OPTIONS.indexOfFirst { it.code == killCode }.coerceAtLeast(0)
        )
        binding.hideComboSpinner.setSelection(
            PanicConfig.COMBO_OPTIONS.indexOfFirst { it.code == hideCode }.coerceAtLeast(0)
        )
    }

    private fun setupListeners() {
        binding.openAccessibilityButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        binding.saveButton.setOnClickListener {
            saveSettings()
        }

        binding.testHideButton.setOnClickListener {
            saveSettings(showToast = false)
            TriggerSender.send(this, "hide")
        }

        binding.testKillButton.setOnClickListener {
            saveSettings(showToast = false)
            TriggerSender.send(this, "kill")
        }
    }

    private fun saveSettings(showToast: Boolean = true) {
        val killOption = PanicConfig.COMBO_OPTIONS[binding.killComboSpinner.selectedItemPosition]
        val hideOption = PanicConfig.COMBO_OPTIONS[binding.hideComboSpinner.selectedItemPosition]

        if (killOption.code == hideOption.code) {
            Toast.makeText(
                this,
                "Force Quit and Hide combos must be different.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        prefs.edit()
            .putString(PanicConfig.KEY_SERVER_URL, binding.serverUrlInput.text?.toString()?.trim() ?: "")
            .putString(PanicConfig.KEY_AUTH_TOKEN, binding.authTokenInput.text?.toString()?.trim() ?: "")
            .putString(PanicConfig.KEY_KILL_COMBO, killOption.code)
            .putString(PanicConfig.KEY_HIDE_COMBO, hideOption.code)
            .putBoolean(PanicConfig.KEY_ENABLED, binding.enabledSwitch.isChecked)
            .putBoolean(PanicConfig.KEY_CONSUME_KEYS, binding.consumeKeysSwitch.isChecked)
            .putBoolean(PanicConfig.KEY_HAPTIC, binding.hapticSwitch.isChecked)
            .apply()

        if (showToast) {
            Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateAccessibilityStatus() {
        val enabled = isAccessibilityServiceEnabled()
        binding.serviceStatusText.text = if (enabled) {
            "Accessibility Listener: ENABLED"
        } else {
            "Accessibility Listener: DISABLED (Tap below to enable)"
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
