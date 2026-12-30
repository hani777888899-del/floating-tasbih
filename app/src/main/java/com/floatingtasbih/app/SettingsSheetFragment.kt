package com.floatingtasbih.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.floatingtasbih.app.databinding.SheetSettingsBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class SettingsSheetFragment : BottomSheetDialogFragment() {

    private var _binding: SheetSettingsBinding? = null
    private val binding get() = _binding!!

    private lateinit var storage: TasbihStorage

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        storage = TasbihStorage(requireContext())

        // Bind current theme
        when (storage.getThemePalette()) {
            ThemePalette.GOLD -> binding.chipThemeGold.isChecked = true
            ThemePalette.EMERALD -> binding.chipThemeEmerald.isChecked = true
            ThemePalette.ROYAL -> binding.chipThemeRoyal.isChecked = true
            ThemePalette.SILVER -> binding.chipThemeSilver.isChecked = true
        }
        binding.chipGroupTheme.setOnCheckedStateChangeListener { _, checkedIds ->
            when (checkedIds.firstOrNull()) {
                R.id.chipThemeGold -> storage.setThemePalette(ThemePalette.GOLD)
                R.id.chipThemeEmerald -> storage.setThemePalette(ThemePalette.EMERALD)
                R.id.chipThemeRoyal -> storage.setThemePalette(ThemePalette.ROYAL)
                R.id.chipThemeSilver -> storage.setThemePalette(ThemePalette.SILVER)
            }
        }

        // Bind counter shape
        when (storage.getCounterShape()) {
            CounterShape.CLASSIC -> binding.chipShapeClassic.isChecked = true
            CounterShape.CIRCLE -> binding.chipShapeCircle.isChecked = true
            CounterShape.CAPSULE -> binding.chipShapeCapsule.isChecked = true
            CounterShape.SQUIRCLE -> binding.chipShapeSquircle.isChecked = true
        }
        binding.chipGroupShape.setOnCheckedStateChangeListener { _, checkedIds ->
            when (checkedIds.firstOrNull()) {
                R.id.chipShapeClassic -> storage.setCounterShape(CounterShape.CLASSIC)
                R.id.chipShapeCircle -> storage.setCounterShape(CounterShape.CIRCLE)
                R.id.chipShapeCapsule -> storage.setCounterShape(CounterShape.CAPSULE)
                R.id.chipShapeSquircle -> storage.setCounterShape(CounterShape.SQUIRCLE)
            }
        }

        // Bind default floating mode
        when (storage.getDefaultFloatingMode()) {
            FloatingMode.DEVICE -> binding.chipModeDevice.isChecked = true
            FloatingMode.BUBBLE -> binding.chipModeBubble.isChecked = true
        }
        binding.chipGroupMode.setOnCheckedStateChangeListener { _, checkedIds ->
            when (checkedIds.firstOrNull()) {
                R.id.chipModeDevice -> {
                    storage.setDefaultFloatingMode(FloatingMode.DEVICE)
                    storage.setOverlayMinimized(false)
                }
                R.id.chipModeBubble -> {
                    storage.setDefaultFloatingMode(FloatingMode.BUBBLE)
                    storage.setOverlayMinimized(true)
                }
            }
        }

        // Bind size
        when (storage.getOverlaySize()) {
            OverlaySize.SMALL -> binding.chipSizeSmall.isChecked = true
            OverlaySize.MEDIUM -> binding.chipSizeMedium.isChecked = true
            OverlaySize.LARGE -> binding.chipSizeLarge.isChecked = true
        }
        binding.chipGroupSize.setOnCheckedStateChangeListener { _, checkedIds ->
            when (checkedIds.firstOrNull()) {
                R.id.chipSizeSmall -> storage.setOverlaySize(OverlaySize.SMALL)
                R.id.chipSizeMedium -> storage.setOverlaySize(OverlaySize.MEDIUM)
                R.id.chipSizeLarge -> storage.setOverlaySize(OverlaySize.LARGE)
            }
        }

        // Bind opacity
        val currentOpacity = storage.getOverlayOpacity()
        binding.sliderOpacity.value = currentOpacity.toFloat()
        binding.tvOpacityValue.text = "$currentOpacity%"
        binding.sliderOpacity.addOnChangeListener { _, value, fromUser ->
            val v = value.toInt()
            binding.tvOpacityValue.text = "$v%"
            if (fromUser) {
                storage.setOverlayOpacity(v)
            }
        }

        // Switches
        binding.switchVibration.isChecked = storage.isVibrationEnabled()
        binding.switchVibration.setOnCheckedChangeListener { _, isChecked ->
            storage.setVibrationEnabled(isChecked)
        }

        binding.switchSound.isChecked = storage.isSoundEnabled()
        binding.switchSound.setOnCheckedChangeListener { _, isChecked ->
            storage.setSoundEnabled(isChecked)
        }

        binding.switchAutoNext.isChecked = storage.isAutoNextEnabled()
        binding.switchAutoNext.setOnCheckedChangeListener { _, isChecked ->
            storage.setAutoNextEnabled(isChecked)
        }

        binding.switchHideAppOnFloat.isChecked = storage.isHideAppOnFloatEnabled()
        binding.switchHideAppOnFloat.setOnCheckedChangeListener { _, isChecked ->
            storage.setHideAppOnFloatEnabled(isChecked)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
