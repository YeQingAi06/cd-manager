package com.billform.cdmanager.data.reminder

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/**
 * 闹钟触发接收器：到点发布本地通知（通知通道）。
 * 由本应用的 AlarmManager PendingIntent 触发，故 exported=false。
 */
class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REMIND) return
        val certificateId = intent.getStringExtra(EXTRA_CERTIFICATE_ID) ?: return
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()

        NotificationHelper.notify(context.applicationContext, certificateId, title, text)
    }

    companion object {
        const val ACTION_REMIND = "com.billform.cdmanager.action.REMIND"
        const val EXTRA_CERTIFICATE_ID = "extra_certificate_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TEXT = "extra_text"

        fun hasCalendarPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
                PackageManager.PERMISSION_GRANTED
    }
}
