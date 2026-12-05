package com.peakcalendar.app

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.widget.TextView
import kotlin.math.roundToInt

internal enum class CalendarStyle(
    val label: Int, val paper: Int, val surface: Int, val ink: Int, val muted: Int,
    val edge: Int, val shadow: Int, val cover: Int, val tileOne: Int, val tileTwo: Int,
    val mountain: Int, val ridge: Int, val sun: Int, val highlight: Int, val onHighlight: Int,
    val rule: Int
) {
    SORBET(R.string.sorbet, rgb("#F8F5EF"), rgb("#FFFEFB"), rgb("#211F26"), rgb("#5E5965"),
        rgb("#28242C"), rgb("#28242C"), rgb("#DCCBFA"), rgb("#CBEAD9"), rgb("#FFF0B6"),
        rgb("#AC93DF"), rgb("#97D1C2"), rgb("#FFDD78"), rgb("#392949"), Color.WHITE, rgb("#E0DCE1")),
    CITRUS(R.string.citrus, rgb("#FFF5DC"), rgb("#FFFCF2"), rgb("#272318"), rgb("#635A42"),
        rgb("#282317"), rgb("#282317"), rgb("#FFDA54"), rgb("#DCED92"), rgb("#FFB591"),
        rgb("#FF925F"), rgb("#A7C96E"), rgb("#FFF9D5"), rgb("#263D2B"), Color.WHITE, rgb("#E5DDC6")),
    MIDNIGHT(R.string.midnight, rgb("#191821"), rgb("#26242F"), rgb("#F6F0E7"), rgb("#CBC3D5"),
        rgb("#A9A1B6"), rgb("#08070D"), rgb("#413958"), rgb("#254342"), rgb("#40354C"),
        rgb("#7667A1"), rgb("#4D8480"), rgb("#F8D98F"), rgb("#F7DA93"), rgb("#24202B"), rgb("#484350"));

    val radius get() = 16
    val controlRadius get() = 10

    val artwork get() = when (this) {
        SORBET -> R.drawable.calendar_sorbet
        CITRUS -> R.drawable.calendar_artwork
        MIDNIGHT -> R.drawable.calendar_midnight
    }
    val iconBackground get() = if (this == CITRUS) rgb("#FED43F") else cover
    val dark get() = this == MIDNIGHT
}

private fun rgb(hex: String): Int = Color.parseColor(hex)
internal fun Context.currentCalendarStyle(): CalendarStyle {
    val saved = getSharedPreferences("appearance", Context.MODE_PRIVATE).getString("palette", null)
    val night = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES
    return CalendarStyle.entries.firstOrNull { it.name == saved } ?: if (night) CalendarStyle.MIDNIGHT else CalendarStyle.SORBET
}

internal fun Context.dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

internal fun Context.shape(fill: Int, radius: Int, outline: Int? = null) = GradientDrawable().apply {
    cornerRadius = dp(radius).toFloat()
    setColor(fill)
    if (outline != null) setStroke(dp(2), outline)
}

internal fun Context.panel(style: CalendarStyle, fill: Int, radius: Int, offset: Int = 3): LayerDrawable {
    val d = dp(offset)
    return LayerDrawable(arrayOf(shape(style.shadow, radius), shape(fill, radius, style.edge))).apply {
        setLayerInset(0, d, d, 0, 0)
        setLayerInset(1, 0, 0, d, d)
    }
}

internal fun Context.ripple(style: CalendarStyle, fill: Int, radius: Int, outline: Int? = null) =
    RippleDrawable(ColorStateList.valueOf(if (style.dark) 0x33FFFFFF else 0x22000000),
        shape(fill, radius, outline), null)

internal fun Context.label(value: CharSequence, size: Int, color: Int, bold: Boolean = false) = TextView(this).apply {
    text = value
    textSize = size.toFloat()
    setTextColor(color)
    val family = resources.getFont(R.font.dm_sans)
    typeface = if (bold) Typeface.create(family, Typeface.BOLD) else family
    includeFontPadding = false
}
