package com.kirinyt.app.ui.player

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Android Views implementation of Next Player's vertical volume/brightness and
 * two-finger zoom/pan gestures. This operates on the video-surface container
 * only: player controls and both chapter-storyboard strips are untouched.
 *
 * Upstream reference: anilbeesetti/nextplayer (GPL-3.0), PlayerGestures,
 * VolumeAndBrightnessGestureState and VideoZoomAndContentScaleState.
 */
internal class KirinPlayerGestureController(
    private val activity: Activity,
    private val touchLayer: View,
    private val videoSurface: View,
    feedbackHost: FrameLayout,
    private val prefs: SharedPreferences,
    private val isEnabled: () -> Boolean,
    private val onSingleTap: () -> Unit,
    private val onDoubleTap: (leftHalf: Boolean) -> Unit,
) {
    private enum class VerticalSide { BRIGHTNESS, VOLUME }

    private class Meter(
        val root: LinearLayout,
        val label: TextView,
        val bar: FrameLayout,
        val fill: View,
    )

    private val audioManager =
        activity.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val handler = Handler(Looper.getMainLooper())
    private val touchSlop = ViewConfiguration.get(activity).scaledTouchSlop * 1.4f
    private val leftMeter = createMeter(feedbackHost, Gravity.START, "Brightness")
    private val rightMeter = createMeter(feedbackHost, Gravity.END, "Volume")
    private val zoomLabel = TextView(activity).apply {
        textSize = 15f
        setTextColor(Color.WHITE)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        gravity = Gravity.CENTER
        setPadding(dp(18), dp(9), dp(18), dp(9))
        background = roundedBackground()
        visibility = View.GONE
        isClickable = false
        isFocusable = false
    }.also { view ->
        feedbackHost.addView(view, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER_HORIZONTAL or Gravity.TOP,
        ).apply { topMargin = dp(88) })
    }
    private val hideFeedback = Runnable { hideMeters() }

    private var startX = 0f
    private var startY = 0f
    private var startPercent = 0f
    private var activeVertical: VerticalSide? = null
    private var multiTouch = false
    private var lastCenterX = 0f
    private var lastCenterY = 0f
    private var zoom = 1f
    private var panX = 0f
    private var panY = 0f
    private var originalWindowBrightness: Float? = null

    private val taps = GestureDetector(activity, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            if (isEnabled()) onSingleTap()
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (isEnabled() && prefs.getBoolean("np_gestures_enabled", true) && prefs.getBoolean("np_gesture_double_tap", true)) onDoubleTap(e.x < touchLayer.width / 2f)
            return true
        }
    })

    private val scaler = ScaleGestureDetector(
        activity, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean =
                isEnabled() && prefs.getBoolean("np_gesture_zoom", true)

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                if (!isEnabled() || !prefs.getBoolean("np_gesture_zoom", true)) return false
                val priorZoom = zoom
                zoom = (zoom * detector.scaleFactor).coerceIn(0.25f, 4f)
                if (abs(zoom - priorZoom) < 0.0001f) return true

                // Anchor the scaling around the fingers, not the entire overlay.
                val ratio = zoom / priorZoom
                val centerX = videoSurface.width / 2f
                val centerY = videoSurface.height / 2f
                panX = panX * ratio + (detector.focusX - centerX) * (1f - ratio)
                panY = panY * ratio + (detector.focusY - centerY) * (1f - ratio)
                applyTransform()
                showZoom()
                return true
            }
        },
    )

    init {
        touchLayer.setOnTouchListener { _, event -> onTouch(event) }
    }

    private fun dp(value: Int) =
        (value * activity.resources.displayMetrics.density + 0.5f).toInt()

    private fun roundedBackground() = GradientDrawable().apply {
        setColor(Color.argb(218, 24, 27, 34))
        cornerRadius = dp(20).toFloat()
    }

    private fun createMeter(host: FrameLayout, gravity: Int, title: String): Meter {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            this.gravity = Gravity.CENTER
            background = roundedBackground()
            setPadding(dp(12), dp(12), dp(12), dp(12))
            visibility = View.GONE
            isClickable = false
            isFocusable = false
        }
        val value = TextView(activity).apply {
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(Color.WHITE)
            this.gravity = Gravity.CENTER
            text = "0%"
            contentDescription = title
        }
        root.addView(value, LinearLayout.LayoutParams(dp(52), dp(34)))
        val track = FrameLayout(activity).apply {
            background = GradientDrawable().apply {
                setColor(Color.rgb(63, 68, 76))
                cornerRadius = dp(9).toFloat()
            }
            clipToOutline = true
        }
        val fill = View(activity).apply {
            background = GradientDrawable().apply {
                setColor(Color.rgb(163, 234, 211))
                cornerRadius = dp(9).toFloat()
            }
        }
        track.addView(fill, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, 0, Gravity.BOTTOM,
        ))
        root.addView(track, LinearLayout.LayoutParams(dp(20), dp(114)))
        root.addView(TextView(activity).apply {
            text = title
            textSize = 10f
            this.gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
        }, LinearLayout.LayoutParams(dp(64), dp(32)))
        host.addView(root, FrameLayout.LayoutParams(
            dp(88), dp(210), Gravity.CENTER_VERTICAL or gravity,
        ).apply {
            if (gravity == Gravity.START) leftMargin = dp(13) else rightMargin = dp(13)
        })
        return Meter(root, value, track, fill)
    }

    private fun showMeter(side: VerticalSide, value: Int) {
        handler.removeCallbacks(hideFeedback)
        val meter = if (side == VerticalSide.BRIGHTNESS) leftMeter else rightMeter
        val other = if (side == VerticalSide.BRIGHTNESS) rightMeter else leftMeter
        other.root.visibility = View.GONE
        zoomLabel.visibility = View.GONE
        meter.root.visibility = View.VISIBLE
        val percent = value.coerceIn(0, 100)
        meter.label.text = percent.toString() + "%"
        meter.bar.post {
            if (meter.root.visibility != View.VISIBLE) return@post
            val params = meter.fill.layoutParams as FrameLayout.LayoutParams
            params.height = (meter.bar.height * percent / 100f).roundToInt()
            meter.fill.layoutParams = params
        }
    }

    private fun showZoom() {
        handler.removeCallbacks(hideFeedback)
        leftMeter.root.visibility = View.GONE
        rightMeter.root.visibility = View.GONE
        zoomLabel.text = "Zoom " + ((zoom * 100f).roundToInt() / 100f).toString() + "x"
        zoomLabel.visibility = View.VISIBLE
    }

    private fun hideMeters() {
        leftMeter.root.visibility = View.GONE
        rightMeter.root.visibility = View.GONE
        zoomLabel.visibility = View.GONE
    }

    private fun hideLater() {
        handler.removeCallbacks(hideFeedback)
        handler.postDelayed(hideFeedback, 1000L)
    }

    private fun systemVolumePercent(): Float {
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / maxVolume
    }

    private fun brightnessPercent(): Float {
        val value = activity.window.attributes.screenBrightness
        if (value >= 0f) return value.coerceIn(0f, 1f) * 100f
        val systemBrightness = Settings.System.getInt(
            activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128,
        )
        return systemBrightness.coerceIn(0, 255) * 100f / 255f
    }

    private fun startVertical(side: VerticalSide) {
        val setting = if (side == VerticalSide.BRIGHTNESS)
            "np_gesture_brightness" else "np_gesture_volume"
        if (!prefs.getBoolean(setting, true)) return
        activeVertical = side
        startPercent = if (side == VerticalSide.BRIGHTNESS) {
            if (originalWindowBrightness == null)
                originalWindowBrightness = activity.window.attributes.screenBrightness
            brightnessPercent()
        } else systemVolumePercent()
    }

    private fun updateVertical(y: Float) {
        val side = activeVertical ?: return
        val range = max(1, touchLayer.height).toFloat()
        val percentage = (startPercent + (startY - y) * 100f / range)
            .coerceIn(0f, 100f)
        if (side == VerticalSide.BRIGHTNESS) {
            val attributes = activity.window.attributes
            attributes.screenBrightness = (percentage / 100f).coerceIn(0.01f, 1f)
            activity.window.attributes = attributes
        } else {
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val level = (percentage * maxVolume / 100f).roundToInt()
                .coerceIn(0, maxVolume)
            // Match Next Player: gesture controls the MUSIC stream, not
            // VidKirin's saved per-engine default-volume preference.
            runCatching {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0)
            }
        }
        showMeter(side, percentage.roundToInt())
    }

    private fun applyTransform() {
        val w = videoSurface.width.toFloat()
        val h = videoSurface.height.toFloat()
        if (w <= 0f || h <= 0f) return
        val maxX = abs(zoom - 1f) * w / 2f
        val maxY = abs(zoom - 1f) * h / 2f
        panX = panX.coerceIn(-maxX, maxX)
        panY = panY.coerceIn(-maxY, maxY)
        videoSurface.pivotX = w / 2f
        videoSurface.pivotY = h / 2f
        videoSurface.scaleX = zoom
        videoSurface.scaleY = zoom
        videoSurface.translationX = panX
        videoSurface.translationY = panY
    }

    private fun onTouch(event: MotionEvent): Boolean {
        if (!isEnabled()) {
            if (event.actionMasked == MotionEvent.ACTION_UP ||
                event.actionMasked == MotionEvent.ACTION_CANCEL) {
                activeVertical = null
                multiTouch = false
                hideLater()
            }
            return true
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                scaler.onTouchEvent(event)
                startX = event.x
                startY = event.y
                activeVertical = null
                multiTouch = false
                taps.onTouchEvent(event)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                multiTouch = true
                activeVertical = null
                lastCenterX = (event.getX(0) + event.getX(1)) / 2f
                lastCenterY = (event.getY(0) + event.getY(1)) / 2f
                scaler.onTouchEvent(event)
                // A pinch must never turn into a delayed single tap.
                val cancel = MotionEvent.obtain(event)
                cancel.action = MotionEvent.ACTION_CANCEL
                taps.onTouchEvent(cancel)
                cancel.recycle()
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2) {
                    scaler.onTouchEvent(event)
                    val centerX = (event.getX(0) + event.getX(1)) / 2f
                    val centerY = (event.getY(0) + event.getY(1)) / 2f
                    if (prefs.getBoolean("np_gesture_pan", true) && zoom > 1f &&
                        lastCenterX != 0f && lastCenterY != 0f) {
                        panX += centerX - lastCenterX
                        panY += centerY - lastCenterY
                        applyTransform()
                    }
                    lastCenterX = centerX
                    lastCenterY = centerY
                } else if (!multiTouch) {
                    val dx = event.x - startX
                    val dy = event.y - startY
                    if (activeVertical == null &&
                        abs(dy) > touchSlop && abs(dy) > abs(dx) * 1.2f) {
                        startVertical(if (startX < touchLayer.width / 2f)
                            VerticalSide.BRIGHTNESS else VerticalSide.VOLUME)
                        if (activeVertical != null) {
                            val cancel = MotionEvent.obtain(event)
                            cancel.action = MotionEvent.ACTION_CANCEL
                            taps.onTouchEvent(cancel)
                            cancel.recycle()
                        }
                    }
                    if (activeVertical != null) updateVertical(event.y)
                    else taps.onTouchEvent(event)
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                scaler.onTouchEvent(event)
                // Rebase the two-finger center after the pointer count changes.
                lastCenterX = 0f
                lastCenterY = 0f
            }
            MotionEvent.ACTION_UP -> {
                scaler.onTouchEvent(event)
                if (!multiTouch && activeVertical == null) taps.onTouchEvent(event)
                if (multiTouch || activeVertical != null) hideLater()
                activeVertical = null
                multiTouch = false
            }
            MotionEvent.ACTION_CANCEL -> {
                scaler.onTouchEvent(event)
                activeVertical = null
                multiTouch = false
                hideLater()
            }
        }
        return true
    }

    /** Called only for a different media URI or a screen rotation. */
    fun resetZoom() {
        zoom = 1f
        panX = 0f
        panY = 0f
        videoSurface.scaleX = 1f
        videoSurface.scaleY = 1f
        videoSurface.translationX = 0f
        videoSurface.translationY = 0f
        hideMeters()
    }

    /** This player shares an Activity with Home, so restore the system preset. */
    fun onPlayerHidden() {
        handler.removeCallbacks(hideFeedback)
        hideMeters()
        originalWindowBrightness?.let { previous ->
            val attributes = activity.window.attributes
            attributes.screenBrightness = previous
            activity.window.attributes = attributes
            originalWindowBrightness = null
        }
    }

    fun dispose() {
        onPlayerHidden()
        touchLayer.setOnTouchListener(null)
    }
}



/**
 * Transparent Compose-hosted touch layer. Its controls are drawn by Compose above it.
 */
internal class KirinPlayerGestureLayer(
    context: Context,
    activity: Activity,
    videoSurface: View,
    feedbackHost: FrameLayout,
    prefs: SharedPreferences,
    initiallyEnabled: Boolean,
    onSingleTap: () -> Unit,
    onDoubleTap: (leftHalf: Boolean) -> Unit,
) : FrameLayout(context) {
    private var gesturesEnabled = initiallyEnabled
    private val controller = KirinPlayerGestureController(
        activity = activity,
        touchLayer = this,
        videoSurface = videoSurface,
        feedbackHost = feedbackHost,
        prefs = prefs,
        isEnabled = { gesturesEnabled },
        onSingleTap = onSingleTap,
        onDoubleTap = onDoubleTap,
    )

    init {
        setBackgroundColor(Color.TRANSPARENT)
        isClickable = true
    }

    fun updateGesturesEnabled(enabled: Boolean) {
        gesturesEnabled = enabled
    }

    fun resetZoom() {
        controller.resetZoom()
    }

    override fun onDetachedFromWindow() {
        controller.dispose()
        super.onDetachedFromWindow()
    }
}
