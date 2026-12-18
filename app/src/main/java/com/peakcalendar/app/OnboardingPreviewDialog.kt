package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.content.DialogInterface
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputFilter
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.WeekFields
import java.time.format.TextStyle
import java.util.UUID

@Suppress("DEPRECATION")
class OnboardingPreviewDialog : DialogFragment() {
    private enum class Step { WELCOME, CHOICE, REVIEW, DATE, EMPTY, EVENT, STARRED, FINISH }
    private val host get() = activity as MainActivity
    private val store get() = EventStore.get(host.application)
    private val replay get() = arguments.getBoolean("replay")
    private val locale get() = resources.configuration.locales[0]
    private lateinit var style: CalendarStyle
    private lateinit var root: FrameLayout
    private lateinit var first: DayOfWeek
    private lateinit var reminders: Set<Int>
    private lateinit var name: EditText
    private var step = Step.WELCOME
    private var greeted = false
    private var today = LocalDate.now()
    private val tomorrow get() = today.plusDays(1)
    private var session: String? = null
    private var uri: Uri? = null
    private var added = 0
    private var imported: LocalDate? = null
    private val changed: () -> Unit = { if (step == Step.REVIEW && session != null) draw() }

    companion object {
        internal fun new(replay: Boolean, first: DayOfWeek) = OnboardingPreviewDialog().apply {
            arguments = Bundle().apply {
                putBoolean("replay", replay)
                putInt("first", first.value)
            }
        }
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("step", step.name)
        out.putBoolean("greeted", greeted)
        out.putInt("first", first.value)
        out.putString(DEFAULT_REMINDERS, reminders.encoded())
        out.putString("name", name.text.toString())
        out.putString("session", session)
        out.putString("uri", uri?.toString())
        out.putInt("added", added)
        out.putString("date", imported?.toString())
        out.putString("today", today.toString())
    }

