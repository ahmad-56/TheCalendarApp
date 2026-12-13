package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import java.text.NumberFormat
import java.time.LocalDate
import java.util.UUID

internal sealed interface ImportState {
    data object Reading : ImportState
    data object Saving : ImportState
    data class Preview(val filename: String?, val events: List<CalendarEvent>, val existing: Int,
        val skipped: Int, val limitedSeries: Boolean, val existingDate: LocalDate?) : ImportState
    data class Complete(val added: Int, val date: LocalDate?) : ImportState
    data class Error(val message: Int) : ImportState
}

@Suppress("DEPRECATION")
class CalendarImportDialog : DialogFragment() {
    private lateinit var store: EventStore
    private lateinit var style: CalendarStyle
    private lateinit var body: LinearLayout
    private lateinit var actions: PopupActions
    private var announcedError: Int? = null
    private val session get() = arguments.getString("session")!!
    private var state: ImportState = ImportState.Reading
    private val changed: () -> Unit = { showState(store.importState) }

    override fun onCreateDialog(saved: Bundle?): Dialog {
        val host = activity as MainActivity
        announcedError = saved?.getInt("announcedError")?.takeIf { it != 0 }
        store = EventStore.get(host.application)
        style = CalendarStyle.valueOf(arguments.getString("style")!!)
        body = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(host.dp(4), host.dp(12), host.dp(4), host.dp(5))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        actions = PopupActions(host, style, R.string.import_action, android.R.string.cancel, ::dismiss) {
            when (val current = state) {
                is ImportState.Preview -> when {
                    current.events.isNotEmpty() -> store.commitImport(session)
                    current.existingDate != null -> {
                        dismiss()
                        host.viewImportedDate(current.existingDate)
                    }
                    else -> host.chooseCalendarFile()
                }
                is ImportState.Error -> host.chooseCalendarFile()
                is ImportState.Complete -> {
                    dismiss()
                    current.date?.let(host::viewImportedDate)
                }
                else -> Unit
            }
        }
        if (saved != null && saved.containsKey("added")) {
            showState(ImportState.Complete(saved.getInt("added"), saved.getString("date")?.let(LocalDate::parse)))
        } else {
            store.readImport(session, Uri.parse(arguments.getString("uri")))
            changed()
        }
        return calendarPopup(host, style, getString(R.string.import_calendar), body, actions)
    }

    override fun onStart() {
        super.onStart()
        if (state !is ImportState.Complete) {
            store.importChanged = changed
            changed()
        }
    }

    override fun onStop() {
        if (store.importChanged === changed) store.importChanged = null
        super.onStop()
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        announcedError?.let { out.putInt("announcedError", it) }
        (state as? ImportState.Complete)?.let {
            out.putInt("added", it.added)
            out.putString("date", it.date?.toString())
        }
    }

    override fun onDestroy() {
        if (isRemoving) store.releaseImport(session)
        super.onDestroy()
    }

    private fun showState(value: ImportState) {
        state = value
        val ctx = body.context
        body.removeAllViews()
        fun line(text: String, heading: Boolean = false) {
            body.addView(ctx.label(text, if (heading) 18 else 14, if (heading) style.ink else style.muted, heading).apply {
                setPadding(ctx.dp(4), ctx.dp(4), ctx.dp(4), ctx.dp(5))
            })
        }
        fun count(id: Int, n: Int) = resources.getQuantityString(id, n, n)
        isCancelable = value != ImportState.Saving
        actions.secondaryButton.setText(if (value is ImportState.Complete) R.string.done else android.R.string.cancel)
        actions.secondaryButton.visibility = if (value == ImportState.Saving) View.GONE else View.VISIBLE
        val busy = value == ImportState.Reading || value == ImportState.Saving
        actions.primaryButton.visibility = if (busy) View.GONE else View.VISIBLE
        actions.visibility = if (value == ImportState.Saving) View.GONE else View.VISIBLE
        when (value) {
            ImportState.Reading -> line(getString(R.string.import_reading))
            ImportState.Saving -> line(getString(R.string.import_saving))
            is ImportState.Error -> {
                line(getString(value.message))
                body.post {
                    if (dialog?.isShowing == true && state == value && announcedError != value.message) {
                        announcedError = value.message
                        (activity as MainActivity).showError(value.message)
                    }
                }
                actions.primaryButton.setText(R.string.choose_file)
            }
            is ImportState.Preview -> {
                value.filename?.let { line(it) }
                val n = value.events.size
                line(when {
                    n > 0 -> count(R.plurals.ready_to_import, n)
                    value.existing > 0 -> getString(R.string.already_imported)
                    else -> getString(R.string.import_empty)
                }, true)
                if (n > 0) {
                    val list = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        background = ctx.shape(style.tileOne, style.controlRadius)
                        setPadding(ctx.dp(12), ctx.dp(4), ctx.dp(12), ctx.dp(8))
                    }
                    value.events.take(3).forEach { event ->
                        list.addView(ctx.label(event.title, 16, style.ink, true).apply {
                            maxLines = 2
                            ellipsize = android.text.TextUtils.TruncateAt.END
                            setPadding(0, ctx.dp(6), 0, 0)
                        })
                        val date = ctx.calendarDate(event.date, weekday = false, year = true)
                        list.addView(ctx.label(date + " · " + (event.start?.let(ctx::timeLabel) ?: getString(R.string.all_day)), 13, style.ink))
                    }
                    if (n > 3) {
                        val more = NumberFormat.getIntegerInstance(resources.configuration.locales[0]).format(n - 3)
                        list.addView(ctx.label(getString(R.string.more_events, more), 13, style.ink, true))
                    }
                    body.addView(list)
                }
                if (value.existing > 0) line(count(R.plurals.import_existing, value.existing))
                if (value.skipped > 0) line(count(R.plurals.import_skipped, value.skipped))
                if (value.limitedSeries) line(getString(R.string.series_range))
                actions.primaryButton.setText(when {
                    n > 0 -> R.string.import_action
                    value.existingDate != null -> R.string.show_events
                    else -> R.string.choose_file
                })
                if (n == 0 && value.existing > 0) actions.secondaryButton.setText(R.string.done)
            }
            is ImportState.Complete -> {
                body.addView(ctx.line().apply {
                    addView(StatusBadge(ctx).apply { bind(style, true) }, ctx.dp(30), ctx.dp(30))
                    grow(ctx.label(count(R.plurals.imported_count, value.added), 18, style.ink, true), 8)
                })
                actions.primaryButton.setText(if (value.date != null) R.string.show_events else R.string.done)
                if (value.date == null) actions.secondaryButton.visibility = View.GONE
            }
        }
    }

    companion object {
        internal fun new(uri: Uri, style: CalendarStyle) = CalendarImportDialog().apply {
            arguments = Bundle().apply {
                putString("uri", uri.toString())
                putString("style", style.name)
                putString("session", UUID.randomUUID().toString())
            }
        }
    }
}
