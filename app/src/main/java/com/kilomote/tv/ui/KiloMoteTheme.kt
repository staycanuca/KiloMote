package com.kilomote.tv.ui

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsetsController
import android.view.animation.OvershootInterpolator

data class Palette(
    val isDark: Boolean,
    val bg: Int,
    val surface: Int,
    val surfaceHigh: Int,
    val ink: Int,
    val inkMuted: Int,
    val accent: Int,
    val onAccent: Int,
    val danger: Int,
    val okGreen: Int,
    val border: Int
)

object KiloMoteTheme {

    const val PREF_LIGHT = "theme_light"
    const val PREF_DYNAMIC = "theme_dynamic"

    fun palette(context: Context): Palette {
        val prefs = context.getSharedPreferences("webos", Context.MODE_PRIVATE)
        val isLight = prefs.getBoolean(PREF_LIGHT, false)
        val useDynamic = prefs.getBoolean(PREF_DYNAMIC, true) && Build.VERSION.SDK_INT >= 31

        val accent = if (useDynamic && Build.VERSION.SDK_INT >= 31) {
            context.getColor(
                if (isLight) android.R.color.system_accent1_600 else android.R.color.system_accent1_200
            )
        } else {
            if (isLight) 0xFF00695B.toInt() else 0xFF8DE5CD.toInt()
        }

        val onAccent = if (isLight) Color.WHITE else 0xFF09251C.toInt()

        return if (isLight) {
            Palette(
                isDark = false,
                bg = 0xFFF2F6F4.toInt(),
                surface = 0xFFFFFFFF.toInt(),
                surfaceHigh = 0xFFDCEAE5.toInt(),
                ink = 0xFF102921.toInt(),
                inkMuted = 0xFF4F665D.toInt(),
                accent = accent,
                onAccent = onAccent,
                danger = 0xFFD32F2F.toInt(),
                okGreen = 0xFF2E7D32.toInt(),
                border = 0x1A000000
            )
        } else {
            Palette(
                isDark = true,
                bg = Color.BLACK,
                surface = 0xFF14221E.toInt(),
                surfaceHigh = 0xFF263A33.toInt(),
                ink = Color.WHITE,
                inkMuted = 0xFFACC2B7.toInt(),
                accent = accent,
                onAccent = onAccent,
                danger = 0xFFFFA598.toInt(),
                okGreen = 0xFF77D699.toInt(),
                border = 0x1FFFFFFF
            )
        }
    }

    fun applySystemBars(activity: Activity, p: Palette, padInsets: Boolean = true) {
        activity.setTheme(if (p.isDark) android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar)
        activity.window.decorView.setBackgroundColor(p.bg)
        @Suppress("DEPRECATION")
        run {
            activity.window.statusBarColor = p.bg
            activity.window.navigationBarColor = p.bg
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            activity.window.insetsController?.setSystemBarsAppearance(if (p.isDark) 0 else mask, mask)
            if (padInsets) activity.findViewById<View>(android.R.id.content)?.setOnApplyWindowInsetsListener { v, insets ->
                val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars())
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }
    }

    fun heading(context: Context, title: String, p: Palette) = android.widget.TextView(context).apply {
        text = title
        textSize = 32f
        letterSpacing = -0.035f
        typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        setTextColor(p.ink)
        setPadding(0, 0, 0, dp(context, 12))
        if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
    }

    fun rippleSurface(fill: Int, radiusPx: Float, rippleColor: Int, strokePx: Int = 0, strokeColor: Int = 0): Drawable {
        val shape = GradientDrawable().apply {
            cornerRadius = radiusPx
            setColor(fill)
            if (strokePx > 0) setStroke(strokePx, strokeColor)
        }
        return RippleDrawable(ColorStateList.valueOf(rippleColor), shape, shape)
    }

    fun circleSurface(fill: Int, rippleColor: Int, strokePx: Int = 0, strokeColor: Int = 0): Drawable {
        val shape = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fill)
            if (strokePx > 0) setStroke(strokePx, strokeColor)
        }
        return RippleDrawable(ColorStateList.valueOf(rippleColor), shape, shape)
    }

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun dpf(context: Context, value: Float): Float =
        value * context.resources.displayMetrics.density

    fun View.enableExpressivePress(scaleTo: Float = 0.94f) {
        val interp = OvershootInterpolator(1.6f)
        setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(scaleTo).scaleY(scaleTo).setDuration(35).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(90).setInterpolator(interp).start()
                }
            }
            false
        }
    }

    fun haptic(v: View) {
        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
}