    override fun onCreateDialog(saved: Bundle?): Dialog {
        style = host.currentCalendarStyle()
        first = DayOfWeek.of((saved ?: arguments).getInt("first"))
        reminders = saved?.getString(DEFAULT_REMINDERS)?.leads() ?: host.defaultReminders
        if (saved != null) {
            step = Step.valueOf(saved.getString("step")!!)
            greeted = saved.getBoolean("greeted")
            session = saved.getString("session")
            uri = saved.getString("uri")?.let(Uri::parse)
            added = saved.getInt("added")
            imported = saved.getString("date")?.let(LocalDate::parse)
            today = LocalDate.parse(saved.getString("today"))
        }
        name = host.peakInput(style, R.string.onboarding_placeholder, saved?.getString("name").orEmpty()).apply {
            id = R.id.onboarding_name
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            filters = arrayOf(InputFilter.LengthFilter(32))
            isSaveEnabled = false
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        }
        root = FrameLayout(host).apply { fitsSystemWindows = true }
        return Dialog(host, R.style.CalendarTheme).apply {
            setContentView(root)
            setCanceledOnTouchOutside(false)
            window!!.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                applyCalendarBars(style)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog.window!!.setLayout(-1, -1)
        session?.let {
            store.importChanged = changed
            store.readImport(it, requireNotNull(uri))
        }
        draw()
    }

    override fun onStop() {
        if (store.importChanged === changed) store.importChanged = null
        super.onStop()
    }

    override fun onCancel(dialog: DialogInterface) {
        host.endPractice()
        release()
        if (!replay) host.completeSetup(null)
        super.onCancel(dialog)
    }

    private fun release() {
        if (store.importChanged === changed) store.importChanged = null
        session?.let(store::releaseImport)
        session = null
        uri = null
    }

    internal fun review(file: Uri) {
        if (replay || step !in listOf(Step.CHOICE, Step.REVIEW)) return
        release()
        uri = file
        val token = UUID.randomUUID().toString()
        session = token
        store.importChanged = changed
        store.readImport(token, file)
        go(Step.REVIEW)
    }

    private fun go(next: Step) {
        if (step == Step.WELCOME) {
            host.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(name.windowToken, 0)
            name.clearFocus()
        }
        if (step == Step.REVIEW) release()
        step = next
        draw()
    }

    private fun finish() {
        host.endPractice()
        release()
        dismiss()
        if (!replay) host.completeSetup(imported)
    }

    private fun draw() {
        (name.parent as? LinearLayout)?.removeView(name)
        root.removeAllViews()
        isCancelable = session == null || store.importState != ImportState.Saving
        if (step <= Step.REVIEW) setup() else lesson()
    }

    private fun dp(value: Int) = host.dp(value)
    private fun label(text: String, size: Int = 16, bold: Boolean = false) =
        host.label(text, size, if (bold) style.ink else style.muted, bold)
    private fun label(id: Int, size: Int = 16, bold: Boolean = false) = label(getString(id), size, bold)
    private fun View.pad(x: Int, y: Int) = setPadding(dp(x), dp(y), dp(x), dp(y))

    private fun LinearLayout.action(text: String, click: () -> Unit) {
        below(host.peakButton(style, text, true, click).apply {
            id = R.id.onboarding_next
            minHeight = dp(56)
            textSize = 18f
        }, 14)
    }

    private fun link(text: Int, click: () -> Unit) = label(text, 15, true).apply {
        gravity = Gravity.CENTER
        minHeight = dp(48)
        pad(6, 0)
        id = R.id.onboarding_skip
        onCalendarClick(click)
    }

    private fun setup() {
        val welcome = step == Step.WELCOME
        val content = host.stack().apply {
            pad(21, 8)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val scroll = ScrollView(host).apply {
            isFillViewport = true
            addView(content)
        }
        root.background = host.onboardingPaper()
        root.addView(scroll, FrameLayout.LayoutParams(minOf(resources.displayMetrics.widthPixels, dp(490)), -1, Gravity.CENTER_HORIZONTAL))
        with(content) {
            below(host.line().apply {
                addView(ImageView(host).apply {
                    background = host.shape(style.iconBackground, 10)
                    setImageResource(style.artwork)
                }, dp(32), dp(32))
                grow(label(R.string.onboarding_brand, 23, true), 7)
                if (isCancelable) addView(link(if (welcome) R.string.onboarding_skip else R.string.onboarding_back) {
                    when (step) {
                        Step.WELCOME -> finish()
                        Step.CHOICE -> go(Step.WELCOME)
                        else -> go(Step.CHOICE)
                    }
                })
            }, 0)
            val fox = when (step) {
                Step.WELCOME -> R.drawable.banner_fox_sit
                Step.CHOICE -> R.drawable.banner_fox_run
                else -> R.drawable.banner_fox_nap
            }
            below(FrameLayout(host).apply {
                background = host.panel(style, style.surface, 22)
                setPadding(dp(2), dp(2), dp(5), dp(5))
                val w = minOf(resources.configuration.screenWidthDp, 490) - 42
                addView(OnboardingArt(host, style, fox, welcome && !greeted), -1, dp(w * 206 / 364))
                if (welcome) greeted = true
            }, 14)
            val title = when (step) {
                Step.WELCOME -> R.string.onboarding_intro
                Step.CHOICE -> R.string.onboarding_import
                else -> R.string.onboarding_review
            }
            below(label(title, 32, true).apply { letterSpacing = -.04f }, 24)
            when (step) {
                Step.WELCOME -> welcomeFields()
                Step.CHOICE -> choices()
                else -> reviewFields()
            }
            below(Space(host), 14)
        }
    }

    private fun LinearLayout.pushFooter() {
        addView(Space(host), LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun LinearLayout.welcomeFields() {
        below(label(R.string.onboarding_subtitle))
        below(label(R.string.onboarding_name, 16, true).apply { labelFor = name.id }, 20)
        below(name)
        below(label(R.string.onboarding_week, 16, true).apply { labelFor = R.id.onboarding_first }, 18)
        val week = host.line()
        val day = host.peakButton(style, "") {}.apply {
            id = R.id.onboarding_first
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            pad(14, 8)
            setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.month_next, 0)
            compoundDrawablesRelative[2].setTint(style.ink)
        }
        val days = DayOfWeek.entries.map { it.getDisplayName(TextStyle.FULL, locale) }
        fun update() {
            day.text = days[first.ordinal]
            week.removeAllViews()
            val start = WeekFields.of(first, 1).startOfWeek(today)
            repeat(7) { n ->
                val date = start.plusDays(n.toLong())
                week.grow(host.stack().apply {
                    val short = if (resources.configuration.fontScale > 1.1f || resources.configuration.screenWidthDp < 370)
                        TextStyle.NARROW else TextStyle.SHORT
                    below(label(date.dayOfWeek.getDisplayName(short, locale), 12).apply { gravity = Gravity.CENTER }, 0)
                    below(label(date.dayOfMonth.toString(), 15, true).apply {
                        gravity = Gravity.CENTER
                        minHeight = dp(38)
                        background = host.shape(if (date == today) style.cover else style.surface, 9, style.edge)
                    }, 5)
                }, if (n == 0) 0 else 4)
            }
        }
        update()
        day.onCalendarClick {
            host.choices(style, R.string.onboarding_week, days, first.ordinal) {
                first = DayOfWeek.entries[it]
                update()
            }
        }
        below(day)
        below(week, 14)
        below(host.defaultReminderControl(style, reminders) { reminders = it })
        pushFooter()
        below(label(if (replay) R.string.onboarding_sandbox else R.string.onboarding_offline, 14).apply {
            gravity = Gravity.CENTER
        }, 20)
        action(getString(R.string.onboarding_continue)) {
            if (!replay) {
                host.applyFirstDay(first)
                host.defaultReminders = reminders
            }
            go(Step.CHOICE)
        }
    }

    private fun LinearLayout.choices() {
        below(label(R.string.onboarding_choice))
        fun option(title: Int, detail: Int, icon: Int, fill: Int, idValue: Int, click: () -> Unit) {
            below(host.line().apply {
                id = idValue
                background = host.panel(style, style.surface, 15)
                pad(14, 16)
                addView(ImageView(host).apply {
                    background = host.shape(fill, 12, style.edge)
                    setImageResource(icon)
                    setColorFilter(style.ink)
                    pad(11, 11)
                }, dp(50), dp(50))
                grow(host.stack().apply {
                    below(label(title, 19, true), 0)
                    below(label(detail, 14), 3)
                }, 12)
                addView(label("›", 23, true))
                useAgendaPress()
                onCalendarClick(click)
            }, 18)
        }
        option(R.string.import_calendar, if (replay) R.string.onboarding_sample else R.string.onboarding_file,
            R.drawable.import_calendar, style.tileOne, R.id.onboarding_next) {
            if (replay) go(Step.REVIEW) else host.chooseCalendarFile()
        }
        option(R.string.onboarding_fresh, R.string.onboarding_own, R.drawable.note_plus, style.tileTwo,
            R.id.onboarding_alternative) { go(Step.DATE) }
        below(label(R.string.onboarding_hint, 14).apply { gravity = Gravity.CENTER }, 20)
        pushFooter()
        below(label(R.string.onboarding_later, 14).apply { gravity = Gravity.CENTER }, 22)
    }

    private fun LinearLayout.reviewFields() {
        val state = if (replay) null else store.importState
        when (state) {
            ImportState.Reading -> return below(label(R.string.import_reading))
            ImportState.Saving -> return below(label(R.string.import_saving))
            is ImportState.Complete -> {
                added = state.added
                imported = state.date
                return go(Step.DATE)
            }
            is ImportState.Error -> below(label(state.message))
            else -> {
                val preview = state as? ImportState.Preview
                val n = preview?.events?.size ?: 12
                below(label(if (replay) getString(R.string.onboarding_sample_file) else preview?.filename.orEmpty()))
                val rows = host.stack().apply {
                    background = host.shape(style.surface, 16, style.edge)
                    pad(3, 3)
                }
                fun row(title: Int, value: String, highlight: Boolean = false) {
                    rows.below(host.line().apply {
                        if (highlight) background = host.shape(style.tileOne, 13)
                        pad(13, 11)
                        grow(label(title, 16, highlight))
                        addView(label(value, 16, true))
                    }, 0)
                }
                row(R.string.onboarding_new, n.toString(), true)
                row(R.string.onboarding_duplicates, (preview?.existing ?: 2).toString())
                row(R.string.onboarding_skipped, (preview?.skipped ?: 0).toString())
                row(R.string.onboarding_calendar, getString(R.string.onboarding_personal))
                row(R.string.onboarding_reminders, getString(R.string.onboarding_off))
                below(rows, 18)
                if (preview?.limitedSeries == true) below(label(R.string.series_range, 14))
                below(label(if (n > 0) R.string.onboarding_unique else R.string.import_empty, 14))
                pushFooter()
                if (n > 0) action(resources.getQuantityString(R.plurals.onboarding_confirm, n, n)) {
                    if (replay) {
                        added = n
                        go(Step.DATE)
                    } else store.commitImport(requireNotNull(session))
                }
            }
        }
        below(host.peakButton(style, getString(R.string.choose_file)) {
            if (replay) go(Step.CHOICE) else host.chooseCalendarFile()
        }, 12)
    }

    private fun lesson() {
        root.background = null
        val finished = step == Step.FINISH
        val starred = step == Step.STARRED
        val event = CalendarEvent("practice", getString(R.string.onboarding_plan), tomorrow,
            LocalTime.of(10, 0), null, EventColor.CORAL, "", starred = starred)
        val plans = if (step >= Step.EVENT || added > 0) listOf(event) else emptyList()
        val target = if (finished) {
            host.endPractice()
            null
        } else host.practiceCalendar(today, first, plans)
        val body = host.stack().apply {
            background = host.panel(style, style.surface, 22)
            pad(20, 19)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val sheet = ScrollView(host).apply { addView(body) }
        fun pick() = go(if (added > 0) Step.EVENT else Step.EMPTY)
        val hit = View(host).apply {
            id = R.id.onboarding_date
            if (step == Step.DATE) {
                contentDescription = host.calendarDate(tomorrow)
                onCalendarClick { pick() }
            } else importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        with(body) {
            if (finished) {
                below(ImageView(host).apply {
                    setImageResource(R.drawable.banner_fox_sit)
                    minimumHeight = dp(74)
                }, 0)
                val greeting = if (name.text.isBlank()) getString(R.string.onboarding_ready)
                    else getString(R.string.onboarding_greeting, name.text.trim())
                below(label(greeting, 26, true).apply { gravity = Gravity.CENTER })
                val message = when {
                    replay -> getString(R.string.onboarding_sandbox)
                    added > 0 -> resources.getQuantityString(R.plurals.imported_count, added, added)
                    else -> getString(R.string.onboarding_complete)
                }
                below(label(message).apply { gravity = Gravity.CENTER })
                action(getString(when {
                    replay -> R.string.onboarding_replay_done
                    imported != null -> R.string.onboarding_show
                    else -> R.string.onboarding_finish
                }), ::finish)
            } else {
                below(host.line().apply {
                    addView(label(R.string.onboarding_practice, 14, true).apply {
                        background = host.shape(style.cover, 9)
                        pad(10, 6)
                        maxWidth = dp((resources.configuration.screenWidthDp / 2).coerceAtMost(160))
                    })
                    grow(Space(host))
                    addView(link(R.string.onboarding_skip_tour) { go(Step.FINISH) })
                }, 0)
                val (title, detail) = when (step) {
                    Step.DATE -> R.string.onboarding_tap to R.string.onboarding_pick
                    Step.EMPTY -> R.string.onboarding_make to R.string.onboarding_empty
                    Step.EVENT -> R.string.onboarding_star_title to R.string.onboarding_mark
                    else -> R.string.onboarding_gold_title to R.string.onboarding_gold
                }
                below(label(title, 26, true), 3)
                below(label(detail), 5)
                if (step != Step.DATE) sample(event)
                when (step) {
                    Step.DATE -> action(host.calendarDate(tomorrow), ::pick)
                    Step.EMPTY -> action(getString(R.string.onboarding_add)) { go(Step.EVENT) }
                    Step.EVENT -> action(getString(R.string.onboarding_star)) { go(Step.STARRED) }
                    else -> action(getString(R.string.onboarding_got_it)) { go(Step.FINISH) }
                }
            }
        }
        val shade = TourShade(host, target, sheet, hit, host.findViewById(R.id.calendar_scroll))
        root.addView(shade)
        target?.post { if (shade.isAttachedToWindow) shade.requestLayout() }
        if (host.motionAllowed()) {
            sheet.translationY = dp(14).toFloat()
            sheet.alpha = 0f
            sheet.animate().translationY(0f).alpha(1f).setDuration(240).start()
            if (step == Step.DATE || starred) target?.popIn()
        }
    }

    private fun LinearLayout.sample(event: CalendarEvent) {
        val card = host.stack().apply {
            background = host.shape(style.surface, 15, style.edge)
            pad(2, 2)
            below(label(getString(R.string.onboarding_day, host.calendarDate(tomorrow, weekday = false)), 16, true).apply {
                background = host.shape(style.tileTwo, 12)
                pad(12, 9)
            }, 0)
        }
        if (step == Step.EMPTY) {
            card.below(label(R.string.onboarding_none).apply { pad(12, 12) }, 0)
        } else {
            val title = label(event.title, 18, true).apply {
                id = R.id.onboarding_example
                background = ColorDrawable(Color.TRANSPARENT)
                pad(8, 0)
            }
            val row = EventTitleRow(host, style, title)
            val star = ImageButton(host).apply {
                id = R.id.onboarding_star
                setImageResource(if (event.starred) R.drawable.key_star else R.drawable.star_outline)
                if (!event.starred) setColorFilter(style.ink)
                background = null
                contentDescription = getString(if (event.starred) R.string.has_starred_event else R.string.onboarding_star)
                if (!event.starred) onCalendarClick { go(Step.STARRED) }
            }
            row.addView(star, dp(48), dp(48))
            card.below(host.line().apply {
                if (!event.starred && host.motionAllowed()) {
                    translationX = dp(20).toFloat()
                    animate().translationX(0f).setDuration(240).start()
                }
                pad(12, 8)
                addView(View(host).apply { background = host.shape(event.displayColor, 2) }, dp(4), dp(52))
                grow(host.stack().apply {
                    below(label(host.timeLabel(requireNotNull(event.start)), 14, true).apply { pad(8, 0) }, 0)
                    below(row, 0)
                })
            }, 0)
            row.onStarChanged(event.starred)
            if (event.starred) star.popIn()
        }
        below(card, 14)
    }
}
