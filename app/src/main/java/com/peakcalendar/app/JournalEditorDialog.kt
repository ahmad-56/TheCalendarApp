package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

@Suppress("DEPRECATION")
class JournalEditorDialog : DialogFragment(), EventTimePicker.Listener {
    private lateinit var ctx: ContextThemeWrapper
    private lateinit var style: CalendarStyle
    private lateinit var day: LocalDate
    private lateinit var titleField: EditText
    private lateinit var notesField: EditText
    private lateinit var placeField: EditText
    private lateinit var timeButton: Button
    private lateinit var clearTime: Button
    private lateinit var mapButton: Button
    private lateinit var clearMap: Button
    private lateinit var error: TextView
    private lateinit var actions: PopupActions
    private var time: LocalTime? = null
    private var pin: JournalPin? = null
    private var writing = false

    override fun onCreateDialog(saved: Bundle?): Dialog {
        style = CalendarStyle.valueOf(arguments.getString("style")!!)
        ctx = ContextThemeWrapper(activity, if (style.dark) R.style.CalendarDialogDark else R.style.CalendarDialogLight)
        day = LocalDate.parse(arguments.getString("day"))
        val draft = saved ?: arguments
        time = draft.getString("time")?.let(LocalTime::parse)
        pin = draft.journalPin()
        titleField = field(R.string.journal_title_hint, draft.getString("title"), 200).apply { id = R.id.journal_title }
        notesField = field(R.string.journal_notes_hint, draft.getString("notes"), 40_000, multiline = true).apply {
            id = R.id.journal_notes
        }
        placeField = field(R.string.journal_place_hint, draft.getString("place"), 160).apply { id = R.id.journal_place }
        timeButton = ctx.journalAction(style, R.string.journal_add_time) { chooseTime() }.apply { id = R.id.journal_time }
        clearTime = ctx.journalAction(style, R.string.journal_clear) { setTime(null) }.apply {
            contentDescription = getString(R.string.journal_clear_time)
        }
        mapButton = ctx.journalAction(style, R.string.journal_choose_map) { chooseMap() }.apply { id = R.id.journal_map }
        clearMap = ctx.journalAction(style, R.string.journal_clear) { pickedPin(null) }.apply {
            contentDescription = getString(R.string.journal_clear_map)
        }
        error = ctx.label("", 14, style.ink, true).apply {
            visibility = View.GONE
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            isFocusableInTouchMode = true
            append(ctx.label(ctx.calendarDate(day, year = true), 14, style.muted, true))
            append(titleField)
            append(notesField)
            val details = ctx.line().apply {
                val layout = resources.configuration
                val compact = layout.fontScale > 1.15f || layout.screenWidthDp < 365
                if (compact) orientation = LinearLayout.VERTICAL
                val clock = controlRow(timeButton, clearTime, R.drawable.note_clock)
                val location = controlRow(mapButton, clearMap, R.drawable.note_pin)
                if (compact) {
                    addView(clock, -1, -2)
                    addView(location, -1, -2)
                } else {
                    grow(clock)
                    grow(location, 6)
                }
            }
            append(View(ctx).apply { setBackgroundColor(style.rule); minimumHeight = ctx.dp(1) })
            addView(details)
            addView(View(ctx).apply { setBackgroundColor(style.rule) }, -1, ctx.dp(1))
            append(placeField)
            if (arguments.getBoolean("editing")) {
                addView(ctx.trashAction(style) { if (!writing) confirmDelete() }.apply {
                    contentDescription = getString(R.string.journal_delete)
                }, LinearLayout.LayoutParams(ctx.dp(48), ctx.dp(48)).apply {
                    gravity = Gravity.END
                    topMargin = ctx.dp(8)
                })
            }
            append(error)
            requestFocus()
        }
        updateDetails()
        actions = PopupActions(ctx, style, R.string.save, android.R.string.cancel, ::dismiss, ::save).apply {
            primaryButton.id = R.id.journal_save
        }
        val heading = if (arguments.getBoolean("editing")) R.string.journal_edit else R.string.journal_new
        return calendarPopup(ctx, style, getString(heading), content, actions).apply {
            window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
    }

    private fun field(hint: Int, value: String?, limit: Int, multiline: Boolean = false) = EditText(ctx).apply {
        isSaveEnabled = false
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
            (if (multiline) InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0)
        filters = arrayOf(InputFilter.LengthFilter(limit))
        setHint(hint)
        setText(value.orEmpty())
        val title = hint == R.string.journal_title_hint
        textSize = if (title) 21f else 16f
        typeface = resources.getFont(if (title) R.font.dm_sans_display else R.font.dm_sans)
        setTextColor(style.ink)
        setHintTextColor(style.muted)
        background = null
        setPadding(0, ctx.dp(4), 0, ctx.dp(4))
        minHeight = ctx.dp(48)
        if (multiline) {
            gravity = Gravity.TOP or Gravity.START
            minLines = 4
            maxLines = 8
        }
    }

    private fun LinearLayout.append(view: View) {
        addView(view, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(10) })
    }

