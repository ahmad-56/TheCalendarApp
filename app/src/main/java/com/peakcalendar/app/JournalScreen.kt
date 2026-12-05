package com.peakcalendar.app

import android.app.Activity
import android.content.Context
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import java.time.LocalDate

internal class JournalScreen(
    private val host: Activity,
    private val store: JournalStore,
    private val chooseDay: () -> Unit,
    private val edit: (JournalEntry?) -> Unit
) {
    private val scroll = host.findViewById<ScrollView>(R.id.journal_scroll)
    private lateinit var entries: LinearLayout
    private lateinit var style: CalendarStyle
    private lateinit var day: LocalDate
    private var request = 0

    fun show(date: LocalDate, palette: CalendarStyle) {
        val dateChanged = !::day.isInitialized || date != day
        day = date
        style = palette
        scroll.removeAllViews()
        scroll.addView(column().apply {
            setPadding(host.dp(16), host.dp(4), host.dp(16), host.dp(24))
            append(dateCard(), 0)
            append(host.journalAction(style, R.string.journal_new, primary = true) { edit(null) }.apply {
                id = R.id.journal_new
            }, 14)
            entries = column().apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
            append(entries, 12)
        }, MATCH_PARENT, WRAP_CONTENT)
        if (dateChanged) scroll.scrollTo(0, 0)
        reload()
    }

    fun reload() {
        val id = ++request
        entries.removeAllViews()
        entries.addView(status(R.string.journal_loading))
        store.read(day) { result ->
            if (id != request || host.isDestroyed) return@read
            entries.removeAllViews()
            when {
                result == null -> {
                    entries.append(status(R.string.journal_load_failed), 0)
                    entries.append(host.journalAction(style, R.string.journal_retry) { reload() }, 8)
                }
                result.isEmpty() -> entries.addView(status(R.string.journal_empty))
                else -> result.forEachIndexed { index, entry -> entries.append(entryCard(entry), if (index == 0) 0 else 8) }
            }
        }
    }

    private fun dateCard() = LinearLayout(host).apply {
        id = R.id.journal_date
        gravity = Gravity.CENTER_VERTICAL
        background = host.panel(style, style.cover, style.radius, 4)
        foreground = host.ripple(style, android.graphics.Color.TRANSPARENT, style.radius)
        setPadding(host.dp(14), host.dp(12), host.dp(17), host.dp(16))
        val date = host.calendarDate(day, year = true)
        contentDescription = host.getString(R.string.journal_date_action, date)
        isFocusable = true
        if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        onCalendarClick { chooseDay() }
        addView(column().apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            addView(host.label(host.getString(R.string.journal), 14, style.ink, true))
            append(host.label(date, 24, style.ink, true).apply {
                typeface = resources.getFont(R.font.dm_sans_display)
                letterSpacing = -.025f
            }, 5)
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        addView(ImageView(host).apply {
            setImageResource(R.drawable.journal_calendar)
            setColorFilter(style.ink)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            background = host.shape(style.surface, style.controlRadius, style.edge)
            setPadding(host.dp(9), host.dp(9), host.dp(9), host.dp(9))
        }, LinearLayout.LayoutParams(host.dp(44), host.dp(44)).apply { marginStart = host.dp(8) })
    }

    private fun entryCard(entry: JournalEntry) = card().apply {
        isFocusable = true
        foreground = host.ripple(style, android.graphics.Color.TRANSPARENT, style.radius)
        onCalendarClick { edit(entry) }
        if (entry.title.isNotEmpty()) addView(host.label(entry.title, 18, style.ink, true))
        if (entry.notes.isNotBlank()) append(host.label(entry.notes, 15, style.ink).apply {
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
        }, if (childCount == 0) 0 else 5)
        val details = listOfNotNull(entry.time?.let(host::timeLabel), entry.pin?.let {
            entry.place.ifBlank { host.pinLabel(it) }
        }).joinToString(" · ")
        if (details.isNotEmpty()) append(host.label(details, 13, style.muted, true), if (childCount == 0) 0 else 8)
    }

    private fun status(label: Int) = card().apply {
        addView(host.label(host.getString(label), 16, style.muted))
    }

    private fun column() = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }

    private fun card() = column().apply {
        background = host.panel(style, style.surface, style.radius)
        setPadding(host.dp(14), host.dp(13), host.dp(17), host.dp(16))
    }

    private fun LinearLayout.append(view: View, gap: Int) {
        addView(view, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = host.dp(gap) })
    }
}

internal fun Context.journalAction(style: CalendarStyle, label: Int, primary: Boolean = false, action: () -> Unit) =
    Button(this).apply {
        setText(label)
        isAllCaps = false
        textSize = 15f
        typeface = resources.getFont(R.font.dm_sans_medium)
        stateListAnimator = null
        minHeight = dp(48)
        setPadding(dp(10), dp(6), dp(10), dp(6))
        setTextColor(if (primary) style.onHighlight else style.ink)
        background = ripple(style, if (primary) style.highlight else style.paper, style.controlRadius, style.edge)
        useAgendaPress()
        onCalendarClick { action() }
    }

internal fun Context.pinLabel(pin: JournalPin): String =
    getString(R.string.journal_coordinates, pin.latitude, pin.longitude)
