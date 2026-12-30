package com.floatingtasbih.app

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.widget.ProgressBar

object ThemeRenderer {

    private fun dp(context: Context, value: Float): Int {
        return (value * context.resources.displayMetrics.density).toInt()
    }

    fun deviceShell(context: Context, palette: ThemePalette, cornerDp: Float = 42f, strokeDp: Float = 2f): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(palette.shellTop, palette.shellBottom)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, cornerDp).toFloat()
            setStroke(dp(context, strokeDp).coerceAtLeast(1), palette.shellStroke)
        }
    }

    fun lcdPanel(context: Context, palette: ThemePalette, cornerDp: Float = 18f, strokeDp: Float = 1.5f): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(palette.lcdTop, palette.lcdBottom)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, cornerDp).toFloat()
            setStroke(dp(context, strokeDp).coerceAtLeast(1), palette.lcdStroke)
        }
    }

    fun counterOuterRing(context: Context, palette: ThemePalette, strokeDp: Float = 2f): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(palette.ringOuter)
            setStroke(dp(context, strokeDp).coerceAtLeast(1), palette.accentPrimary)
        }
    }

    fun counterCoreButton(context: Context, palette: ThemePalette, strokeDp: Float = 2f): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(palette.accentBright, palette.accentPrimary, palette.accentDark)
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(context, strokeDp).coerceAtLeast(1), palette.accentBright)
        }
    }

    fun smallRoundButton(context: Context, palette: ThemePalette): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(palette.smallBtnBg)
            setStroke(dp(context, 1.2f).coerceAtLeast(1), palette.accentPrimary)
        }
    }

    fun bubbleOuterRing(context: Context, palette: ThemePalette, counterShape: CounterShape = CounterShape.CLASSIC): GradientDrawable {
        return GradientDrawable().apply {
            if (counterShape == CounterShape.SQUIRCLE) {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(context, 18f).toFloat()
            } else {
                shape = GradientDrawable.OVAL
            }
            setColor(palette.ringOuter)
            setStroke(dp(context, 2f).coerceAtLeast(1), palette.accentBright)
        }
    }

    fun bubbleCore(context: Context, palette: ThemePalette, counterShape: CounterShape = CounterShape.CLASSIC): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(palette.shellTop, palette.lcdBottom)
        ).apply {
            if (counterShape == CounterShape.SQUIRCLE) {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(context, 14f).toFloat()
            } else {
                shape = GradientDrawable.OVAL
            }
            setStroke(dp(context, 1.2f).coerceAtLeast(1), palette.accentPrimary)
        }
    }

    fun applyProgressBarTheme(context: Context, bar: ProgressBar, palette: ThemePalette, cornerDp: Float = 5f) {
        val radius = dp(context, cornerDp).toFloat()
        val background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(Color.parseColor("#252C28"))
        }
        val progressShape = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(palette.accentDark, palette.accentPrimary, palette.accentBright)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
        }
        val progressClip = ClipDrawable(progressShape, Gravity.START, ClipDrawable.HORIZONTAL)
        val layers = LayerDrawable(arrayOf(background, progressClip)).apply {
            setId(0, android.R.id.background)
            setId(1, android.R.id.progress)
        }
        bar.progressDrawable = layers
    }
}
