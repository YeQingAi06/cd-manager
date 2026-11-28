package com.billform.cdmanager.data.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.billform.cdmanager.data.local.CertificateDao
import com.billform.cdmanager.data.prefs.DataStoreReminderCalendarStore
import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.policy.ReminderPolicy
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.port.ReminderScheduler
import java.time.Instant

/**
 * 提醒调度实现：日历事件 + 精确闹钟通知双通道，见 docs/03-规格契约.md §4.3 I1–I4。
 *
 * 幂等：每次排程先取消旧提醒再写入，保证「一张存单最多 1 个日历事件 + 1 个闹钟」。
 */
class AndroidReminderScheduler(
    private val context: Context,
    private val dao: CertificateDao,
    private val clock: Clock,
    private val calendarStore: DataStoreReminderCalendarStore,
) : ReminderScheduler {

    private val calendarAdapter = CalendarEventAdapter(context)

    override suspend fun scheduleTimed(certificate: Certificate, triggerAt: Instant) {
        cancel(certificate.id)

        if (ReminderAlarmReceiver.hasCalendarPermission(context)) {
            val eventId = calendarAdapter.insertEvent(
                certificate = certificate,
                triggerAt = triggerAt.atZone(clock.zone),
                preferredCalendarId = calendarStore.selectedCalendarId(),
                maturityDate = certificate.effectiveMaturityDate(clock.today()),
            )
            if (eventId != null) {
                dao.updateCalendarEventId(certificate.id, eventId)
            }
        }

        scheduleAlarm(certificate, triggerAt)
    }

    override suspend fun notifyNow(certificate: Certificate) {
        // I1：先清掉旧的日历事件与闹钟，避免窗口内多次保存产生多条事件
        cancel(certificate.id)

        // §4.2 第 2 行：立即通知，同时补写「到期日 08:00」的日历事件（R7 / R32）
        val maturityDate = certificate.effectiveMaturityDate(clock.today())
        val calendarAt = ReminderPolicy.calendarEventAt(
            now = clock.now(),
            maturityDate = maturityDate,
            zone = clock.zone,
        )
        if (calendarAt != null && ReminderAlarmReceiver.hasCalendarPermission(context)) {
            val eventId = calendarAdapter.insertEvent(
                certificate = certificate,
                triggerAt = calendarAt,
                preferredCalendarId = calendarStore.selectedCalendarId(),
                maturityDate = maturityDate,
            )
            if (eventId != null) {
                dao.updateCalendarEventId(certificate.id, eventId)
            }
        }

        NotificationHelper.notify(
            context = context,
            certificateId = certificate.id,
            title = titleOf(certificate),
            text = textOf(certificate, maturityDate),
        )
    }

    override suspend fun cancel(certificateId: String) {
        dao.findById(certificateId)?.calendarEventId?.let { calendarAdapter.deleteEvent(it) }
        dao.updateCalendarEventId(certificateId, null)
        cancelAlarm(certificateId)
    }

    private fun scheduleAlarm(certificate: Certificate, triggerAt: Instant) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = alarmPendingIntent(certificate)

        // API 31+ 需精确闹钟授权；未授权时退化为非精确闹钟（见 §4.4）。
        val canScheduleExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()

        try {
            if (canScheduleExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt.toEpochMilli(),
                    pendingIntent,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt.toEpochMilli(),
                    pendingIntent,
                )
            }
        } catch (e: SecurityException) {
            // 无精确闹钟权限：静默降级
        }
    }

    private fun cancelAlarm(certificateId: String) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = alarmIntent(certificateId)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun alarmPendingIntent(certificate: Certificate): PendingIntent {
        val text = textOf(certificate, certificate.effectiveMaturityDate(clock.today()))
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            alarmIntent(certificate.id).apply {
                putExtra(ReminderAlarmReceiver.EXTRA_TITLE, titleOf(certificate))
                putExtra(ReminderAlarmReceiver.EXTRA_TEXT, text)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun alarmIntent(certificateId: String): Intent =
        Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ReminderAlarmReceiver.ACTION_REMIND
            // data 使各存单的 PendingIntent 彼此区分
            data = Uri.parse("cdmanager://certificate/$certificateId")
            putExtra(ReminderAlarmReceiver.EXTRA_CERTIFICATE_ID, certificateId)
        }

    private fun titleOf(certificate: Certificate): String =
        "存单即将到期：${certificate.bankName} ${certificate.tailNumber}"

    private fun textOf(certificate: Certificate, maturityDate: java.time.LocalDate): String =
        "户主 ${certificate.ownerCode}，到期日 $maturityDate，请提前准备"

    private companion object {
        const val REQUEST_CODE = 0
    }
}
