package com.floatingtasbih.app

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.floatingtasbih.app.databinding.ActivityMainBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class MainActivity : AppCompatActivity(), SharedPreferences.OnSharedPreferenceChangeListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var storage: TasbihStorage
    private lateinit var feedback: SoundAndHaptics

    private var waitingForOverlayPermission = false

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Proceed to start overlay regardless so user experience stays smooth
            launchFloatingOverlay()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        storage = TasbihStorage(this)
        feedback = SoundAndHaptics(this)

        setupClickListeners()
        renderAll()
    }

    override fun onResume() {
        super.onResume()
        storage.prefs.registerOnSharedPreferenceChangeListener(this)
        if (waitingForOverlayPermission) {
            waitingForOverlayPermission = false
            if (Settings.canDrawOverlays(this)) {
                requestNotificationsThenLaunch()
            } else {
                Toast.makeText(this, "لم يتم منح إذن الظهور فوق التطبيقات", Toast.LENGTH_SHORT).show()
            }
        }
        renderAll()
    }

    override fun onPause() {
        storage.prefs.unregisterOnSharedPreferenceChangeListener(this)
        super.onPause()
    }

    override fun onDestroy() {
        feedback.release()
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) {
        runOnUiThread { renderAll() }
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun setupClickListeners() {
        // Tactile counter button
        binding.btnCountRing.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.animate().scaleX(0.92f).scaleY(0.92f).setDuration(70).start()
                    true
                }
                MotionEvent.ACTION_UP -> {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                    onCountTap()
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                    true
                }
                else -> false
            }
        }

        binding.btnReset.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.reset_confirm_title)
                .setMessage(R.string.reset_confirm_message)
                .setPositiveButton(R.string.confirm) { _, _ ->
                    storage.resetCurrent()
                    feedback.performTapFeedback(storage.isVibrationEnabled(), false, false)
                    renderAll()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }

        binding.btnPrevDhikr.setOnClickListener {
            storage.moveDhikr(-1)
            renderAll()
        }

        binding.btnNextDhikr.setOnClickListener {
            storage.moveDhikr(1)
            renderAll()
        }

        binding.dhikrTitleContainer.setOnClickListener { showDhikrSheet() }
        binding.btnAzkar.setOnClickListener { showDhikrSheet() }
        binding.btnStats.setOnClickListener { showStatsSheet() }
        binding.btnSettings.setOnClickListener { showSettingsSheet() }

        binding.btnToggleFloat.setOnClickListener {
            if (storage.isOverlayRunning()) {
                FloatingTasbihService.stop(this)
                storage.setOverlayRunning(false)
                renderFloatingButton()
            } else {
                checkPermissionsAndLaunchFloating()
            }
        }
    }

    private fun onCountTap() {
        val roundCompleted = storage.increment()
        feedback.performTapFeedback(
            vibrationEnabled = storage.isVibrationEnabled(),
            soundEnabled = storage.isSoundEnabled(),
            roundCompleted = roundCompleted
        )
        if (roundCompleted) {
            binding.tvCounter.animate()
                .scaleX(1.12f)
                .scaleY(1.12f)
                .setDuration(90)
                .withEndAction {
                    binding.tvCounter.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                }
                .start()
        }
        renderAll()
    }

    private fun checkPermissionsAndLaunchFloating() {
        if (!Settings.canDrawOverlays(this)) {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.overlay_permission_title)
                .setMessage(R.string.overlay_permission_message)
                .setPositiveButton(R.string.open_settings) { _, _ ->
                    waitingForOverlayPermission = true
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
            return
        }
        requestNotificationsThenLaunch()
    }

    private fun requestNotificationsThenLaunch() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        launchFloatingOverlay()
    }

    private fun launchFloatingOverlay() {
        // Apply user's preferred launch mode (device vs circular counter button)
        val wantBubble = storage.getDefaultFloatingMode() == FloatingMode.BUBBLE
        storage.setOverlayMinimized(wantBubble)
        FloatingTasbihService.start(this)
        Toast.makeText(this, R.string.floating_active, Toast.LENGTH_SHORT).show()
        renderFloatingButton()
        if (storage.isHideAppOnFloatEnabled()) {
            moveTaskToBack(true)
        }
    }

    private fun showDhikrSheet() {
        DhikrSheetFragment().show(supportFragmentManager, "dhikr_sheet")
    }

    private fun showSettingsSheet() {
        SettingsSheetFragment().show(supportFragmentManager, "settings_sheet")
    }

    private fun showStatsSheet() {
        StatsSheetFragment().show(supportFragmentManager, "stats_sheet")
    }

    private fun renderAll() {
        val palette = storage.getThemePalette()
        val shape = storage.getCounterShape()
        val active = storage.getActiveDhikr()
        val count = storage.getCurrentCount(active.id)
        val round = storage.getCurrentRound(active.id)

        // Apply dynamic colors & shapes
        binding.tvAppTitle.setTextColor(palette.accentBright)
        binding.btnStats.setColorFilter(palette.accentBright)
        binding.btnSettings.setColorFilter(palette.accentBright)
        binding.btnPrevDhikr.setColorFilter(palette.accentBright)
        binding.btnNextDhikr.setColorFilter(palette.accentBright)

        binding.tvTodayCount.setTextColor(palette.accentBright)
        binding.tvTotalCount.setTextColor(palette.accentBright)
        binding.tvRoundCount.setTextColor(palette.accentBright)

        binding.tasbihShell.background = ThemeRenderer.deviceShell(
            this,
            palette,
            cornerDp = shape.mainCornerDp,
            strokeDp = 2.2f
        )
        binding.lcdPanel.background = ThemeRenderer.lcdPanel(this, palette, cornerDp = 18f, strokeDp = 1.5f)
        ThemeRenderer.applyProgressBarTheme(this, binding.progressTarget, palette, cornerDp = 5f)
        binding.btnCountRing.background = ThemeRenderer.counterOuterRing(this, palette, strokeDp = 2f)
        binding.btnCountCore.background = ThemeRenderer.counterCoreButton(this, palette, strokeDp = 2f)
        binding.tvCountButtonLabel.setTextColor(palette.buttonText)

        binding.btnReset.background = ThemeRenderer.smallRoundButton(this, palette)
        binding.btnReset.setColorFilter(palette.accentBright)
        binding.btnAzkar.background = ThemeRenderer.smallRoundButton(this, palette)
        binding.btnAzkar.setColorFilter(palette.accentBright)

        // Adjust shell horizontal/vertical padding gracefully for circle shape
        val density = resources.displayMetrics.density
        val topPad = ((if (shape == CounterShape.CIRCLE) 30f else 24f) * density).toInt()
        val bottomPad = ((if (shape == CounterShape.CIRCLE) 30f else 26f) * density).toInt()
        val sidePad = ((if (shape == CounterShape.CIRCLE) 28f else 22f) * density).toInt()
        binding.tasbihShell.setPadding(sidePad, topPad, sidePad, bottomPad)

        // Bind data
        binding.tvTodayCount.text = storage.getTodayCount().toString()
        binding.tvTotalCount.text = storage.getAllTimeTotal().toString()
        binding.tvRoundCount.text = round.toString()

        binding.tvDhikrText.text = active.text
        binding.tvCounter.text = String.format(java.util.Locale.US, "%04d", count)
        binding.tvCounter.setTextColor(palette.accentBright)

        if (active.target > 0) {
            binding.tvLcdTarget.text = "الهدف: ${active.target}"
            binding.tvLcdProgressLabel.text = "$count / ${active.target}"
            binding.tvLcdProgressLabel.setTextColor(palette.accentPrimary)
            binding.progressTarget.max = active.target
            binding.progressTarget.progress = count.coerceAtMost(active.target)
            binding.progressTarget.visibility = View.VISIBLE
        } else {
            binding.tvLcdTarget.text = "الهدف: مفتوح"
            binding.tvLcdProgressLabel.text = getString(R.string.unlimited_symbol)
            binding.tvLcdProgressLabel.setTextColor(palette.accentPrimary)
            binding.progressTarget.visibility = View.INVISIBLE
        }

        renderFloatingButton()
    }

    private fun renderFloatingButton() {
        val palette = storage.getThemePalette()
        val running = storage.isOverlayRunning()
        if (running) {
            binding.btnToggleFloat.text = getString(R.string.stop_floating)
            binding.btnToggleFloat.backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(this, R.color.danger_bg))
            binding.btnToggleFloat.strokeColor =
                ColorStateList.valueOf(ContextCompat.getColor(this, R.color.danger))
            binding.btnToggleFloat.strokeWidth = (1.5f * resources.displayMetrics.density).toInt()
            binding.btnToggleFloat.setTextColor(ContextCompat.getColor(this, R.color.danger))
            binding.btnToggleFloat.iconTint = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.danger))
            binding.btnToggleFloat.setIconResource(R.drawable.ic_close)
        } else {
            binding.btnToggleFloat.text = getString(R.string.start_floating)
            binding.btnToggleFloat.backgroundTintList = ColorStateList.valueOf(palette.accentPrimary)
            binding.btnToggleFloat.strokeWidth = 0
            binding.btnToggleFloat.setTextColor(palette.buttonText)
            binding.btnToggleFloat.iconTint = ColorStateList.valueOf(palette.buttonText)
            binding.btnToggleFloat.setIconResource(R.drawable.ic_float)
        }
    }
}
