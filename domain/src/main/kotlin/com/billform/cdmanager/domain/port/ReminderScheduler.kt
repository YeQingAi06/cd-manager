package com.billform.cdmanager.domain.port

import com.billform.cdmanager.domain.model.Certificate
import java.time.Instant

/**
 * 提醒调度端口（双通道：系统日历事件 + 本地精确闹钟通知）。
 * 见 docs/03-规格契约.md §4.3 不变量 I1–I4。
 *
 * 实现负责幂等：重复安排同一存单应覆盖旧的日历事件与闹钟，保证 I1。
 */
interface ReminderScheduler {

    /** 安排定时提醒（日历事件 + 精确闹钟）于 [triggerAt]。 */
    suspend fun scheduleTimed(certificate: Certificate, triggerAt: Instant)

    /** 立即补发一条本地通知（提醒窗口内补提醒，见 R7）。 */
    suspend fun notifyNow(certificate: Certificate)

    /** 取消该存单的全部提醒（日历事件 + 闹钟）。 */
    suspend fun cancel(certificateId: String)
}
