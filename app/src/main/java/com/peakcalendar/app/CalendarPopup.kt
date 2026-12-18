package com.peakcalendar.app

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.*

internal fun Context.calendarSheet(style: CalendarStyle, shell: LinearLayout): Dialog {
    val theme = if (style.dark) R.style.CalendarDialogDark else R.style.CalendarDialogLight
    return Dialog(this, theme).apply {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(shell)
        window?.apply {
            setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            // Size the window before show(). A later resize shifts its left edge during entry.
            setLayout(minOf(resources.displayMetrics.widthPixels, dp(560)), ViewGroup.LayoutParams.WRAP_CONTENT)
            setWindowAnimations(if (motionAllowed()) R.style.AgendaSheetMotion else 0)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        }
    }
}

internal fun Context.trashAction(style: CalendarStyle, action: () -> Unit) = ImageButton(this).apply {
    contentDescription = resources.getString(R.string.delete_event)
    setImageResource(R.drawable.delete_event)
    setColorFilter(style.ink)
    background = ripple(style, style.tileTwo, style.controlRadius, style.edge)
    setPadding(dp(12), dp(12), dp(12), dp(12))
    useAgendaPress()
    onCalendarClick { action() }
}

internal fun calendarPopup(
    ctx: Context, style: CalendarStyle, title: String, content: View,
    confirm: Int? = null, onConfirm: () -> Unit = {}
): Dialog {
    lateinit var dialog: Dialog
    val actions = PopupActions(ctx, style, if (confirm == null) android.R.string.cancel else confirm,
        if (confirm == null) null else android.R.string.cancel,
        { dialog.dismiss() }, { onConfirm(); dialog.dismiss() })
    dialog = calendarPopup(ctx, style, title, content, actions)
    return dialog
}

internal class PopupActions(ctx: Context, private val style: CalendarStyle, primary: Int, secondary: Int?,
    onSecondary: () -> Unit, onPrimary: () -> Unit) : LinearLayout(ctx) {
    private fun action(label: Int, fill: Int, ink: Int, click: () -> Unit) = Button(context).apply {
        setText(label)
        isAllCaps = false
        typeface = resources.getFont(R.font.dm_sans_medium)
        textSize = 15f
        minWidth = 0
        minimumWidth = 0
        minHeight = context.dp(48)
        setTextColor(ink)
        background = context.ripple(style, fill, style.controlRadius, style.edge)
        setPadding(context.dp(8), 0, context.dp(8), 0)
        useAgendaPress()
        onCalendarClick { click() }
    }
    val secondaryButton = action(secondary ?: android.R.string.cancel, style.paper, style.ink, onSecondary)
    val primaryButton = action(primary, style.highlight, style.onHighlight, onPrimary)
    init {
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        setPadding(0, ctx.dp(8), 0, 0)
        if (secondary != null) addView(secondaryButton, LayoutParams(0, -2, 1f).apply { marginEnd = ctx.dp(8) })
        if (primary == R.string.delete_event) addView(ctx.trashAction(style, onPrimary), LayoutParams(0, ctx.dp(48), 1f))
        else addView(primaryButton, LayoutParams(0, -2, 1f))
        if (primary == R.string.save) primaryButton.id = R.id.save_event
    }
}

internal fun calendarPopup(ctx: Context, style: CalendarStyle, title: String, content: View, actions: PopupActions): Dialog {
    val theme = if (style.dark) R.style.CalendarDialogDark else R.style.CalendarDialogLight
    val dialog = Dialog(ctx, theme)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val panel = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = ctx.shape(style.surface, style.radius, style.edge)
        setPadding(ctx.dp(12), ctx.dp(12), ctx.dp(12), ctx.dp(12))
    }
    panel.addView(ctx.label(title, 23, style.ink, true).apply {
        background = ctx.shape(style.cover, style.controlRadius)
        typeface = resources.getFont(R.font.dm_sans_display)
        setPadding(ctx.dp(13), ctx.dp(9), ctx.dp(13), ctx.dp(9))
    })
    panel.addView(ScrollView(ctx).apply { addView(content) }, LinearLayout.LayoutParams(-1, -2, 1f))
    panel.addView(actions)
    dialog.setContentView(panel)
    dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    dialog.window?.setLayout(minOf(ctx.resources.displayMetrics.widthPixels - ctx.dp(24), ctx.dp(460)),
        ViewGroup.LayoutParams.WRAP_CONTENT)
    return dialog
}

internal fun LinearLayout.wheelColumn(ctx: Context, palette: CalendarStyle, label: Int, wheel: PickerWheel) {
    val column = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        addView(ctx.label(ctx.getString(label), 12, palette.muted, true).apply { gravity = Gravity.CENTER })
        addView(wheel)
    }
    addView(column, LinearLayout.LayoutParams(0, -2, 1f))
}
