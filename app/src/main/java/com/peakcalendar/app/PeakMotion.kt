package com.peakcalendar.app

import android.animation.ValueAnimator
import android.content.Context
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.TextView

internal fun Context.motionAllowed() = ValueAnimator.areAnimatorsEnabled() &&
    !getSharedPreferences("appearance", Context.MODE_PRIVATE).getBoolean("reduceMotion", false)

private val settle = DecelerateInterpolator(1.6f)
private val pop = OvershootInterpolator(1.45f)

// Change the actual value first. Never queue a previous label behind an animation.
internal fun TextView.swapText(value: CharSequence, direction: Int = 0, number: Boolean = false) {
    if (text.contentEquals(value)) return
    val changing = text.isNotEmpty() && isShown
    text = value
    if (!changing) return
    if (number) popIn() else revealText(direction)
}

internal fun View.popIn() {
    animate().cancel()
    val motion = context.motionAllowed()
    scaleX = if (motion) .83f else 1f
    scaleY = scaleX
    if (motion) animate().scaleX(1f).scaleY(1f).setDuration(210).setInterpolator(pop).start()
}

internal fun View.revealText(direction: Int = 0) {
    animate().cancel()
    val motion = context.motionAllowed()
    alpha = if (motion) .45f else 1f
    val sign = if (layoutDirection == View.LAYOUT_DIRECTION_RTL) -1 else 1
    translationX = if (motion) context.dp(10).toFloat() * sign * direction.coerceIn(-1, 1) else 0f
    translationY = if (motion && direction == 0) context.dp(4).toFloat() else 0f
    if (motion) animate().translationX(0f).translationY(0f).alpha(1f)
        .setDuration(175).setInterpolator(settle).start()
}

internal fun View.turnTo(degrees: Float) {
    animate().cancel()
    if (isLaidOut && isShown && context.motionAllowed()) {
        animate().rotation(degrees).setDuration(180).setInterpolator(settle).start()
    } else rotation = degrees
}
