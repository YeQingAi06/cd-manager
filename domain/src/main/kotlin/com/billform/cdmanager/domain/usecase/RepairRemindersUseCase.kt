package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.policy.ReminderAction
import com.billform.cdmanager.domain.policy.ReminderPolicy
import com.billform.cdmanager.domain.port.CertificateRepository
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.port.ReminderCalendarGateway
import com.billform.cdmanager.domain.port.ReminderScheduler

/** 「清理残留提醒」执行结果（UI-18）。 */
data class RepairRemindersResult(
    val cleanedEvents: Int,
    val rebuiltReminders: Int,
)

/**
 * 清理残留提醒并按 R32 重建提醒（R34 / UI-18）。
 *
 * ① 删除无对应存单的残留日历事件（如历史删除后未清理的事件）；
 * ② 全部未到期存单按当前规则重排提醒——提醒时刻已过的也会补写「到期日 08:00」的日历事件；
 * ③ 已到期存单取消提醒（I4）。
 */
class RepairRemindersUseCase(
    private val repository: CertificateRepository,
    private val scheduler: ReminderScheduler,
    private val calendarGateway: ReminderCalendarGateway,
    private val clock: Clock,
) {
    suspend operator fun invoke(): RepairRemindersResult {
        val cleaned = calendarGateway.cleanupOrphanEvents()

        var rebuilt = 0
        val today = clock.today()
        for (certificate in repository.getAll()) {
            val maturityDate = certificate.effectiveMaturityDate(today)
            when (ReminderPolicy.decide(clock.now(), maturityDate, clock.zone)) {
                is ReminderAction.Schedule, ReminderAction.NotifyNow -> {
                    syncReminder(certificate, cancelFirst = true, clock = clock, scheduler = scheduler)
                    rebuilt++
                }
                ReminderAction.None -> scheduler.cancel(certificate.id)
            }
        }

        return RepairRemindersResult(cleanedEvents = cleaned, rebuiltReminders = rebuilt)
    }
}
