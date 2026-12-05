package com.peakcalendar.app

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import kotlin.math.abs

/** Three visible values with a stationary selection window, as in Expressive Clock's alarm editor. */
internal class PickerWheel(
    context: Context, values: List<String>, initial: Int, name: String, private val palette: CalendarStyle, private val loop: Boolean = true, private val haptics: Boolean = false
) : FrameLayout(context) {
    private var scrolling = false
    private var lastTick = initial
    private var names = values
    var onSettled: (() -> Unit)? = null
    private val line = context.dp((44 * resources.configuration.fontScale.coerceAtLeast(1f)).toInt())
    private val list = ListView(context)
    private var first = positionFor(initial)
    private fun positionFor(index: Int) = if (loop) names.size * 100 + index else index + 1
    private fun valid(position: Int) = loop || position in 1..names.size

    init {
        addView(View(context).apply { background = context.shape(palette.tileOne, palette.controlRadius) },
            LayoutParams(-1, line, Gravity.CENTER))
        list.apply {
            contentDescription = name
            isVerticalScrollBarEnabled = false
            divider = null
            selector = ColorDrawable(Color.TRANSPARENT)
            adapter = object : BaseAdapter() {
                override fun getCount() = if (loop) names.size * 201 else names.size + 2
                override fun areAllItemsEnabled() = loop
                override fun isEnabled(position: Int) = valid(position)
                override fun getItem(position: Int) = if (loop) names[position % names.size] else names.getOrNull(position - 1).orEmpty()
                override fun getItemId(position: Int) = position.toLong()
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
                    ((convertView as? TextView) ?: context.label("", 23, palette.ink, true).apply {
                        gravity = Gravity.CENTER
                        fontFeatureSettings = "tnum"
                        layoutParams = AbsListView.LayoutParams(-1, line)
                    }).apply {
                        text = getItem(position)
                        importantForAccessibility = if (valid(position)) IMPORTANT_FOR_ACCESSIBILITY_AUTO else IMPORTANT_FOR_ACCESSIBILITY_NO
                    }
            }
            setOnItemClickListener { _, _, position, _ ->
                tick(if (loop) position % names.size else position - 1)
                setSelectionFromTop(position, line)
                post { onSettled?.invoke() }
            }
            setOnScrollListener(object : AbsListView.OnScrollListener {
                override fun onScroll(view: AbsListView, firstVisible: Int, visible: Int, total: Int) {
                    if (scrolling && visible > 0) tick(value())
                    for (i in 0 until childCount) {
                        val child = getChildAt(i) as TextView
                        val distance = abs(child.top + child.height / 2 - height / 2).toFloat() / line
                        child.alpha = 1f - .55f * distance.coerceAtMost(1f)
                    }
                }
                override fun onScrollStateChanged(view: AbsListView, state: Int) {
                    scrolling = state != AbsListView.OnScrollListener.SCROLL_STATE_IDLE
                    if (state == AbsListView.OnScrollListener.SCROLL_STATE_IDLE) {
                        val middle = middlePosition()
                        val child = getChildAt(middle - firstVisiblePosition)
                        if (child != null && abs(child.top - line) > 1) setSelectionFromTop(middle, line)
                        post { onSettled?.invoke() }
                    }
                }
            })
            setSelectionFromTop(first, line)
        }
        addView(list, -1, line * 3)
    }

    private fun tick(index: Int) {
        if (haptics && index != lastTick) calendarHaptic(android.view.HapticFeedbackConstants.CLOCK_TICK)
        lastTick = index
    }

    private fun middlePosition() = list.pointToPosition(list.width / 2, list.height / 2).takeIf { it >= 0 } ?: first
    fun value() = if (loop) middlePosition() % names.size else (middlePosition() - 1).coerceIn(names.indices)

    fun replaceValues(values: List<String>, index: Int) {
        if (values == names) return
        names = values
        lastTick = index.coerceIn(names.indices)
        first = positionFor(lastTick)
        (list.adapter as BaseAdapter).notifyDataSetChanged()
        list.setSelectionFromTop(first, line)
    }
}
