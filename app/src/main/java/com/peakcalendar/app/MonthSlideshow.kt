package com.peakcalendar.app

import android.animation.ValueAnimator
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageView
import java.time.YearMonth

/** Only the displayed month's metadata and the two sides of a crossfade are kept in memory. */
@android.annotation.SuppressLint("ViewConstructor")
internal class MonthSlideshow(
    host: MainActivity,
    private val month: YearMonth,
    private val onPhoto: (Memory?, Boolean) -> Unit
) : FrameLayout(host), ViewTreeObserver.OnScrollChangedListener {
    private val store = host.journalStore
    private val prefs = host.getSharedPreferences("appearance", 0)
    private val previous = layer()
    private val current = layer().apply { id = R.id.banner_image }
    private val bounds = Rect()
    private var items = emptyList<Memory>()
    private var selected = -1
    private var active = false
    private var visible = false
    private var dirty = true
    private var decoding = false
    @Volatile private var generation = 0
    private val next = Runnable { if (active && motionEnabled()) advance() }
    private val changed = {
        clearPhotos()
        if (active) loadMonth()
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        // The cover draws its own labels on top, anchored to the start edge.
        foreground = GradientDrawable(
            if (resources.configuration.layoutDirection == LAYOUT_DIRECTION_RTL)
                GradientDrawable.Orientation.RIGHT_LEFT else GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(0xB8000000.toInt(), 0x96000000.toInt(), 0x16000000)
        ).apply { alpha = 0 }
    }

    private fun layer() = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        this@MonthSlideshow.addView(this, LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        store.observePhotos(changed)
        viewTreeObserver.addOnScrollChangedListener(this)
    }

    override fun onDetachedFromWindow() {
        store.removePhotoObserver(changed)
        viewTreeObserver.removeOnScrollChangedListener(this)
        active = false
        clearPhotos()
        super.onDetachedFromWindow()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        updatePlayback()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        visible = isVisible
        updatePlayback()
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        updatePlayback()
    }

    override fun onScrollChanged() = updatePlayback()

    private fun updatePlayback() {
        val play = visible && isAttachedToWindow && hasWindowFocus() && getLocalVisibleRect(bounds)
        if (active == play) return
        active = play
        if (!active) {
            generation++
            decoding = false
            removeCallbacks(next)
            finishFade()
        } else if (dirty) loadMonth() else schedule()
    }

    private fun loadMonth() {
        val token = ++generation
        store.month(month) { photos ->
            if (token != generation) return@month
            items = photos.orEmpty().values.filter { it.day.canAddJournalPhoto() }.sortedByDescending { it.day }
            if (items.isEmpty()) dirty = false else advance()
        }
    }

    private fun motionEnabled() = prefs.getBoolean("motion", true) && ValueAnimator.areAnimatorsEnabled()

    private fun schedule() {
        removeCallbacks(next)
        if (active && items.size > 1 && motionEnabled()) postDelayed(next, INTERVAL)
    }

    fun advance() {
        if (!active || decoding || items.isEmpty()) return
        removeCallbacks(next)
        val target = (selected + 1) % items.size
        val photo = items[target]
        val token = ++generation
        decoding = true
        store.image(photo, false, { token == generation }, (width * 2).coerceIn(1024, 2048)) { image ->
            decoding = false
            if (image == null) {
                // Skip unreadable files once. An empty month keeps the seasonal artwork.
                items = items.filterNot { it.key == photo.key }
                if (target < selected) selected--
                when {
                    items.isEmpty() -> clearPhotos()
                    items.size == 1 && selected == 0 -> onPhoto(items[0], false)
                    else -> advance()
                }
                return@image
            }
            finishFade()
            val fade = selected >= 0 && motionEnabled()
            if (fade) previous.setImageDrawable(current.drawable)
            current.setImageBitmap(image)
            selected = target
            dirty = false
            foreground.alpha = 255
            onPhoto(photo, items.size > 1)
            if (fade) {
                current.alpha = 0f
                current.animate().alpha(1f).setDuration(420).withEndAction { previous.setImageDrawable(null) }.start()
            }
            schedule()
        }
    }

    private fun finishFade() {
        current.animate().cancel()
        current.alpha = 1f
        previous.setImageDrawable(null)
    }

    private fun clearPhotos() {
        generation++
        removeCallbacks(next)
        finishFade()
        current.setImageDrawable(null)
        foreground.alpha = 0
        selected = -1
        dirty = true
        decoding = false
        items = emptyList()
        onPhoto(null, false)
    }

    companion object {
        const val PREF = "monthSlideshow"
        const val INTERVAL = 6_000L
    }
}
