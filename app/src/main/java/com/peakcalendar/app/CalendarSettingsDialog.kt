package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

private fun weekdayLabel(day: DayOfWeek?, locale: Locale, defaultLabel: (String) -> String): String =
    day?.getDisplayName(TextStyle.FULL, locale)
        ?: defaultLabel(WeekFields.of(locale).firstDayOfWeek.getDisplayName(TextStyle.FULL, locale))

@Suppress("DEPRECATION")
class CalendarSettingsDialog : DialogFragment(), EventTimePicker.Listener {
    private lateinit var evening: android.widget.Switch
    private lateinit var timeLabel: TextView
    private fun setEvening(enabled: Boolean) {
        DailyAgenda.prefs(activity).edit().putBoolean("enabled", enabled).apply()
        evening.isChecked = enabled
        DailyAgenda.schedule(activity)
        if (!enabled) activity.getSystemService(android.app.NotificationManager::class.java).cancel("evening_agenda", 1)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grants: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grants)
        if (requestCode == 71) {
            setEvening(DailyAgenda.allowed(activity))
            if (!evening.isChecked) android.widget.Toast.makeText(activity, R.string.enable_agenda_notifications,
                android.widget.Toast.LENGTH_LONG).show()
        }
    }

    override fun pickedTime(first: Boolean, value: java.time.LocalTime) {
        DailyAgenda.prefs(activity).edit().putInt("minute", value.hour * 60 + value.minute).apply()
        timeLabel.text = activity.timeLabel(value)
        DailyAgenda.schedule(activity)
    }

    private var start: DayOfWeek? = null
    private var helpExpanded = false
    private lateinit var weekdayValue: TextView
    private lateinit var weekdayRow: LinearLayout

    override fun onCreateDialog(saved: Bundle?): Dialog {
        val host = activity as MainActivity
        val style = CalendarStyle.valueOf(arguments.getString("style")!!)
        start = (saved ?: arguments).getString("firstDay")?.let(DayOfWeek::valueOf)
        helpExpanded = saved?.getBoolean("help") == true
        val content = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(host.dp(2), host.dp(12), host.dp(2), host.dp(4))
        }
        fun row(title: Int, detail: TextView?, arrow: ImageView, action: () -> Unit): LinearLayout {
            val item = LinearLayout(host).apply {
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = host.dp(72)
                background = host.ripple(style, style.paper, style.controlRadius, style.edge)
                setPadding(host.dp(14), host.dp(10), host.dp(12), host.dp(10))
                isFocusable = true
                useAgendaPress()
                onCalendarClick { action() }
            }
            val labels = LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                addView(host.label(getString(title), 17, style.ink, true))
                if (detail != null) {
                    detail.setPadding(0, host.dp(2), 0, 0)
                    addView(detail)
                }
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            }
            item.contentDescription = listOfNotNull(getString(title), detail?.text).joinToString(", ")
            item.addView(labels, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = host.dp(8) })
            arrow.apply {
                setImageResource(R.drawable.month_next)
                setColorFilter(style.ink)
                background = host.shape(style.surface, style.controlRadius)
                setPadding(host.dp(5), host.dp(5), host.dp(5), host.dp(5))
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            item.addView(arrow, host.dp(32), host.dp(32))
            content.addView(item, LinearLayout.LayoutParams(-1, -2).apply {
                if (content.childCount > 0) topMargin = host.dp(8)
            })
            return item
        }

        weekdayValue = host.label("", 14, style.ink)
        weekdayRow = row(R.string.first_weekday, weekdayValue, ImageView(host)) {
            if (childFragmentManager.findFragmentByTag("week-start") == null) {
                WeekStartDialog().apply {
                    arguments = Bundle().apply { putString("style", style.name); putString("firstDay", start?.name) }
                }.show(childFragmentManager, "week-start")
            }
        }.apply { id = R.id.first_weekday }
        updateWeekday()
        row(R.string.import_calendar, host.label(getString(R.string.import_hint), 14, style.ink),
            ImageView(host), host::chooseCalendarFile).id = R.id.import_calendar

        val instructions = host.label(getString(R.string.export_steps), 14, style.ink).apply {
            setLineSpacing(host.dp(2).toFloat(), 1f)
            setPadding(host.dp(14), host.dp(10), host.dp(14), host.dp(12))
            background = host.shape(style.paper, style.controlRadius)
        }
        val disclosure = ImageView(host)
        fun updateHelp() {
            val down = if (content.layoutDirection == View.LAYOUT_DIRECTION_RTL) -90f else 90f
            disclosure.rotation = if (helpExpanded) -down else down
            instructions.visibility = if (helpExpanded) View.VISIBLE else View.GONE
        }
        row(R.string.export_help, null, disclosure) {
            helpExpanded = !helpExpanded
            updateHelp()
        }
        content.addView(instructions, LinearLayout.LayoutParams(-1, -2).apply { topMargin = host.dp(5) })
        updateHelp()
        content.addView(android.widget.Switch(host).apply {
            text = getString(R.string.button_vibrations)
            textSize = 17f
            typeface = resources.getFont(R.font.dm_sans_medium)
            setTextColor(style.ink)
            minimumHeight = host.dp(72)
            background = host.ripple(style, style.paper, style.controlRadius, style.edge)
            setPadding(host.dp(14), host.dp(10), host.dp(12), host.dp(10))
            isChecked = host.touchVibrations
            setOnCheckedChangeListener { _, enabled ->
                host.touchVibrations = enabled
                calendarHaptic()
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = host.dp(8) })
        evening = android.widget.Switch(host).apply {
            setText(R.string.evening_agenda)
            setTextColor(style.ink)
            typeface = resources.getFont(R.font.dm_sans_medium)
            minimumHeight = host.dp(64)
            background = host.ripple(style, style.paper, style.controlRadius, style.edge)
            setPadding(host.dp(14), host.dp(8), host.dp(12), host.dp(8))
            isChecked = DailyAgenda.enabled(host) && DailyAgenda.allowed(host)
            setOnClickListener {
                when {
                    !isChecked -> setEvening(false)
                    android.os.Build.VERSION.SDK_INT >= 33 && host.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED -> {
                        isChecked = false
                        requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 71)
                    }
                    DailyAgenda.allowed(host) -> setEvening(true)
                    else -> {
                        isChecked = false
                        startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, host.packageName))
                    }
                }
            }
        }
        content.addView(evening, LinearLayout.LayoutParams(-1, -2).apply { topMargin = host.dp(8) })
        timeLabel = host.label(host.timeLabel(DailyAgenda.time(host)), 14, style.ink)
        row(R.string.agenda_time, timeLabel, ImageView(host)) {
            if (childFragmentManager.findFragmentByTag("evening-time") == null)
                EventTimePicker.new(DailyAgenda.time(host), true, style, R.string.agenda_time)
                    .show(childFragmentManager, "evening-time")
        }
        row(R.string.developer_mode, host.label(getString(R.string.preview_settings_detail), 14, style.ink),
            ImageView(host)) {
            if (childFragmentManager.findFragmentByTag("developer") == null) {
                DeveloperModeDialog().apply { arguments = Bundle().apply { putString("style", style.name) } }
                    .show(childFragmentManager, "developer")
            }
        }.id = R.id.developer_mode

        return calendarPopup(host, style, getString(R.string.settings), content,
            PopupActions(host, style, R.string.done, null, {}, ::dismiss))
    }

    internal fun selectWeekday(day: DayOfWeek?) {
        start = day
        (activity as MainActivity).applyFirstDay(day)
        updateWeekday()
    }

    private fun updateWeekday() {
        weekdayValue.text = weekdayLabel(start, resources.configuration.locales[0]) { getString(R.string.device_weekday, it) }
        weekdayRow.contentDescription = getString(R.string.first_weekday) + ", " + weekdayValue.text
    }

    override fun onSaveInstanceState(state: Bundle) {
        super.onSaveInstanceState(state)
        state.putString("firstDay", start?.name)
        state.putBoolean("help", helpExpanded)
    }

    companion object {
        internal fun new(style: CalendarStyle, day: DayOfWeek?) = CalendarSettingsDialog().apply {
            arguments = Bundle().apply { putString("style", style.name); putString("firstDay", day?.name) }
        }
    }
}

