package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.policy.ReminderAction
import com.billform.cdmanager.domain.policy.ReminderPolicy
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.port.ReminderScheduler

/**
 * 提醒同步：按 docs/03-规格契约.md §4.2 决策表安排提醒。
 *
 * @param cancelFirst 为 true 时先取消旧提醒（修改 / 复活场景，保证 I3）
 */
internal suspend fun syncReminder(
    certificate: Certificate,
    cancelFirst: Boolean,
    clock: Clock,
    scheduler: ReminderScheduler,
) {
    if (cancelFirst) {
        scheduler.cancel(certificate.id)
    }
    val maturityDate = certificate.effectiveMaturityDate(clock.today())
    when (val action = ReminderPolicy.decide(clock.now(), maturityDate, clock.zone)) {
        is ReminderAction.Schedule -> scheduler.scheduleTimed(certificate, action.triggerAt)
        ReminderAction.NotifyNow -> scheduler.notifyNow(certificate)
        ReminderAction.None -> Unit
    }
}
