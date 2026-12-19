package com.peakcalendar.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.LinearLayout

/** Status comes from Android on every return from Settings. No grant is cached. */
@Suppress("DEPRECATION")
internal class PermissionControls(
    private val owner: CalendarSettingsDialog,
    private val host: MainActivity,
    style: CalendarStyle,
    panel: LinearLayout
) {
    private val appUri = Uri.parse("package:" + host.packageName)
    private val notifications = host.settingLink(style, "") {
        val prefs = host.getSharedPreferences("permissions", 0)
        if (Build.VERSION.SDK_INT >= 33 &&
            host.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            (!prefs.getBoolean("asked", false) || owner.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
            prefs.edit().putBoolean("asked", true).apply()
            owner.askNotificationPermission(REQUEST)
        } else open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, host.packageName))
    }.apply { id = R.id.permission_notifications }
    private val alarms = host.settingLink(style, "") {
        if (Build.VERSION.SDK_INT in 31..32) open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, appUri))
    }.apply { id = R.id.permission_exact }

    init {
        panel.below(host.label(host.getString(R.string.permission_info), 14, style.muted))
        panel.addView(notifications)
        // Only Android 12 and 12L use user-managed exact alarm access in this manifest.
        if (Build.VERSION.SDK_INT in 31..32) panel.addView(alarms)
        panel.addView(host.settingLink(style, host.getString(R.string.device_privacy)) {
            open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri))
        })
        refresh()
    }

    fun refresh() {
        val enabled = host.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        notifications.setText(if (enabled) R.string.permission_alerts_on else R.string.permission_alerts_off)
        if (Build.VERSION.SDK_INT in 31..32) {
            val exact = host.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
            alarms.setText(if (exact) R.string.permission_alarms_on else R.string.permission_alarms_off)
        }
    }

    private fun open(intent: Intent) {
        try { owner.startActivity(intent) }
        catch (_: ActivityNotFoundException) { host.showError(R.string.open_failed) }
        catch (_: SecurityException) { host.showError(R.string.open_failed) }
    }

    companion object { const val REQUEST = 72 }
}
