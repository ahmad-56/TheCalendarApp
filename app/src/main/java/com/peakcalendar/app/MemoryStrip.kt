package com.peakcalendar.app

import android.annotation.SuppressLint
import android.view.Gravity
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import kotlin.math.roundToInt

/** Snap a thumbnail to the center. Only the visible range and its neighbors need views. */
@SuppressLint("ViewConstructor")
internal class MemoryStrip(
    private val host: MainActivity,
    private val style: CalendarStyle,
    private val photos: List<Memory>,
    initial: Int,
    private val selected: (Int) -> Unit
) : HorizontalScrollView(host) {
    private val step = host.dp(64)
    private val size = host.dp(58)
    // Turn logical indices into physical positions once, including in RTL layouts.
    private val track = FrameLayout(host).apply { layoutDirection = LAYOUT_DIRECTION_LTR }
    private val visible = mutableMapOf<Int, ImageView>()
    private var index = initial
    private var touch = false
    private var positioning = true
    private val snap = Runnable {
        if (touch || !isShown) return@Runnable
        val position = (scrollX.toFloat() / step).roundToInt().coerceIn(photos.indices)
        val target = physical(position)
        if (index != target) {
            calendarHaptic(android.view.HapticFeedbackConstants.CLOCK_TICK)
            selected(target)
        }
        center(target)
    }

    init {
        id = R.id.memory_strip
        contentDescription = host.getString(R.string.photo_strip)
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        addView(track, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
    }

    private fun physical(value: Int) =
        if (layoutDirection == LAYOUT_DIRECTION_RTL) photos.lastIndex - value else value

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        // HorizontalScrollView measures its child with an unspecified width. The
        // translated thumbnails need enough scroll range to center both end dates.
        val span = MeasureSpec.getSize(widthSpec) + step * photos.lastIndex
        if (track.minimumWidth != span) track.minimumWidth = span
        super.onMeasure(widthSpec, heightSpec)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (changed) {
            scrollTo(physical(index) * step, 0)
            positioning = false
            populate()
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touch = true
                positioning = false
                removeCallbacks(snap)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touch = false
                postDelayed(snap, 100)
            }
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onScrollChanged(x: Int, y: Int, oldX: Int, oldY: Int) {
        super.onScrollChanged(x, y, oldX, oldY)
        if (width == 0) return
        populate()
        if (positioning) {
            if (x == physical(index) * step) positioning = false
        } else if (!touch) {
            removeCallbacks(snap)
            postDelayed(snap, 90)
        }
    }

    fun center(target: Int) {
        removeCallbacks(snap)
        index = target
        val x = physical(index) * step
        positioning = scrollX != x
        if (android.animation.ValueAnimator.areAnimatorsEnabled() &&
            host.getSharedPreferences("appearance", 0).getBoolean("motion", true)) smoothScrollTo(x, 0)
        else scrollTo(x, 0)
        populate()
    }

    private fun populate() {
        val half = width / (2 * step) + 2
        val middle = scrollX / step
        val range = maxOf(0, middle - half)..minOf(photos.lastIndex, middle + half)
        for (key in visible.keys.toList()) {
            if (physical(key) !in range) track.removeView(visible.remove(key))
        }
        for (slot in range) {
            val i = physical(slot)
            val thumb = visible.getOrPut(i) {
                val entry = photos[i]
                val tile = ImageView(host).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = host.shape(style.surface, 10)
                    clipToOutline = true
                    isFocusable = true
                    contentDescription = host.calendarDate(entry.day, year = true)
                    onCalendarClick { selected(i); center(i) }
                }
                track.addView(tile, FrameLayout.LayoutParams(size, size, Gravity.CENTER_VERTICAL or Gravity.START))
                host.journalStore.image(entry, true) { if (tile.parent === track) tile.setImageBitmap(it) }
                tile
            }
            thumb.translationX = (width - size) / 2f + slot * step
            if (thumb.isSelected != (i == index) || thumb.tag == null) {
                thumb.tag = i
                thumb.isSelected = i == index
                thumb.foreground = if (i == index) host.shape(0, 10, style.highlight) else null
                thumb.scaleX = if (i == index) 1f else .86f
                thumb.scaleY = thumb.scaleX
                thumb.alpha = if (i == index) 1f else .82f
            }
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(snap)
        super.onDetachedFromWindow()
    }
}
