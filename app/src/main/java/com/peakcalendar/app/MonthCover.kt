package com.peakcalendar.app

import android.content.Context
import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.TextView
import android.text.Layout
import java.time.YearMonth
import kotlin.math.min
import kotlin.math.roundToInt

/** The scenery and lettering keep their display lists while the small motif layer animates. */
internal class MonthCover(
    context: Context, style: CalendarStyle, month: YearMonth, year: String, period: String
) : FrameLayout(context) {
    private val scene = SeasonIllustration(context, style, month.month)
    private val motion = MonthMotion(context, scene)
    private var showingPhoto = false
    val yearLabel = context.label(year, 13, scene.yearInk).apply {
        typeface = resources.getFont(R.font.rubik_medium)
        letterSpacing = .10f
    }
    private val titleLabel = context.label(period, 34, scene.titleInk).apply {
        id = R.id.period
        typeface = resources.getFont(R.font.rubik_bold)
        letterSpacing = -.015f
    }
    private val preferredTitleSize = titleLabel.textSize
    private val preferredYearSize = yearLabel.textSize
    private val yearBounds = Rect()
    private val titleBounds = Rect()

    init {
        background = context.shape(scene.sky, style.radius - 2)
        clipToOutline = true
        isFocusable = true
        contentDescription = "$period, $year"
        if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        val landscape = object : View(context) {
            init {
                // Rasterize the static curves once with coverage antialiasing. The moving
                // motifs stay on a separate layer and never invalidate this backing image.
                setLayerType(LAYER_TYPE_SOFTWARE, null)
                importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            override fun onDraw(canvas: Canvas) {
                if (height > 0) inScene(canvas) { w -> scene.landscape(canvas, w) }
            }
        }
        addView(landscape, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(motion, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val slides = if (BuildConfig.DEBUG && context is MainActivity &&
            context.getSharedPreferences("appearance", 0).getBoolean(MonthSlideshow.PREF, false)) {
            MonthSlideshow(context, month) { photo, canAdvance ->
                showingPhoto = photo != null
                landscape.visibility = if (showingPhoto) GONE else VISIBLE
                motion.visibility = landscape.visibility
                val ink = if (showingPhoto) android.graphics.Color.WHITE else null
                yearLabel.setTextColor(ink ?: scene.yearInk)
                titleLabel.setTextColor(ink ?: scene.titleInk)
                isClickable = !showingPhoto || canAdvance
                contentDescription = if (photo == null) "$period, $year" else
                    "$period, $year. " + context.getString(R.string.photo_label, context.calendarDate(photo.day))
            }.also { addView(it, LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT) }
        } else null
        onCalendarClick { if (showingPhoto) slides?.advance() else motion.accent() }
        for (label in arrayOf(yearLabel, titleLabel)) {
            label.setSingleLine()
            label.gravity = Gravity.START or Gravity.TOP
            label.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            addView(label, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }
    }

    fun setEventCoverage(fraction: Float) {
        yearLabel.alpha = 1f - fraction
        titleLabel.alpha = 1f - fraction
        importantForAccessibility = if (fraction == 1f) IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            else IMPORTANT_FOR_ACCESSIBILITY_AUTO
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        if (isClickable) info.addAction(AccessibilityNodeInfo.AccessibilityAction(
            AccessibilityNodeInfo.ACTION_CLICK, context.getString(
                if (showingPhoto) R.string.next_banner_photo else R.string.animate_month)))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val inset = (min(height / 120f, width / 384f) * 15f).roundToInt()
        val available = (width * LABEL_END - inset).coerceAtLeast(1f)
        fun sizeLabel(label: TextView, preferredSize: Float, bounds: Rect) {
            val paint = label.paint
            val currentSize = paint.textSize
            val widthInEm = Layout.getDesiredWidth(label.text, paint) / currentSize
            val limit = if (label === titleLabel) .31f else .125f
            val size = minOf(preferredSize, height * limit,
                (available - 2f) / widthInEm.coerceAtLeast(.01f)).coerceAtLeast(1f)
            if (label.textSize != size) label.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
            paint.getTextBounds(label.text.toString(), 0, label.text.length, bounds)
            val params = label.layoutParams as LayoutParams
            params.width = available.toInt().coerceAtLeast(1)
        }
        sizeLabel(yearLabel, preferredYearSize, yearBounds)
        sizeLabel(titleLabel, preferredTitleSize, titleBounds)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        val unit = min(height / 120f, width / 384f)
        val gutter = (15f * unit).roundToInt()
        val titleBaseline = (height * .509f).roundToInt()
        val yearBaseline = titleBaseline + titleBounds.top - (8f * unit).roundToInt() - yearBounds.bottom
        fun align(label: TextView, bounds: Rect, baseline: Int) {
            // Align the ink, including the different side bearings of "1", "J", "O", etc.
            val x = if (layoutDirection == View.LAYOUT_DIRECTION_RTL) {
                val advance = Layout.getDesiredWidth(label.text, label.paint)
                width - gutter - label.measuredWidth + (advance - bounds.right).roundToInt()
            } else gutter - bounds.left
            val y = baseline - label.baseline
            label.layout(x, y, x + label.measuredWidth, y + label.measuredHeight)
        }
        align(yearLabel, yearBounds, yearBaseline)
        align(titleLabel, titleBounds, titleBaseline)
    }

    companion object {
        // All scenes reserve the upper start edge of the card for the date.
        const val LABEL_END = .535f
    }
}

private inline fun View.inScene(canvas: Canvas, draw: (Float) -> Unit) {
    // Extend the sky on tall covers so linked parts stay together at large font scales.
    val scale = min(height / 120f, width / 384f)
    if (scale <= 0f) return
    canvas.save()
    canvas.translate(0f, height - 120f * scale)
    if (layoutDirection == View.LAYOUT_DIRECTION_RTL) {
        canvas.translate(width.toFloat(), 0f)
        canvas.scale(-1f, 1f)
    }
    canvas.scale(scale, scale)
    draw(maxOf(384f, width / scale))
    canvas.restore()
}

private class MonthMotion(context: Context, private val scene: SeasonIllustration) :
    View(context), ViewTreeObserver.OnScrollChangedListener {
    private val visibleBounds = Rect()
    private val frame = Runnable { invalidate() }
    private var aggregated = false
    private var playing = false
    private var elapsed = 0L
    private var started = 0L
    private var pulseStart = -1L
    private var initialStrength = 0f
    private var durationScale = 1f
    private val settings = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = readSettings()
    }

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnScrollChangedListener(this)
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, settings)
        readSettings()
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnScrollChangedListener(this)
        context.contentResolver.unregisterContentObserver(settings)
        setPlaying(false)
        super.onDetachedFromWindow()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        aggregated = isVisible
        updatePlayback()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w > 0 && h > 0) scene.prepareMotifs(min(h / 120f, w / 384f) * 1.25f)
        updatePlayback()
    }
    override fun onScrollChanged() = updatePlayback()

    private fun readSettings() {
        setPlaying(false)
        durationScale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        updatePlayback()
    }

    private fun updatePlayback() = setPlaying(aggregated && isAttachedToWindow && durationScale > 0f &&
        context.getSharedPreferences("appearance", 0).getBoolean("motion", true) &&
        context.motionAllowed() && getLocalVisibleRect(visibleBounds))

    private fun setPlaying(next: Boolean) {
        if (playing == next) return
        val now = SystemClock.uptimeMillis()
        if (next) started = now else {
            elapsed = sceneTime(now) % scene.duration
            pulseStart = -1L
        }
        playing = next
        removeCallbacks(frame)
        invalidate()
    }

    private fun sceneTime(now: Long) = elapsed + if (playing) ((now - started) / durationScale).toLong() else 0L

    private fun strength(now: Long): Float {
        if (pulseStart < 0) return 0f
        val t = ((now - pulseStart) / (1800f * durationScale)).coerceIn(0f, 1f)
        val rising = t < .40f
        val u = if (rising) t / .40f else (1f - t) / .60f
        val smooth = u * u * (3f - 2f * u)
        return if (rising) initialStrength + (1f - initialStrength) * smooth else smooth
    }

    fun accent() {
        if (!playing) return
        val now = SystemClock.uptimeMillis()
        initialStrength = strength(now)
        pulseStart = now
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (height == 0) return
        val now = SystemClock.uptimeMillis()
        val phase = (sceneTime(now) % scene.duration).toFloat() / scene.duration
        inScene(canvas) { w -> scene.motifs(canvas, w, phase, strength(now)) }
        if (playing) {
            removeCallbacks(frame)
            postOnAnimationDelayed(frame, 36L)
        }
    }
}
