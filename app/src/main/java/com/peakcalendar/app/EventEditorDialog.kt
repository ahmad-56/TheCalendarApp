package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.InputType
import android.text.format.DateFormat
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.*
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

internal fun Context.timeLabel(time: LocalTime): String {
    val pattern = if (DateFormat.is24HourFormat(this)) "HH:mm" else "h:mm a"
    return time.format(DateTimeFormatter.ofPattern(pattern, resources.configuration.locales[0]))
}

@Suppress("DEPRECATION")
class EventEditorDialog : DialogFragment(), EventDatePicker.Listener, EventTimePicker.Listener {
    private lateinit var ctx: Context
    private lateinit var style: CalendarStyle
    private lateinit var nameField: EditText
    private lateinit var starField: CheckBox
    private lateinit var prepField: EditText
    private lateinit var notesField: EditText
    private lateinit var allDay: Switch
    private lateinit var date: LocalDate
    private lateinit var endDate: LocalDate
    private lateinit var start: LocalTime
    private var end: LocalTime? = null
    private lateinit var color: EventColor
    private var importedColor: Int? = null
    private var originalColor: Int? = null
    private var reminderMinutes: Int? = null
    private var additional = mutableSetOf<Int>()
    private var adding = false
    private var overrideDefaults = false
    private lateinit var reminderRows: LinearLayout
    private lateinit var locationField: EditText
    private lateinit var saveTemplate: CheckBox
    private lateinit var calendar: PeakCalendar
    private val store get() = EventStore.get(activity.application)
    private lateinit var dial: EventDial
    private lateinit var reminderButton: Button
    private val dates = mutableListOf<TextView>()
    private val times = mutableListOf<TextView>()
    private val dialogTheme get() = if (style.dark) R.style.CalendarDialogDark else R.style.CalendarDialogLight

    private fun dp(v: Int) = ctx.dp(v)
    private fun column() = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun LinearLayout.gap(n: Int) = addView(Space(ctx), dp(n), dp(n))
    private fun LinearLayout.flex(view: View, weight: Float = 1f) = addView(view, LinearLayout.LayoutParams(0, -2, weight))
    private fun caption(id: Int) = ctx.label(getString(id), 13, style.ink, true)