@Suppress("DEPRECATION")
class WeekStartDialog : DialogFragment() {
    private lateinit var choices: List<DayOfWeek?>
    private lateinit var wheel: PickerWheel

    override fun onCreateDialog(saved: Bundle?): Dialog {
        val ctx = activity
        val style = CalendarStyle.valueOf(arguments.getString("style")!!)
        val locale = resources.configuration.locales[0]
        val regional = WeekFields.of(locale).firstDayOfWeek
        choices = listOf(null) + (0L..6L).map(regional::plus)
        val selected = (saved ?: arguments).getString("firstDay")?.let(DayOfWeek::valueOf)
        val labels = choices.map { day -> weekdayLabel(day, locale) { getString(R.string.device_weekday, it) } }
        val title = getString(R.string.first_weekday)
        wheel = PickerWheel(ctx, labels, choices.indexOf(selected), title, style, loop = false, haptics = true)
        val content = LinearLayout(ctx).apply {
            setPadding(ctx.dp(4), ctx.dp(12), ctx.dp(4), ctx.dp(4))
            addView(wheel, LinearLayout.LayoutParams(-1, -2))
        }
        return calendarPopup(ctx, style, title, content, R.string.done) {
            (parentFragment as CalendarSettingsDialog).selectWeekday(choices[wheel.value()])
        }
    }

    override fun onSaveInstanceState(state: Bundle) {
        super.onSaveInstanceState(state)
        state.putString("firstDay", choices[wheel.value()]?.name)
    }
}
