package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.os.Bundle
import android.view.*
import android.widget.*
import java.time.LocalDate
import kotlin.math.abs

internal fun MainActivity.viewMemory(day: LocalDate) {
    if (fragmentManager.findFragmentByTag("photo") == null)
        MemoryViewer().apply { arguments = Bundle().apply { putString("day", day.toString()) } }
            .show(fragmentManager, "photo")
}

internal fun MainActivity.fullPage(style: CalendarStyle, page: View): Dialog =
    Dialog(this, if (style.dark) android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar)
        .apply {
            val container = FrameLayout(this@fullPage).apply {
                fitsSystemWindows = true
                setBackgroundColor(style.paper)
                addView(page, -1, -1)
            }
            setContentView(container)
            window?.setLayout(-1, -1)
            container.post { window?.applyCalendarBars(style) }
        }

@Suppress("DEPRECATION")
class MemoryViewer : DialogFragment() {
    private lateinit var day: LocalDate
    private lateinit var page: LinearLayout
    private lateinit var frame: PortraitFrame
    private lateinit var strip: MemoryStrip
    private lateinit var position: TextView
    private lateinit var style: CalendarStyle
    private var photos = emptyList<Memory>()
    private var index = 0
    private val host get() = activity as MainActivity
    private var menu: PopupWindow? = null
    private var request = 0
    @Volatile private var imageRequest = 0

    override fun onCreateDialog(saved: Bundle?): Dialog {
        day = LocalDate.parse((saved ?: arguments).getString("day"))
        style = host.currentCalendarStyle()
        page = host.stack(16)
        page.addView(host.label(getString(R.string.journal_loading), 16, style.ink).apply {
            gravity = Gravity.CENTER
        }, -1, -1)
        val dialog = host.fullPage(style, page)
        reload()
        return dialog
    }

    internal fun reload() {
        val token = ++request
        host.journalStore.memories { list ->
            if (!isAdded || token != request) return@memories
            val start = list?.indexOfFirst { it.day == day } ?: -1
            if (list == null || start < 0) {
                dismissAllowingStateLoss()
                return@memories
            }
            photos = list
            buildViewer(start)
            select(start)
        }
    }

    private fun buildViewer(start: Int) = with(host) {
        page.removeAllViews()
        val wide = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        page.orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        val controls = if (wide) stack(8).apply { gravity = Gravity.CENTER_VERTICAL } else page
        val header = line().apply {
            addView(arrowButton(style, R.string.back_peak) { dismiss() }, dp(48), dp(48))
            grow(label(getString(R.string.photo_frame), 20, style.ink, true), 10)
            lateinit var pencil: ImageButton
            pencil = journalIcon(style, R.drawable.photo_pencil, R.string.photo_edit, style.tileOne) {
                editMenu(pencil, photos[index])
            }.apply { id = R.id.memory_edit }
            addView(pencil, dp(48), dp(48))
            addView(trashAction(style) { confirmDelete(photos[index]) }.apply {
                contentDescription = getString(R.string.photo_remove)
            }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(8) })
        }
        controls.addView(header)
        frame = PortraitFrame(host, style, ::move)
        frame.accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(view: View, info: android.view.accessibility.AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(view, info)
                if (index > 0) info.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(
                    R.id.memory_previous, getString(R.string.photo_prev)))
                if (index < photos.lastIndex) info.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(
                    R.id.memory_next, getString(R.string.photo_next)))
            }

            override fun performAccessibilityAction(view: View, action: Int, args: Bundle?): Boolean = when (action) {
                R.id.memory_previous -> { move(-1); true }
                R.id.memory_next -> { move(1); true }
                else -> super.performAccessibilityAction(view, action, args)
            }
        }
        val stage = FrameLayout(host).apply {
            addView(frame, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        }
        if (wide) {
            page.addView(stage, LinearLayout.LayoutParams(0, -1, 1f))
            page.addView(controls, LinearLayout.LayoutParams(0, -1, 1.35f))
        } else page.addView(stage, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            topMargin = dp(12)
            bottomMargin = dp(8)
        })
        strip = MemoryStrip(host, style, photos, start, ::select)
        controls.addView(strip, LinearLayout.LayoutParams(-1, dp(76)).apply { if (wide) topMargin = dp(18) })
        position = label("", 14, style.muted, true).apply {
            id = R.id.memory_position
            gravity = Gravity.CENTER
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        controls.addView(position, -1, -2)
    }

    private fun move(step: Int) {
        val target = index + step
        if (target !in photos.indices) return
        page.calendarHaptic()
        select(target)
        strip.center(target)
    }

    private fun select(target: Int) {
        val current = photos[target]
        index = target
        day = current.day
        val token = ++imageRequest
        position.text = getString(R.string.photo_position, target + 1, photos.size)
        val screen = host
        val photo = frame.bind(current) { showCaption(current) }
        val valid = { token == imageRequest }
        screen.journalStore.image(current, true, valid) { if (it != null) photo.setImageBitmap(it) }
        screen.journalStore.image(current, false, valid) { image ->
            if (image != null) photo.setImageBitmap(image) else screen.showError(R.string.photo_error)
        }
    }

    private fun showCaption(item: Memory) = with(host) {
        calendarPopup(this, style, calendarDate(item.day, year = true),
            label(item.caption, 16, style.ink).apply { setPadding(dp(6), dp(14), dp(6), dp(14)) },
            R.string.photo_caption) { editCaption(item) }.show()
    }

    private fun editCaption(item: Memory) = with(host) {
        val edit = peakInput(style, R.string.photo_hint, item.caption).apply {
            setSingleLine(false)
            maxLines = 6
            filters = arrayOf(android.text.InputFilter.LengthFilter(500))
        }
        calendarPopup(this, style, getString(R.string.photo_caption), edit, R.string.save) {
            updatePhoto(item.day, null, edit.text.toString().trim())
        }.show()
    }

    private fun editMenu(anchor: View, item: Memory) = with(host) {
        val content = stack(6).apply { background = panel(style, style.surface, 14) }
        val menuWidth = dp((200 * resources.configuration.fontScale.coerceAtLeast(1f)).toInt())
        val popup = PopupWindow(content, minOf(menuWidth, page.width - dp(32)), -2, true).apply {
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
            isOutsideTouchable = true
        }
        fun action(label: Int, icon: Int, click: () -> Unit) {
            content.addView(peakButton(style, getString(label)) {
                popup.dismiss()
                click()
            }.apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                compoundDrawablePadding = dp(10)
                setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
                compoundDrawableTintList = android.content.res.ColorStateList.valueOf(style.ink)
                background = ripple(style, 0, 8)
            })
        }
        action(R.string.photo_caption, R.drawable.photo_pencil) { editCaption(item) }
        if (item.day.canAddJournalPhoto()) {
            content.addView(View(this).apply { setBackgroundColor(style.rule) }, -1, dp(1))
            action(R.string.photo_replace, R.drawable.photo_landscape) { pickPhoto(item.day) }
        }
        menu = popup
        popup.showAsDropDown(anchor, 0, dp(5), Gravity.END)
    }

    private fun confirmDelete(item: Memory) = with(host) {
        calendarPopup(this, style, getString(R.string.photo_remove), stack(14).apply {
            addView(label(getString(R.string.photo_confirm), 16, style.ink))
        }, R.string.photo_remove) { updatePhoto(item.day, null, null) }.show()
    }

    override fun onDismiss(dialog: android.content.DialogInterface) {
        super.onDismiss(dialog)
        val activity = activity as? MainActivity ?: return
        if (isAdded && !activity.isChangingConfigurations && !activity.isFinishing) activity.openJournal(day)
    }

    override fun onDestroyView() {
        request++
        imageRequest++
        menu?.dismiss()
        menu = null
        super.onDestroyView()
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("day", day.toString())
    }
}

