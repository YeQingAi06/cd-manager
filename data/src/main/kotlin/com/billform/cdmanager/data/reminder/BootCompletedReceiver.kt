package com.billform.cdmanager.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.billform.cdmanager.data.clock.SystemClock
import com.billform.cdmanager.data.local.AppDatabase
import com.billform.cdmanager.data.local.CertificateMapper
import com.billform.cdmanager.data.prefs.DataStoreReminderCalendarStore
import com.billform.cdmanager.domain.policy.ReminderAction
import com.billform.cdmanager.domain.policy.ReminderPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 开机恢复：为所有未到期存单重建提醒（不变量 I5）。
 *
 * 说明：开机时若某存单已处于提醒窗口（提醒点已过但尚未到期），补发一次通知，
 * 属于 R7「补提醒」语义在开机场景的延伸。
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                val dao = AppDatabase.get(appContext).certificateDao()
                val clock = SystemClock()
                val scheduler = AndroidReminderScheduler(
                    context = appContext,
                    dao = dao,
                    clock = clock,
                    calendarStore = DataStoreReminderCalendarStore(appContext),
                )

                dao.getAll().forEach { entity ->
                    val certificate = CertificateMapper.toDomain(entity)
                    val maturityDate = certificate.effectiveMaturityDate(clock.today())
                    when (val action =
                        ReminderPolicy.decide(clock.now(), maturityDate, clock.zone)) {
                        is ReminderAction.Schedule -> scheduler.scheduleTimed(certificate, action.triggerAt)
                        ReminderAction.NotifyNow -> scheduler.notifyNow(certificate)
                        ReminderAction.None -> Unit
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
