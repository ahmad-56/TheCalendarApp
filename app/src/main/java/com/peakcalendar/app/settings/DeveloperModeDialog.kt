package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout

@Suppress("DEPRECATION")
class DeveloperModeDialog : DialogFragment() {
    override fun onCreateDialog(saved: Bundle?): Dialog {
        val ctx = activity as MainActivity
        val style = CalendarStyle.valueOf(arguments.getString("style")!!)
        val body = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, ctx.dp(12), 0, 0)
            if (BuildConfig.DEBUG) {
                val prefs = ctx.getSharedPreferences("appearance", 0)
                addView(ctx.option(style, R.string.month_slideshow, prefs.getBoolean(MonthSlideshow.PREF, false)) {
                    prefs.edit().putBoolean(MonthSlideshow.PREF, it).apply()
                    ctx.refreshPreferences()
                }.inSettings(style).apply {
                    id = R.id.month_slideshow
                    background = ctx.ripple(style, style.paper, style.controlRadius, style.edge)
                    setPadding(ctx.dp(12), ctx.dp(6), ctx.dp(12), ctx.dp(6))
                })
                addView(ctx.label(getString(R.string.month_slideshow_hint), 14, style.muted).apply {
                    setPadding(ctx.dp(6), ctx.dp(6), ctx.dp(6), ctx.dp(14))
                })
            }
        }
        fun button(label: Int, primary: Boolean, click: () -> Unit) = Button(ctx).apply {
            setText(label)
            isAllCaps = false
            typeface = resources.getFont(R.font.dm_sans_medium)
            setTextColor(if (primary) style.onHighlight else style.ink)
            background = ctx.ripple(style, if (primary) style.highlight else style.paper, style.controlRadius, style.edge)
            minimumHeight = ctx.dp(48)
            onCalendarClick { click() }
            body.addView(this, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(8) })
        }
        if (BuildConfig.DEBUG) {
            button(R.string.onboarding_preview, false) {
                (parentFragment as? CalendarSettingsDialog)?.dismiss()
                ctx.startOnboarding(replay = true)
            }.id = R.id.onboarding_preview
            body.below(ctx.label(getString(R.string.test_event_hint), 14, style.muted), 12)
            button(R.string.test_event_action, false) {
                val calendars = EventStore.get(ctx.application).calendars
                val calendar = calendars.firstOrNull { it.visible && it.id == PERSONAL }
                    ?: calendars.firstOrNull { it.visible }
                if (calendar == null) ctx.showError(R.string.test_event_hidden)
                else {
                    val event = testEvent(getString(R.string.test_event), calendar, java.time.ZonedDateTime.now())
                    (parentFragment as? CalendarSettingsDialog)?.dismiss()
                    ctx.saveTestEvent(event)
                }
            }.id = R.id.test_event
        }
        body.below(ctx.label(getString(R.string.preview_body), 15, style.ink).apply {
            background = ctx.shape(style.tileOne, style.controlRadius)
            setPadding(ctx.dp(14), ctx.dp(12), ctx.dp(14), ctx.dp(12))
        }, 12)
        button(R.string.send_test_notification, true) {
            if (!askNotificationPermission(PREVIEW_PERMISSION)) sendPreview()
        }.id = R.id.test_notification
        button(R.string.notification_settings, false) {
            try {
                startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
            } catch (_: android.content.ActivityNotFoundException) {
                ctx.showError(R.string.notification_settings_unavailable)
            }
        }
        return calendarPopup(ctx, style, getString(R.string.developer_mode), body,
            PopupActions(ctx, style, R.string.done, null, {}, ::dismiss))
    }

    private fun sendPreview() {
        val host = activity as MainActivity
        try {
            if (EventReminders.enabled(host)) EventReminders.preview(host)
            else host.showError(R.string.preview_blocked)
        } catch (_: SecurityException) {
            host.showError(R.string.preview_blocked)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PREVIEW_PERMISSION) {
            if (grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED) sendPreview()
            else (activity as MainActivity).showError(R.string.preview_blocked)
        }
    }

    companion object {
        private const val PREVIEW_PERMISSION = 42

        internal fun testEvent(title: String, calendar: PeakCalendar, now: java.time.ZonedDateTime): CalendarEvent {
            val start = now.plusMinutes(20)
            val end = start.plusMinutes(30)
            return CalendarEvent(java.util.UUID.randomUUID().toString(), title, start.toLocalDate(),
                start.toLocalTime(), end.toLocalTime(), calendar.color, "", endDate = end.toLocalDate(), calendarId = calendar.id)
        }
    }
}
