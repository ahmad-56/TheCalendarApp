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
    private lateinit var access: PermissionControls
    override fun onResume() {
        super.onResume()
        access.refresh()
        evening.isChecked = DailyAgenda.enabled(activity) && DailyAgenda.allowed(activity)
        timeRow.visibility = if (evening.isChecked) View.VISIBLE else View.GONE
    }

    private lateinit var evening: android.widget.Switch
    private lateinit var timeLabel: TextView
    private lateinit var timeRow: View
    private fun setEvening(enabled: Boolean) {
        DailyAgenda.prefs(activity).edit().putBoolean("enabled", enabled).apply()
        evening.isChecked = enabled
        timeRow.visibility = if (enabled) View.VISIBLE else View.GONE
        DailyAgenda.schedule(activity)
        if (!enabled) activity.getSystemService(android.app.NotificationManager::class.java).cancel("evening_agenda", 1)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grants: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grants)
        if (requestCode == PermissionControls.REQUEST) {
            access.refresh()
            if (grants.firstOrNull() != android.content.pm.PackageManager.PERMISSION_GRANTED)
                (activity as MainActivity).showError(R.string.preview_blocked)
        }
        if (requestCode == 71) {
            setEvening(DailyAgenda.allowed(activity))
            if (!evening.isChecked) (activity as MainActivity).showError(R.string.enable_agenda_notifications)
        }
    }

    override fun pickedTime(first: Boolean, value: java.time.LocalTime) {
        DailyAgenda.prefs(activity).edit().putInt("minute", value.hour * 60 + value.minute).apply()
        timeLabel.text = activity.timeLabel(value)
        timeRow.contentDescription = getString(R.string.agenda_time) + ", " + timeLabel.text
        DailyAgenda.schedule(activity)
    }

    private var start: DayOfWeek? = null
    private var expanded = 0
    private var helpExpanded = false
    private lateinit var weekdayValue: TextView
    private lateinit var weekdayRow: LinearLayout

    override fun onCreateDialog(saved: Bundle?): Dialog {
        val host = activity as MainActivity
        val style = CalendarStyle.valueOf(arguments.getString("style")!!)
        start = (saved ?: arguments).getString("firstDay")?.let(DayOfWeek::valueOf)
        helpExpanded = saved?.getBoolean("help") == true
        val prefs = host.getSharedPreferences("appearance", 0)
        expanded = saved?.getInt("expanded") ?: 0
        val menu = SettingsMenu(host, style, expanded) { expanded = it }
        val layout = menu.layout
        var content = layout
        fun heading(title: Int) = menu.heading(title)
        fun group(title: Int, summary: String) {
            content = menu.section(title, summary)
        }
        fun link(url: String) {
            try { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
            catch (_: android.content.ActivityNotFoundException) { host.showError(R.string.open_failed) }
        }
        fun preference(name: String, title: Int, default: Boolean = false, changed: (Boolean) -> Unit = {}) {
            content.addView(host.option(style, title, prefs.getBoolean(name, default)) {
                prefs.edit().putBoolean(name, it).apply()
                changed(it)
                host.refreshPreferences()
            }.inSettings(style))
        }
        heading(R.string.preferences_title)
        group(R.string.appearance_group, getString(R.string.appearance_detail))
        content.addView(host.settingLink(style, getString(R.string.pick_theme)) {
            dismiss()
            host.findViewById<View>(R.id.palette).performClick()
        })
        preference("motion", R.string.opt_motion, true)
        preference("reduceMotion", R.string.reduce_motion)
        group(R.string.nav_calendar, getString(R.string.calendar_detail))
        fun row(title: Int, detail: TextView?, arrow: ImageView, action: () -> Unit): LinearLayout {
            val item = LinearLayout(host).apply {
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = host.dp(52)
                background = host.ripple(style, android.graphics.Color.TRANSPARENT, 8)
                setPadding(host.dp(3), host.dp(8), host.dp(3), host.dp(8))
                isFocusable = true
                useAgendaPress()
                onCalendarClick { action() }
            }
            val labels = LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                addView(host.label(getString(title), 15, style.ink))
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
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            item.addView(arrow, host.dp(22), host.dp(22))
            content.addView(item)
            return item
        }

        val defaultValue = host.label(getString(prefs.defaultView().tabTitle), 14, style.ink)
        lateinit var defaultRow: LinearLayout
        defaultRow = row(R.string.default_view, defaultValue, ImageView(host)) {
            val names = calendarModes.map { getString(it.tabTitle) }
            host.choices(style, R.string.default_view, names, calendarModes.indexOf(prefs.defaultView())) { index ->
                prefs.edit().putString(DEFAULT_VIEW, calendarModes[index].name).apply()
                defaultValue.text = names[index]
                defaultRow.contentDescription = getString(R.string.default_view) + ", " + names[index]
            }
        }.apply { id = R.id.default_view }

        weekdayValue = host.label("", 14, style.ink)
        weekdayRow = row(R.string.first_weekday, weekdayValue, ImageView(host)) {
            if (childFragmentManager.findFragmentByTag("week-start") == null) {
                WeekStartDialog().apply {
                    arguments = Bundle().apply { putString("style", style.name); putString("firstDay", start?.name) }
                }.show(childFragmentManager, "week-start")
            }
        }.apply { id = R.id.first_weekday }
        updateWeekday()
        preference("numeric", R.string.opt_numeric)
        val hijriDetails = host.stack()
        fun showHijriDetails(enabled: Boolean) {
            hijriDetails.visibility = if (enabled) View.VISIBLE else View.GONE
        }
        preference("hijri", R.string.hijri, changed = ::showHijriDetails)
        showHijriDetails(prefs.getBoolean("hijri", false))
        hijriDetails.below(host.label(getString(R.string.settings_hijri_help), 14, style.ink))
        val offsets = (-2..2).map { if (it > 0) "+$it" else it.toString() }
        var offset = prefs.getInt("hijriOffset", 0).coerceIn(-2, 2)
        lateinit var adjustment: android.widget.Button
        fun adjustmentText() = getString(R.string.adjust_hijri) + " · " + offsets[offset + 2]
        adjustment = host.settingLink(style, adjustmentText()) {
            host.choices(style, R.string.adjust_hijri, offsets, offset + 2) {
                offset = it - 2
                prefs.edit().putInt("hijriOffset", offset).apply()
                adjustment.text = adjustmentText()
                host.refreshPreferences()
            }
        }
        hijriDetails.addView(adjustment)
        content.addView(hijriDetails)
        val store = EventStore.get(host.application)
        group(R.string.manage_calendars, store.calendars.joinToString(", ") { it.name })
        host.calendarOptions(style, content)
        group(R.string.notif_group, getString(R.string.notify_detail))
        content.addView(host.settingLink(style, getString(R.string.auto_alerts)) {
            val alerts = host.stack(8)
            val selections = host.alertOptions(style, alerts, prefs.getString("defaultReminders", "").orEmpty().leads())
            calendarPopup(host, style, getString(R.string.auto_alerts), alerts, R.string.save) {
                prefs.edit().putString("defaultReminders", selections.encoded()).apply()
            }.show()
        })
        content.addView(host.option(style, R.string.button_vibrations, host.touchVibrations) {
            host.touchVibrations = it
        }.inSettings(style))
        evening = android.widget.Switch(host).inSettings(style).apply {
            setText(R.string.evening_agenda)
            setTextColor(style.ink)
            typeface = resources.getFont(R.font.dm_sans_medium)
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
        content.addView(evening)
        timeLabel = host.label(host.timeLabel(DailyAgenda.time(host)), 14, style.ink)
        timeRow = row(R.string.agenda_time, timeLabel, ImageView(host)) {
            if (childFragmentManager.findFragmentByTag("evening-time") == null)
                EventTimePicker.new(DailyAgenda.time(host), true, style, R.string.agenda_time)
                    .show(childFragmentManager, "evening-time")
        }
        timeRow.visibility = if (evening.isChecked) View.VISIBLE else View.GONE
        heading(R.string.data_title)
        group(R.string.journal, getString(R.string.journal_detail))
        val usage = host.label("", 14, style.ink)
        content.below(usage)
        host.journalStore.usage { info ->
            if (isAdded && info != null) usage.text = getString(R.string.photo_info, info.first,
                android.text.format.Formatter.formatShortFileSize(host, info.second))
        }
        content.below(host.label(getString(R.string.photo_backup_info), 14, style.muted))
        content.addView(host.settingLink(style, getString(R.string.archive_export)) { host.backupPhotos(false) })
        content.addView(host.settingLink(style, getString(R.string.archive_import)) { host.backupPhotos(true) })
        group(R.string.data_group, getString(R.string.file_detail))
        row(R.string.import_calendar, host.label(getString(R.string.import_hint), 14, style.ink),
            ImageView(host), host::chooseCalendarFile).id = R.id.import_calendar

        val instructions = host.label(getString(R.string.export_steps), 14, style.ink).apply {
            setLineSpacing(host.dp(2).toFloat(), 1f)
            setPadding(host.dp(14), host.dp(10), host.dp(14), host.dp(12))
            background = host.shape(style.paper, style.controlRadius)
        }
        val disclosure = ImageView(host)
        fun updateHelp() {
            val down = if (disclosure.layoutDirection == View.LAYOUT_DIRECTION_RTL) -90f else 90f
            disclosure.turnTo(if (helpExpanded) -down else down)
            instructions.showPanel(helpExpanded)
        }
        row(R.string.export_help, null, disclosure) {
            (instructions.parent as LinearLayout).moveSections()
            helpExpanded = !helpExpanded
            updateHelp()
        }
        content.addView(instructions, LinearLayout.LayoutParams(-1, -2).apply { topMargin = host.dp(5) })
        updateHelp()
        content.addView(host.settingLink(style, getString(R.string.import_export_calendar)) { host.backupEvents() })
        group(R.string.permission_group, getString(R.string.permission_summary))
        access = PermissionControls(this, host, style, content)
        group(R.string.privacy_group, getString(R.string.privacy_detail))
        content.addView(host.settingLink(style, getString(R.string.policy)) {
            calendarPopup(host, style, getString(R.string.policy), host.stack(12).apply {
                addView(host.label(getString(R.string.policy_body), 15, style.ink))
                below(host.peakButton(style, getString(R.string.privacy_osm)) {
                    link("https://osmfoundation.org/wiki/Privacy_Policy")
                })
            }).show()
        })
        lateinit var clear: android.widget.Button
        clear = host.settingLink(style, getString(R.string.clear_history)) {
            host.getSharedPreferences("search", 0).edit().clear().apply()
            clear.setText(R.string.clear_ok)
            host.refreshSearch()
        }
        content.addView(clear)
        group(R.string.about_group, getString(R.string.about_detail))
        content.below(host.label(getString(R.string.app_version, BuildConfig.VERSION_NAME), 16, style.ink, true))
        content.addView(host.settingLink(style, getString(R.string.licenses_peak)) {
            val licenses = host.assets.list("licenses").orEmpty().toList()
            host.choices(style, R.string.licenses_peak, licenses) { index ->
                val name = licenses[index]
                val text = host.assets.open("licenses/$name").bufferedReader().use { it.readText() }
                calendarPopup(host, style, name, host.label(text, 14, style.ink)).show()
            }
        })
        content.addView(host.settingLink(style, getString(R.string.send_feedback)) {
            link("https://github.com/ahmad-56/TheCalendarApp/issues")
        })
        if (BuildConfig.DEBUG) layout.below(host.peakButton(style, getString(R.string.developer_mode)) {
            if (childFragmentManager.findFragmentByTag("developer") == null) {
                DeveloperModeDialog().apply { arguments = Bundle().apply { putString("style", style.name) } }
                    .show(childFragmentManager, "developer")
            }
        }.apply {
            id = R.id.developer_mode
            tooltipText = getString(R.string.preview_settings_detail)
        }, 20)

        val page = host.stack()
        page.addView(host.line().apply {
            setPadding(host.dp(16), host.dp(12), host.dp(16), 0)
            addView(host.arrowButton(style, R.string.back_peak) { dismiss() }, host.dp(48), host.dp(48))
            grow(host.label(getString(R.string.settings), 24, style.ink, true), 12)
        })
        page.addView(menu.scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        return host.fullPage(style, page)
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
        state.putInt("expanded", expanded)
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
