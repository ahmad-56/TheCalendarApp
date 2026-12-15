package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.widget.*

internal fun Context.planIcon(res: Int, size: Int, tint: Int? = null) = ImageView(this).apply {
    setImageResource(res)
    tint?.let { setColorFilter(it) }
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
}

internal fun Context.planCard(style: CalendarStyle, fill: Int = style.surface) = stack().apply {
    background = panel(style, fill, style.radius)
    setPadding(dp(2), dp(2), dp(5), dp(5))
}

internal fun LinearLayout.separator(style: CalendarStyle) {
    val inset = context.dp(11)
    addView(View(context).apply { setBackgroundColor(style.rule) },
        LinearLayout.LayoutParams(-1, context.dp(1)).apply { marginStart = inset; marginEnd = inset })
}

internal fun Context.planTag(style: CalendarStyle, text: String, fill: Int) =
    label(text, 13, style.ink, true).apply {
        setPadding(dp(8), dp(4), dp(8), dp(4))
        background = shape(fill, 9)
    }

internal fun Context.durationText(minutes: Int) = when {
    minutes < 60 -> getString(R.string.plan_minutes, minutes)
    minutes % 60 == 0 -> getString(R.string.plan_hours, minutes / 60)
    else -> getString(R.string.plan_hm, minutes / 60, minutes % 60)
}

internal fun Context.timeRange(range: Opening) =
    getString(R.string.plan_range, planTime(range.start.toLocalTime()), planTime(range.end.toLocalTime()))

@Suppress("DEPRECATION")
abstract class PlannerSheet : DialogFragment() {
    protected val host get() = activity as MainActivity
    internal val store get() = EventStore.get(host.application)
    internal lateinit var style: CalendarStyle
    protected lateinit var content: LinearLayout
    protected lateinit var scroll: ScrollView
    private lateinit var title: TextView
    private lateinit var mark: ImageView
    private val refresh = { if (!store.loading) populate() }
    protected abstract val heading: Int
    protected abstract val icon: Int
    protected abstract fun populate()

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        style = host.currentCalendarStyle()
        val shell = host.stack().apply {
            setPadding(host.dp(16), host.dp(5), host.dp(16), host.dp(12))
            background = host.shape(style.paper, 22, style.edge)
        }
        val grip = FrameLayout(host).apply {
            addView(View(host).apply { background = host.shape(style.muted, 3) },
                FrameLayout.LayoutParams(host.dp(38), host.dp(4), Gravity.CENTER))
            contentDescription = getString(R.string.done)
            setOnClickListener { dismiss() }
            var down = 0f
            setOnTouchListener { gripView, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> down = e.rawY
                    MotionEvent.ACTION_UP -> if (e.rawY - down > host.dp(36)) gripView.performClick()
                }
                true
            }
        }
        shell.addView(grip, -1, host.dp(18))
        title = host.label(getString(heading), 23, style.ink, true).apply {
            contentDescription = getString(R.string.visible_scope, text)
            if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        }
        shell.addView(host.line().apply {
            mark = host.planIcon(icon, 29)
            addView(mark)
            grow(title, 8)
            addView(host.peakButton(style, "×", click = { dismiss() }).apply {
                textSize = 22f
                contentDescription = getString(R.string.done)
            }, host.dp(48), host.dp(48))
        })
        content = host.stack().apply { setPadding(0, host.dp(6), 0, host.dp(5)) }
        scroll = object : ScrollView(host) {
            override fun onMeasure(w: Int, h: Int) {
                val limit = resources.displayMetrics.heightPixels * 84 / 100 - host.dp(108)
                val bound = if (MeasureSpec.getMode(h) == MeasureSpec.UNSPECIFIED) limit else MeasureSpec.getSize(h)
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(minOf(bound, limit).coerceAtLeast(0), MeasureSpec.AT_MOST))
            }
        }.apply {
            id = R.id.planner_scroll
            isVerticalScrollBarEnabled = false
            addView(content)
        }
        shell.addView(scroll)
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

    protected fun setHeading(value: String) {
        mark.setImageResource(icon)
        title.text = value
        title.contentDescription = getString(R.string.visible_scope, value)
    }

    override fun onStart() {
        super.onStart()
        dialog.window?.setLayout(minOf(resources.displayMetrics.widthPixels, host.dp(560)), -2)
        store.observe(refresh)
        refresh()
    }

    override fun onStop() {
        store.remove(refresh)
        super.onStop()
    }

    internal fun refreshTime() {
        if (isAdded && dialog?.isShowing == true) refresh()
    }

    companion object { const val TAG = "planner" }
}