    private fun controlRow(primary: Button, clear: Button, icon: Int) = ctx.line().apply {
        primary.apply {
            background = ctx.ripple(style, android.graphics.Color.TRANSPARENT, 8)
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            textSize = 14f
            minWidth = 0
            setPadding(0, 0, 0, 0)
            compoundDrawablePadding = ctx.dp(6)
            setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
            compoundDrawableTintList = android.content.res.ColorStateList.valueOf(style.ink)
        }
        grow(primary)
        clear.apply {
            text = "×"
            textSize = 20f
            minWidth = 0
            setPadding(0, 0, 0, 0)
            background = ctx.ripple(style, android.graphics.Color.TRANSPARENT, 8)
        }
        addView(clear, ctx.dp(48), ctx.dp(48))
    }

    private fun chooseTime() {
        if (writing || childFragmentManager.findFragmentByTag("journal-time") != null) return
        val initial = time ?: LocalTime.now().withSecond(0).withNano(0)
        EventTimePicker.new(initial, true, style, R.string.journal_time_label).show(childFragmentManager, "journal-time")
    }

    private fun chooseMap() {
        if (writing || childFragmentManager.findFragmentByTag("journal-map") != null) return
        AccessDialog.ask(childFragmentManager, style)
    }

    internal fun openApprovedMap() {
        if (!writing && !childFragmentManager.isStateSaved && childFragmentManager.findFragmentByTag("journal-map") == null)
            JournalMapDialog.new(style, pin).show(childFragmentManager, "journal-map")
    }

    override fun pickedTime(first: Boolean, value: LocalTime) = setTime(value)

    private fun setTime(value: LocalTime?) {
        time = value
        updateDetails()
    }

    internal fun pickedPin(value: JournalPin?) {
        pin = value
        if (value == null) placeField.text.clear()
        updateDetails()
    }

    private fun updateDetails() {
        timeButton.text = time?.let(ctx::timeLabel)
            ?: getString(R.string.journal_add_time)
        mapButton.text = pin?.let { getString(R.string.journal_location) }
            ?: getString(R.string.journal_choose_map)
        timeButton.contentDescription = time?.let { getString(R.string.journal_time_value, ctx.timeLabel(it)) } ?: timeButton.text
        mapButton.contentDescription = pin?.let { getString(R.string.journal_map_value, ctx.pinLabel(it)) } ?: mapButton.text
        clearTime.visibility = if (time == null) View.GONE else View.VISIBLE
        clearMap.visibility = if (pin == null) View.GONE else View.VISIBLE
        placeField.visibility = clearMap.visibility
    }

    private fun save() {
        if (writing) return
        val title = titleField.text.toString().trim()
        val notes = notesField.text.toString()
        if (title.isEmpty() && notes.isBlank() && pin == null) {
            showError(R.string.journal_entry_required)
            return
        }
        write(delete = false, entry = JournalEntry(arguments.getString("id")!!, day, title, notes, time, pin,
            placeField.text.toString().trim()))
    }

    private fun confirmDelete() {
        if (writing) return
        val prompt = ctx.label(getString(R.string.journal_delete_prompt), 16, style.ink).apply {
            setPadding(ctx.dp(3), ctx.dp(13), ctx.dp(3), ctx.dp(5))
        }
        calendarPopup(ctx, style, getString(R.string.journal_delete), prompt, R.string.journal_delete) {
            write(delete = true)
        }.show()
    }

    private fun write(delete: Boolean, entry: JournalEntry? = null) {
        val host = activity as MainActivity
        setWriting(true)
        error.visibility = View.GONE
        val completed: (Boolean) -> Unit = { success ->
            if (isAdded && !host.isDestroyed) {
                setWriting(false)
                if (success) {
                    host.journalChanged(day, if (delete) R.string.journal_deleted else R.string.journal_saved)
                    dismissAllowingStateLoss()
                } else showError(if (delete) R.string.journal_delete_failed else R.string.journal_save_failed)
            }
        }
        if (delete) host.journalStore.delete(arguments.getString("id")!!, completed)
        else host.journalStore.save(requireNotNull(entry), completed)
    }

    private fun setWriting(busy: Boolean) {
        writing = busy
        isCancelable = !busy
        listOf(titleField, notesField, timeButton, clearTime, mapButton, clearMap, placeField,
            actions.primaryButton, actions.secondaryButton).forEach { it.isEnabled = !busy }
    }

    private fun showError(message: Int) {
        error.setText(message)
        error.visibility = View.VISIBLE
        error.post { error.requestRectangleOnScreen(android.graphics.Rect(0, 0, error.width, error.height)) }
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("title", titleField.text.toString())
        out.putString("notes", notesField.text.toString())
        out.putString("time", time?.toString())
        out.putString("place", placeField.text.toString())
        out.putJournalPin(pin)
    }

    companion object {
        internal fun new(day: LocalDate, entry: JournalEntry?, style: CalendarStyle) = JournalEditorDialog().apply {
            arguments = Bundle().apply {
                putString("id", entry?.id ?: UUID.randomUUID().toString())
                putString("day", day.toString())
                putString("style", style.name)
                putBoolean("editing", entry != null)
                putString("title", entry?.title)
                putString("notes", entry?.notes)
                putString("time", entry?.time?.toString())
                putString("place", entry?.place)
                putJournalPin(entry?.pin)
            }
        }
    }
}

internal fun Bundle.putJournalPin(pin: JournalPin?) {
    if (pin == null) return
    putDouble("latitude", pin.latitude)
    putDouble("longitude", pin.longitude)
}

internal fun Bundle.journalPin() = if (containsKey("latitude") && containsKey("longitude")) {
    JournalPin(getDouble("latitude"), getDouble("longitude"))
} else null
