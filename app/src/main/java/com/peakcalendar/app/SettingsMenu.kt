package com.peakcalendar.app

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch

/** A section uses one outlined header and one inset panel for all of its related controls. */
internal class SettingsMenu(
    private val host: Context,
    private val style: CalendarStyle,
    initial: Int,
    private val changed: (Int) -> Unit
) {
    val layout = host.stack().apply {
        setPadding(host.dp(16), 0, host.dp(16), host.dp(24))
    }
    val scroll = ScrollView(host).apply {
        isVerticalScrollBarEnabled = false
        addView(layout)
    }
    private var expanded = initial
    private val sections = mutableListOf<Section>()
    private val activeFill = if (style.dark) style.highlight else style.cover
    private val activeInk = if (style.dark) style.onHighlight else style.ink

    fun heading(text: Int) = layout.below(host.label(host.getString(text), 15, style.muted, true).apply {
        if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
    }, 20)

    fun section(title: Int, summary: String): LinearLayout {
        val section = Section(title, summary)
        sections.add(section)
        layout.below(section.header, 10)
        layout.addView(section.body, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(host.dp(6), host.dp(5), host.dp(6), 0)
        })
        section.update()
        return section.body
    }

    private inner class Section(private val title: Int, private val summary: String) {
        val label = host.label(host.getString(title), 17, style.ink, true)
        val arrow = ImageView(host).apply {
            setImageResource(R.drawable.month_next)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val header = host.line().apply {
            minimumHeight = host.dp(59)
            setPadding(host.dp(15), host.dp(10), host.dp(14), host.dp(12))
            isFocusable = true
            foreground = host.ripple(style, Color.TRANSPARENT, 15)
            grow(host.stack().apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                addView(label)
            })
            addView(arrow, host.dp(22), host.dp(22))
            onCalendarClick {
                layout.moveSections()
                expanded = if (expanded == title) 0 else title
                changed(expanded)
                sections.forEach { it.update() }
                if (expanded == title) reveal()
            }
        }
        val body = host.stack().apply {
            tag = title
            val fill = if (style.dark) style.tileOne else run {
                Color.rgb((Color.red(style.tileOne) + Color.red(style.surface)) / 2,
                    (Color.green(style.tileOne) + Color.green(style.surface)) / 2,
                    (Color.blue(style.tileOne) + Color.blue(style.surface)) / 2)
            }
            background = host.shape(fill, 12).apply { setStroke(host.dp(1), style.edge) }
            setPadding(host.dp(12), host.dp(4), host.dp(12), host.dp(4))
            dividerDrawable = GradientDrawable().apply {
                setColor((style.ink and 0xffffff) or 0x32000000)
                setSize(1, host.dp(1))
            }
            showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
        }

        private val panel = host.panel(style, style.surface, 14, 2)
        private val face = panel.getDrawable(1) as GradientDrawable
        private var tint: android.animation.ValueAnimator? = null

        fun update() {
            val open = title == expanded
            if (header.background === panel && header.isSelected == open) return
            body.showPanel(open)
            header.isSelected = open
            header.background = panel
            tint?.cancel()
            val color = if (open) activeFill else style.surface
            if (header.isLaidOut && host.motionAllowed()) {
                tint = android.animation.ValueAnimator.ofArgb(face.color?.defaultColor ?: style.surface, color).apply {
                    duration = 160
                    addUpdateListener { face.setColor(it.animatedValue as Int) }
                    start()
                }
            } else face.setColor(color)
            val state = host.getString(if (open) R.string.section_expanded else R.string.section_collapsed)
            header.contentDescription = listOf(label.text, summary, state).joinToString(", ")
            label.setTextColor(if (open) activeInk else style.ink)
            arrow.setColorFilter(if (open) activeInk else style.ink)
            arrow.turnTo(if (!open) 0f else if (header.layoutDirection == View.LAYOUT_DIRECTION_RTL) -90f else 90f)
        }

        // Use the final positions, including the space freed by the previous section.
        private fun reveal() {
            scroll.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    scroll.viewTreeObserver.removeOnPreDrawListener(this)
                    if (title == expanded) {
                        val start = (header.top - host.dp(8)).coerceAtLeast(0)
                        val limit = (body.bottom + host.dp(14) - scroll.height).coerceIn(0, start)
                        scroll.scrollTo(0, scroll.scrollY.coerceIn(limit, start))
                    }
                    return true
                }
            })
        }
    }
}

internal fun Context.settingLink(style: CalendarStyle, value: String, action: () -> Unit) =
    peakButton(style, value, click = action).apply {
        gravity = Gravity.CENTER_VERTICAL or Gravity.START
        minimumHeight = dp(52)
        setPadding(dp(3), dp(8), dp(3), dp(8))
        background = ripple(style, Color.TRANSPARENT, 8)
        stateListAnimator = null
        compoundDrawablePadding = dp(8)
        setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.month_next, 0)
        compoundDrawableTintList = ColorStateList.valueOf(style.ink)
    }

internal fun Switch.inSettings(style: CalendarStyle) = apply {
    setPadding(context.dp(3), context.dp(8), context.dp(3), context.dp(8))
    background = context.ripple(style, Color.TRANSPARENT, 8)
    minimumHeight = context.dp(52)
    textSize = 15f
    switchPadding = context.dp(12)
    val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
    trackTintList = null
    thumbTintList = null
    trackDrawable = context.shape(style.surface, 14, style.edge).apply {
        setSize(context.dp(46), context.dp(24))
        color = ColorStateList(states, intArrayOf(style.highlight, style.surface))
    }
    thumbDrawable = context.shape(style.ink, 14, style.edge).apply {
        setSize(context.dp(24), context.dp(24))
        color = ColorStateList(states, intArrayOf(style.onHighlight, style.ink))
    }
}