/** The frame depends only on available screen space, never on bitmap dimensions. */
@android.annotation.SuppressLint("ViewConstructor")
private class PortraitFrame(
    private val host: MainActivity, private val style: CalendarStyle, private val move: (Int) -> Unit
) : FrameLayout(host) {
    private var downX = 0f
    private var downY = 0f
    private var sliding = false

    init {
        id = R.id.memory_frame
        background = host.shape(style.surface, 16)
        clipToOutline = true
        foreground = host.shape(0, 16, style.edge)
        isFocusable = true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val unit = minOf(MeasureSpec.getSize(widthMeasureSpec) / 4, MeasureSpec.getSize(heightMeasureSpec) / 5)
        super.onMeasure(MeasureSpec.makeMeasureSpec(4 * unit, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(5 * unit, MeasureSpec.EXACTLY))
    }

    fun bind(item: Memory, readCaption: () -> Unit): ImageView {
        removeAllViews()
        val photo = ImageView(host).apply {
            id = R.id.memory_image
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = host.getString(R.string.photo_label, host.calendarDate(item.day, year = true))
        }
        addView(photo, -1, -1)
        val overlay = host.memoryOverlay(item, compact = false)
        if (item.caption.isNotEmpty()) {
            overlay.isFocusable = true
            overlay.onCalendarClick(readCaption)
            overlay.tooltipText = host.getString(R.string.caption_more)
        }
        addView(overlay, LayoutParams(-1, -2, Gravity.BOTTOM))
        val expand = { showFullPhoto(photo) }
        addView(host.journalIcon(style, R.drawable.photo_expand, R.string.photo_expand, style.surface, expand).apply { id = R.id.memory_expand },
            LayoutParams(host.dp(48), host.dp(48), Gravity.TOP or Gravity.END).apply {
                topMargin = host.dp(12)
                marginEnd = host.dp(12)
            })
        onCalendarClick(expand)
        return photo
    }

    private fun showFullPhoto(photo: ImageView) {
        val image = photo.drawable ?: return
        val canvas = FrameLayout(host).apply { setBackgroundColor(android.graphics.Color.BLACK) }
        val viewer = host.fullPage(CalendarStyle.MIDNIGHT, canvas)
        canvas.addView(ImageView(host).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = photo.contentDescription
            setImageDrawable(image)
            onCalendarClick { viewer.dismiss() }
        }, -1, -1)
        canvas.addView(host.arrowButton(style, R.string.back_peak) { viewer.dismiss() },
            LayoutParams(host.dp(48), host.dp(48), Gravity.TOP or Gravity.START).apply {
                marginStart = host.dp(12)
                topMargin = host.dp(12)
            })
        viewer.show()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            downX = event.x
            downY = event.y
            sliding = false
        }
        val dx = event.x - downX
        if (event.actionMasked == MotionEvent.ACTION_MOVE && !sliding &&
            abs(dx) > host.dp(15) && abs(dx) > abs(event.y - downY) * 1.5f) {
            sliding = true
            val cancel = MotionEvent.obtain(event)
            cancel.action = MotionEvent.ACTION_CANCEL
            super.dispatchTouchEvent(cancel)
            cancel.recycle()
        }
        if (!sliding) return super.dispatchTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP && abs(dx) > host.dp(42)) {
            move(if ((dx < 0) == (layoutDirection == LAYOUT_DIRECTION_LTR)) 1 else -1)
        }
        return true
    }
}
