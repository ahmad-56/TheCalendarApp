package com.peakcalendar.app

import android.app.Activity
import android.app.Dialog
import android.app.DialogFragment
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.Window
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate
import kotlin.math.abs

@Suppress("DEPRECATION")
class DayAgendaDialog : DialogFragment() {
    private val initialDay get() = LocalDate.ofEpochDay(arguments.getLong("day"))
    private var offset: Int? = null
    private val day get() = offset?.let { LocalDate.now().plusDays(it.toLong()) } ?: initialDay
    private val style get() = CalendarStyle.valueOf(requireNotNull(arguments.getString("style")))
    private val store get() = EventStore.get(activity.application)
    private lateinit var list: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var dateLabel: TextView
    private var tabs = emptyList<TextView>()
    private var shown: List<CalendarEvent>? = null
    private var shownDay: LocalDate? = null
    private val refresh = { renderEvents() }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val host = activity as MainActivity
        offset = (savedInstanceState ?: arguments).getInt("offset", -1).takeIf { it in 0..1 }
        val shell = SlidingAgenda(host, { direction -> offset?.let { choose((it + direction).coerceIn(0, 1)) } }, ::dismiss)
        shell.orientation = LinearLayout.VERTICAL
        shell.background = host.shape(style.surface, 22, style.rule)
        shell.setPadding(host.dp(20), host.dp(10), host.dp(20), host.dp(14))
        shell.addView(View(host).apply { background = host.shape(style.muted, 3) },
            LinearLayout.LayoutParams(host.dp(36), host.dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        fun action(text: String, description: Int, click: () -> Unit) = host.label(text, 24, style.ink).apply {
            gravity = Gravity.CENTER
            minimumWidth = host.dp(48)
            minimumHeight = host.dp(48)
            contentDescription = getString(description)
            isFocusable = true
            onCalendarClick { click() }
        }
        shell.addView(LinearLayout(host).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(host.label(getString(R.string.your_agenda), 23, style.ink, true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(action("+", R.string.add_event) { edit(null) })
            addView(action("×", R.string.done, ::dismiss))
        })
        tabs = emptyList()
        if (offset != null) {
            val row = LinearLayout(host)
            tabs = listOf(R.string.today, R.string.tomorrow).mapIndexed { i, label ->
                host.label(getString(label), 15, style.ink, true).apply {
                    gravity = Gravity.CENTER
                    minimumHeight = host.dp(48)
                    isFocusable = true
                    onCalendarClick { choose(i) }
                    row.addView(this, LinearLayout.LayoutParams(0, -2, 1f))
                }
            }
            shell.addView(row)
        }
        dateLabel = host.label("", 14, style.muted).apply { setPadding(0, host.dp(14), 0, host.dp(5)) }
        shell.addView(dateLabel)
        list = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
        scroll = ScrollView(host).apply { addView(list) }
        shell.addView(scroll, LinearLayout.LayoutParams(-1, -2, 1f))
        shownDay = null
        return Dialog(host, if (style.dark) R.style.CalendarDialogDark else R.style.CalendarDialogLight).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(shell)
            window?.apply {
                setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setWindowAnimations(if (host.motionAllowed()) R.style.AgendaSheetMotion else 0)
            }
        }
    }

    private fun choose(value: Int) {
        if (offset == value) return
        offset = value
        scroll.scrollTo(0, 0)
        renderEvents()
    }

    private fun edit(event: CalendarEvent?) {
        val host = activity as MainActivity
        dismiss()
        host.editEventOn(day, event)
    }

    override fun onStart() {
        super.onStart()
        dialog.window?.setLayout(minOf(resources.displayMetrics.widthPixels, activity.dp(560)), -2)
        store.observe(refresh)
        renderEvents()
    }

    override fun onStop() {
        store.remove(refresh)
        super.onStop()
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt("offset", offset ?: -1)
    }

    internal fun refreshDate() {
        if (isAdded && ::list.isInitialized && dialog?.isShowing == true) renderEvents()
    }

    private fun renderEvents() {
        val host = activity
        val date = day
        val entries = if (store.loading) null else store.events.onDate(date)
        if (date == shownDay && entries == shown) return
        val direction = shownDay?.let { date.compareTo(it) } ?: 0
        shownDay = date
        shown = entries
        dateLabel.swapText(host.calendarDate(date), direction)
        if (direction != 0) list.revealText(direction)
        tabs.forEachIndexed { i, tab ->
            tab.isSelected = i == offset
            tab.setTextColor(if (tab.isSelected) style.onHighlight else style.muted)
            tab.background = host.ripple(style, if (tab.isSelected) style.highlight else style.surface, style.controlRadius)
        }
        list.removeAllViews()
        if (entries.isNullOrEmpty()) {
            list.addView(host.label(getString(if (entries == null) R.string.calendar_loading else R.string.no_events),
                16, style.ink).apply { setPadding(0, host.dp(14), 0, host.dp(20)) })
            return
        }
        entries.forEach { event ->
            val time = when {
                event.start == null -> getString(R.string.all_day)
                event.date < date -> getString(R.string.ongoing_event)
                else -> host.timeLabel(event.start)
            }
            val row = LinearLayout(host).apply {
                gravity = Gravity.TOP
                minimumHeight = host.dp(52)
                setPadding(0, host.dp(12), 0, host.dp(12))
                background = host.ripple(style, style.surface, style.controlRadius)
                addView(host.label(time, 14, style.muted), LinearLayout.LayoutParams(0, -2, 1f))
                addView(LinearLayout(host).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(host.label(event.agendaTitle, 17, style.ink, true))
                    for (note in listOf(event.location, event.prepNote, event.notes).filter { it.isNotBlank() }) {
                        addView(host.label(note, 14, style.muted).apply { setPadding(0, host.dp(3), 0, 0) })
                    }
                }, LinearLayout.LayoutParams(0, -2, 3f))
                isFocusable = true
                onCalendarClick { edit(event) }
            }
            list.addView(row)
        }
    }