    override fun onCreateDialog(saved: Bundle?): Dialog {
        val data = saved ?: arguments
        style = CalendarStyle.valueOf(arguments.getString("style")!!)
        ctx = ContextThemeWrapper(activity, dialogTheme)
        date = LocalDate.parse(data.getString("date"))
        endDate = LocalDate.parse(data.getString("endDate") ?: date.toString())
        start = LocalTime.parse(data.getString("start"))
        end = data.getString("end")?.let(LocalTime::parse)
        color = EventColor.valueOf(data.getString("color")!!)
        originalColor = arguments.getInt("importedColor").takeIf { arguments.containsKey("importedColor") }
        importedColor = data.getInt("importedColor").takeIf { data.containsKey("importedColor") }
        reminderMinutes = data.getInt("reminder").takeIf { data.containsKey("reminder") }
        dates.clear()
        times.clear()
        val editing = arguments.getBoolean("editing")
        val calendars = store.calendars.ifEmpty { listOf(PeakCalendar(PERSONAL, getString(R.string.personal_name), EventColor.VIOLET)) }
        calendar = calendars.find { it.id == data.getString("calendar") } ?: calendars.first()
        overrideDefaults = data.getBoolean("override", editing || arguments.getBoolean("fromTemplate"))
        adding = data.getBoolean("adding")
        additional = data.getIntArray("additional")?.toMutableSet() ?: mutableSetOf()
        if (!overrideDefaults && saved == null) {
            calendar = calendars.firstOrNull { it.visible } ?: calendar
            color = calendar.color
            useDefaults()
        }
        val shell = column().apply {
            background = ctx.shape(style.surface, style.radius, style.edge)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            isFocusableInTouchMode = true
        }
        dial = EventDial(ctx)
        shell.addView(row().apply {
            background = ctx.shape(if (editing) style.tileOne else style.cover, style.controlRadius)
            setPadding(dp(14), dp(8), dp(10), dp(8))
            flex(ctx.label(getString(if (editing) R.string.edit_event else R.string.new_event), 24, style.ink, true).apply {
                typeface = resources.getFont(R.font.dm_sans_display)
                letterSpacing = -.035f
            })
            addView(dial, dp(48), dp(48))
            if (editing) {
                gap(6)
                addView(ctx.trashAction(style, ::confirmDelete), dp(48), dp(48))
            }
        })
        val fields = column().apply { setPadding(dp(4), dp(12), dp(4), dp(4)) }
        fun input(value: String?, multiline: Boolean) = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                (if (multiline) InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0)
            if (!multiline) setSingleLine() else maxLines = 4
            textSize = if (multiline) 15f else 19f
            typeface = resources.getFont(if (multiline) R.font.dm_sans else R.font.dm_sans_medium)
            setTextColor(style.ink)
            setHintTextColor(style.muted)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            minHeight = dp(48)
            background = ctx.shape(style.paper, style.controlRadius, style.rule)
            setText(value)
        }
        nameField = input(data.getString("title"), false).apply {
            id = R.id.event_title_field
            hint = getString(R.string.event_title)
        }
        if (!editing && store.templates.isNotEmpty()) {
            fields.addView(ctx.peakButton(style, getString(R.string.use_template)) { templateChooser() })
            fields.gap(8)
        }
        fields.addView(nameField)
        fields.gap(10)
        allDay = Switch(ctx).apply {
            id = R.id.all_day_control
            text = getString(R.string.all_day)
            setTextColor(style.ink)
            textSize = 15f
            typeface = resources.getFont(R.font.dm_sans_medium)
            switchPadding = dp(8)
            minimumHeight = dp(48)
            isChecked = data.getBoolean("allDay")
        }
        val options = row()
        val colors = colorDropdown()
        lateinit var selector: Button
        selector = ctx.peakButton(style, getString(R.string.calendar_choice, calendar.name)) {
            ctx.choices(style, R.string.pick_calendar, calendars.map { it.name }, calendars.indexOf(calendar)) {
                calendar = calendars[it]
                selector.text = getString(R.string.calendar_choice, calendar.name)
                selector.contentDescription = getString(R.string.pick_calendar) + ", " + calendar.name
                if (!editing && !overrideDefaults) useDefaults()
                if (importedColor == null) colors.setSelection(calendar.color.ordinal)
                refresh()
            }
        }
        selector.contentDescription = getString(R.string.pick_calendar) + ", " + calendar.name
        options.flex(selector)
        options.gap(8)
        options.flex(colors)
        fields.addView(options)
        fields.addView(allDay)
        fields.gap(8)
        fields.addView(scheduleRow(true))
        fields.gap(7)
        fields.addView(scheduleRow(false))
        fields.gap(10)
        locationField = input(data.getString("location"), false).apply {
            setHint(R.string.journal_location)
            textSize = 16f
        }
        fields.addView(locationField)
        reminderButton = Button(ctx).apply {
            id = R.id.event_reminder
            isAllCaps = false
            typeface = resources.getFont(R.font.dm_sans_medium)
            setTextColor(style.ink)
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(8))
            minimumHeight = dp(48)
            background = ctx.ripple(style, style.paper, style.controlRadius, style.edge)
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.reminder_icon, 0, R.drawable.month_next, 0)
            compoundDrawableTintList = android.content.res.ColorStateList.valueOf(style.ink)
            compoundDrawablePadding = dp(10)
            onCalendarClick {
                if (childFragmentManager.findFragmentByTag("reminder") == null) {
                    adding = false
                    ReminderPickerDialog.new(style, reminderMinutes, date, start.takeUnless { allDay.isChecked })
                        .show(childFragmentManager, "reminder")
                }
            }
        }
        val star = ImageView(ctx).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            setColorFilter(style.ink)
        }
        starField = CheckBox(ctx).apply {
            id = R.id.star_event
            setText(R.string.star_event)
            setTextColor(style.ink)
            typeface = resources.getFont(R.font.dm_sans_medium)
            minimumHeight = dp(48)
            isChecked = data.getBoolean("starred")
            buttonDrawable = null
            setPadding(dp(4), 0, dp(42), 0)
            fun syncStar() {
                star.setImageResource(if (isChecked) android.R.drawable.btn_star_big_on else android.R.drawable.btn_star_big_off)
            }
            syncStar()
            setOnCheckedChangeListener { _, _ ->
                calendarHaptic()
                syncStar()
                star.popIn()
            }
        }
        fields.addView(FrameLayout(ctx).apply {
            addView(starField, -1, -2)
            addView(star, FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER_VERTICAL or Gravity.END).apply {
                marginEnd = dp(8)
            })
        })
        fields.addView(caption(R.string.prep_note))
        prepField = input(data.getString("prep"), true).apply { setHint(R.string.prep_hint) }
        fields.addView(prepField)
        fields.gap(10)
        fields.addView(reminderButton)
        reminderRows = column()
        fields.addView(reminderRows)
        val advanced = column()
        notesField = input(data.getString("notes"), true).apply { setHint(R.string.notes) }
        advanced.below(notesField)
        saveTemplate = CheckBox(ctx).apply {
            setText(R.string.create_template)
            isChecked = data.getBoolean("template")
            setTextColor(style.ink)
            typeface = resources.getFont(R.font.dm_sans_medium)
            minimumHeight = dp(48)
        }
        advanced.addView(saveTemplate)
        advanced.visibility = if (data.getBoolean("expanded", notesField.text.isNotEmpty())) View.VISIBLE else View.GONE
        val arrow = ImageView(ctx).apply {
            setImageResource(R.drawable.section_down)
            setColorFilter(style.ink)
        }
        val toggle = row().apply {
            minimumHeight = dp(48)
            setPadding(dp(14), dp(6), dp(14), dp(6))
            background = ctx.ripple(style, style.paper, style.controlRadius, style.edge)
            isFocusable = true
            flex(ctx.label(getString(R.string.extra_fields), 15, style.ink, true))
            addView(arrow, dp(22), dp(22))
        }
        fun showExtras(open: Boolean) {
            advanced.showPanel(open)
            arrow.turnTo(if (open) 180f else 0f)
            toggle.contentDescription = getString(R.string.extra_fields) + ", " +
                getString(if (open) R.string.section_expanded else R.string.section_collapsed)
        }
        showExtras(advanced.visibility == View.VISIBLE)
        toggle.onCalendarClick {
            fields.moveSections()
            showExtras(advanced.visibility != View.VISIBLE)
            if (advanced.visibility == View.VISIBLE) advanced.post {
                if (advanced.isShown) advanced.requestRectangleOnScreen(
                    android.graphics.Rect(0, 0, advanced.width, advanced.height), !ctx.motionAllowed())
            }
        }
        fields.below(toggle)
        fields.addView(advanced)
        shell.addView(ScrollView(ctx).apply { addView(fields) }, LinearLayout.LayoutParams(-1, -2, 1f))
        allDay.setOnCheckedChangeListener { control, _ -> control.calendarHaptic(); refresh() }
        refresh()
        shell.addView(PopupActions(ctx, style, R.string.save, android.R.string.cancel, ::dismiss, ::save))
        return Dialog(ctx, dialogTheme).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(shell)
            window?.apply {
                setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val width = minOf(resources.displayMetrics.widthPixels - dp(12), dp(560))
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun colorDropdown(): Spinner {
        val options = EventColor.entries
        fun item(index: Int, collapsed: Boolean) = row().apply {
            val item = options.getOrNull(index)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            minimumHeight = dp(48)
            addView(View(ctx).apply { background = ctx.shape(item?.argb ?: originalColor!!, 12, style.edge) }, dp(18), dp(18))
            gap(7)
            flex(ctx.label(getString(item?.label ?: R.string.imported_color), 15, style.ink, true))
            if (collapsed) addView(ctx.label("▾", 14, style.ink))
        }
        return object : Spinner(ctx, Spinner.MODE_DROPDOWN) {
            override fun performClick(): Boolean {
                calendarHaptic()
                return super.performClick()
            }
        }.apply {
            id = R.id.colour_control
            contentDescription = getString(R.string.event_color)
            background = ctx.ripple(style, style.paper, style.controlRadius, style.edge)
            setPopupBackgroundDrawable(ctx.shape(style.surface, style.controlRadius, style.edge))
            dropDownWidth = dp(160)
            adapter = object : BaseAdapter() {
                override fun getCount() = options.size + if (originalColor == null) 0 else 1
                override fun getItem(position: Int) = options.getOrNull(position)
                override fun getItemId(position: Int) = position.toLong()
                override fun getView(position: Int, convert: View?, parent: ViewGroup) = item(position, true)
                override fun getDropDownView(position: Int, convert: View?, parent: ViewGroup) = item(position, false)
            }
            setSelection(if (importedColor == null) color.ordinal else options.size)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>) = Unit
                override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                    importedColor = if (position == options.size) originalColor else null
                    options.getOrNull(position)?.let { color = it }
                    refresh()
                }
            }
        }
    }

    private fun scheduleRow(first: Boolean): LinearLayout {
        val block = row().apply {
            background = ctx.shape(if (first) style.tileOne else style.tileTwo, style.controlRadius)
            setPadding(dp(10), dp(7), dp(8), dp(7))
        }
        val dateText = ctx.label("", 15, style.ink, true)
        dates += dateText
        val captionId = if (first) R.string.starts else R.string.ends
        block.flex(column().apply {
            id = if (first) R.id.start_date else R.id.end_date
            background = ctx.ripple(style, Color.TRANSPARENT, style.controlRadius)
            minimumHeight = dp(48)
            gravity = Gravity.CENTER_VERTICAL
            addView(ctx.label(getString(captionId).uppercase(resources.configuration.locales[0]), 11, style.muted, true).apply { letterSpacing = .08f })
            addView(dateText)
            isFocusable = true
            onCalendarClick { pickDate(first) }
        })
        block.gap(6)
        val time = ctx.label("", 22, style.ink, true).apply {
            id = if (first) R.id.start_time_control else R.id.end_time_control
            typeface = resources.getFont(R.font.dm_sans_display)
            fontFeatureSettings = "tnum"
            gravity = Gravity.CENTER
            minimumHeight = dp(48)
            setPadding(dp(9), dp(4), dp(9), dp(4))
            background = ctx.ripple(style, style.surface, style.controlRadius)
            isFocusable = true
            useAgendaPress()
            onCalendarClick {
                if (childFragmentManager.findFragmentByTag("time") == null) {
                    val initial = if (first) start else end ?: start.plusHours(1)
                    EventTimePicker.new(initial, first, style).show(childFragmentManager, "time")
                }
            }
        }
        times += time
        block.addView(time)
        return block
    }

    private fun useDefaults() {
        val defaults = ctx.defaults(calendar)
        reminderMinutes = defaults.minOrNull()
        additional = defaults.filterNot { it == reminderMinutes }.toMutableSet()
    }

    private fun templateChooser() {
        val list = column()
        val picker = calendarPopup(ctx, style, getString(R.string.use_template), list)
        for (item in store.templates) {
            list.below(row().apply {
                flex(ctx.peakButton(style, item.title) {
                    val host = activity
                    picker.dismiss()
                    dismiss()
                    new(date, item.fromTemplate(date), style, true).show(host.fragmentManager, "event-editor")
                })
                addView(ctx.trashAction(style) {
                    store.removeTemplate(item.id)
                    picker.dismiss()
                }.apply { contentDescription = getString(R.string.forget_template) }, dp(48), dp(48))
            })
        }
        picker.show()
    }

    private fun refresh() {
        if (!::reminderButton.isInitialized || dates.size != 2) return
        val label = ReminderPickerDialog.label(ctx, reminderMinutes)
        reminderButton.text = getString(R.string.reminder_choice, label)
        reminderRows.removeAllViews()
        for (value in additional.sorted()) {
            val text = ReminderPickerDialog.label(ctx, value)
            reminderRows.below(ctx.peakButton(style, "$text    ×") {
                additional.remove(value)
                overrideDefaults = true
                refresh()
            }.apply { contentDescription = getString(R.string.remove_alert, text) })
        }
        if (reminderMinutes != null) reminderRows.below(ctx.peakButton(style, getString(R.string.more_alert)) {
            if (childFragmentManager.findFragmentByTag("reminder") == null) {
                adding = true
                ReminderPickerDialog.new(style, null, date, start.takeUnless { allDay.isChecked })
                    .show(childFragmentManager, "reminder")
            }
        })
        listOf(date, endDate).forEachIndexed { i, day ->
            val caption = getString(if (i == 0) R.string.starts else R.string.ends)
            dates[i].text = ctx.calendarDate(day, year = day.year != LocalDate.now().year)
            (dates[i].parent as View).contentDescription = caption + ", " + dates[i].text
            val time = if (i == 0) start else end
            times[i].text = time?.let(ctx::timeLabel) ?: getString(R.string.add_end_time)
            times[i].contentDescription = caption + ", " + times[i].text
            times[i].visibility = if (allDay.isChecked) View.GONE else View.VISIBLE
        }
        dial.bind(start, importedColor ?: color.argb, Color.rgb(34, 28, 37), allDay.isChecked)
    }

    private fun moveStart(day: LocalDate, time: LocalTime) {
        val endTime = end
        if (allDay.isChecked || endTime == null) {
            val days = (endDate.toEpochDay() - date.toEpochDay()).coerceAtLeast(0)
            date = day
            start = time
            endDate = day.plusDays(days).coerceAtMost(LocalDate.of(9999, 12, 31))
            return
        }
        val duration = Duration.between(date.atTime(start), endDate.atTime(endTime))
        date = day
        start = time
        val nextEnd = day.atTime(time).plus(if (duration.isNegative || duration.isZero) Duration.ofHours(1) else duration)
            .coerceAtMost(LocalDateTime.of(9999, 12, 31, 23, 59))
        endDate = nextEnd.toLocalDate()
        end = nextEnd.toLocalTime()
    }

    override fun pickedTime(first: Boolean, value: LocalTime) {
        if (first) moveStart(date, value) else end = value
        refresh()
    }

    private fun pickDate(first: Boolean) {
        val day = if (first) date else endDate
        if (childFragmentManager.findFragmentByTag("date") == null)
            EventDatePicker.new(day, first, style).show(childFragmentManager, "date")
    }

    override fun pickedDate(first: Boolean, day: LocalDate) {
        if (first) moveStart(day, start) else endDate = day
        refresh()
    }

    private var submitted = false

    private fun save() = saveChecked(false)

    private fun saveChecked(confirmed: Boolean) {
        if (submitted) return
        val title = nameField.text.toString().trim()
        if (title.isEmpty()) {
            showError(R.string.title_required)
            nameField.requestFocus()
            nameField.indicateError()
            return
        }
        val timed = !allDay.isChecked
        val endTime = end.takeIf { timed }
        if (endDate < date || (endTime != null && endDate.atTime(endTime) <= date.atTime(start))) {
            val target = if (endDate < date) dates[1].parent as View else times[1]
            target.indicateError()
            showError(R.string.time_order_full)
            return
        }
        val event = CalendarEvent(arguments.getString("eventId")!!, title, date, start.takeIf { timed },
            endTime, color, notesField.text.toString().trim(), endDate, importedColor,
            additional + listOfNotNull(reminderMinutes), starField.isChecked, prepField.text.toString().trim(),
            calendar.id, locationField.text.toString().trim())
        val originalStart = arguments.getString("start").takeUnless { arguments.getBoolean("allDay") }
        val sameStart = arguments.getBoolean("editing") &&
            arguments.getString("date") == event.date.toString() && originalStart == event.start?.toString()
        val previous = if (sameStart) arguments.getIntArray("original")?.toSet().orEmpty() else emptySet()
        val changed = event.reminders - previous
        if (changed.isNotEmpty()) {
            if (changed.any { EventReminders.trigger(event.date, event.start, it) <= System.currentTimeMillis() }) {
                showError(R.string.reminder_past)
                return
            }
            if (askNotificationPermission(SAVE_PERMISSION)) return
            if (!EventReminders.enabled(ctx)) {
                showError(R.string.reminder_disabled)
                return
            }
        }
        if (arguments.getBoolean("planned") && !confirmed) {
            val conflict = store.events.firstOrNull(event::conflictsWith)
            val elapsed = timed && date.atTime(start) < java.time.LocalDateTime.now()
            if (conflict != null || elapsed) {
                val warning = if (conflict != null) getString(R.string.overlap_message, conflict.title)
                    else getString(R.string.slot_changed)
                calendarPopup(ctx, style, getString(R.string.save_overlap), ctx.label(warning, 15, style.ink),
                    R.string.save_anyway) { saveChecked(true) }.show()
                return
            }
        }
        submitted = true
        (activity as MainActivity).saveEvent(event, saveTemplate.isChecked)
        dismiss()
    }

    internal fun pickedReminder(value: Int?) {
        overrideDefaults = true
        if (adding) {
            if (value != null && value != reminderMinutes) additional.add(value)
        } else {
            reminderMinutes = value ?: additional.minOrNull()
            reminderMinutes?.let { additional.remove(it) }
        }
        adding = false
        refresh()
        if (value != null && !askNotificationPermission(CHOOSE_PERMISSION) && !EventReminders.enabled(ctx)) {
            showError(R.string.reminder_disabled)
        }
    }

    private fun showError(message: Int) {
        if (message == R.string.reminder_past || message == R.string.reminder_disabled) reminderButton.indicateError()
        (activity as MainActivity).showError(message)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CHOOSE_PERMISSION || requestCode == SAVE_PERMISSION) {
            if (grantResults.firstOrNull() != android.content.pm.PackageManager.PERMISSION_GRANTED ||
                !EventReminders.enabled(ctx)) showError(R.string.reminder_disabled)
            else if (requestCode == SAVE_PERMISSION) save()
        }
    }

    private fun confirmDelete() {
        val prompt = ctx.label(getString(R.string.delete_named_event, nameField.text.toString().trim()), 16, style.ink).apply {
            setPadding(dp(8), dp(16), dp(8), dp(12))
        }
        calendarPopup(ctx, style, getString(R.string.delete_event), prompt, R.string.delete_event) {
            (activity as MainActivity).deleteEvent(arguments.getString("eventId")!!)
            dismiss()
        }.show()
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("location", locationField.text.toString())
        out.putString("calendar", calendar.id)
        out.putBoolean("override", overrideDefaults)
        out.putBoolean("template", saveTemplate.isChecked)
        out.putBoolean("expanded", (saveTemplate.parent as View).visibility == View.VISIBLE)
        out.putIntArray("additional", additional.toIntArray())
        out.putBoolean("adding", adding)
        out.putString("date", date.toString())
        out.putString("endDate", endDate.toString())
        out.putString("start", start.toString())
        out.putString("end", end?.toString())
        importedColor?.let { out.putInt("importedColor", it) }
        reminderMinutes?.let { out.putInt("reminder", it) }
        out.putString("color", color.name)
        out.putString("title", nameField.text.toString())
        out.putBoolean("starred", starField.isChecked)
        out.putString("prep", prepField.text.toString())
        out.putString("notes", notesField.text.toString())
        out.putBoolean("allDay", allDay.isChecked)
    }

    companion object {
        private const val CHOOSE_PERMISSION = 40
        private const val SAVE_PERMISSION = 41

        internal fun new(date: LocalDate, event: CalendarEvent?, style: CalendarStyle, fromTemplate: Boolean = false,
                         opening: Opening? = null) = EventEditorDialog().apply {
            val end = opening?.end?.toLocalTime() ?: if (event?.start == null) LocalTime.of(10, 0) else event.end
            arguments = Bundle().apply {
                event?.importedColor?.let { putInt("importedColor", it) }
                val leads = event?.reminders.orEmpty().sorted()
                leads.firstOrNull()?.let { putInt("reminder", it) }
                putIntArray("original", leads.toIntArray())
                putIntArray("additional", leads.drop(1).toIntArray())
                putString("location", event?.location.orEmpty())
                putString("calendar", event?.calendarId ?: PERSONAL)
                putBoolean("fromTemplate", fromTemplate)
                putString("style", style.name)
                putString("eventId", event?.id ?: UUID.randomUUID().toString())
                putBoolean("editing", event != null && !fromTemplate)
                putString("date", (event?.date ?: date).toString())
                putString("endDate", (event?.endDate ?: date).toString())
                putString("title", event?.title.orEmpty())
                putBoolean("starred", event?.starred == true)
                putString("prep", event?.prepNote.orEmpty())
                putString("notes", event?.notes.orEmpty())
                putBoolean("planned", opening != null)
                putString("start", (opening?.start?.toLocalTime() ?: event?.start ?: LocalTime.of(9, 0)).toString())
                putString("end", end?.toString())
                putString("color", (event?.color ?: EventColor.VIOLET).name)
                putBoolean("allDay", event != null && event.start == null)
            }
        }
    }
}