    companion object {
        internal const val TAG = "day-agenda"

        internal fun open(host: Activity, day: LocalDate, style: CalendarStyle) {
            val manager = host.fragmentManager
            if (manager.isStateSaved || manager.findFragmentByTag(TAG) != null) return
            val dialog = DayAgendaDialog().apply {
                arguments = Bundle().apply {
                    putLong("day", day.toEpochDay())
                    val delta = day.toEpochDay() - LocalDate.now().toEpochDay()
                    if (delta in 0L..1L) putInt("offset", delta.toInt())
                    putString("style", style.name)
                }
            }
            manager.beginTransaction().add(dialog, TAG).commitNow()
        }
    }
}

/** Keep vertical scrolling inside the list. The grip can be pulled down to close the sheet. */
private class SlidingAgenda(context: Context, private val switch: (Int) -> Unit, private val close: () -> Unit) :
    LinearLayout(context) {
    private var startX = 0f
    private var startY = 0f
    private val threshold = maxOf(context.dp(32), ViewConfiguration.get(context).scaledTouchSlop * 2)
    private var consumed = false

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val available = MeasureSpec.getSize(heightMeasureSpec)
        val limit = if (available > 0) available * 4 / 5 else resources.displayMetrics.heightPixels * 4 / 5
        val height = minOf(limit, context.dp((344 * resources.configuration.fontScale.coerceAtLeast(1f)).toInt()))
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { startX = e.x; startY = e.y; consumed = false }
            MotionEvent.ACTION_MOVE -> if (!consumed) {
                val dx = e.x - startX
                val dy = e.y - startY
                val horizontal = abs(dx) >= threshold && abs(dx) > abs(dy) * 1.5f
                val pull = startY < context.dp(28) && dy > threshold && dy > abs(dx) * 1.5f
                if (horizontal || pull) {
                    val cancel = MotionEvent.obtain(e)
                    cancel.action = MotionEvent.ACTION_CANCEL
                    super.dispatchTouchEvent(cancel)
                    cancel.recycle()
                    consumed = true
                    if (pull) close() else switch(if (dx < 0) 1 else -1)
                }
            }
        }
        return consumed || super.dispatchTouchEvent(e) || e.actionMasked == MotionEvent.ACTION_DOWN
    }
}
