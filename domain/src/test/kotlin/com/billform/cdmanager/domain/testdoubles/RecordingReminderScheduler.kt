package com.billform.cdmanager.domain.testdoubles

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.port.ReminderScheduler
import java.time.Instant

/** 记录调用序列的提醒调度替身，用于断言 I1–I3。见 docs/04-测试场景.md §5。 */
class RecordingReminderScheduler : ReminderScheduler {

    sealed interface Call {
        data class ScheduleTimed(val certificateId: String, val triggerAt: Instant) : Call
        data class NotifyNow(val certificateId: String) : Call
        data class Cancel(val certificateId: String) : Call
    }

    val calls: MutableList<Call> = mutableListOf()

    val scheduledTimes: List<Call.ScheduleTimed> = emptyList()

    override suspend fun scheduleTimed(certificate: Certificate, triggerAt: Instant) {
        calls += Call.ScheduleTimed(certificate.id, triggerAt)
    }

    override suspend fun notifyNow(certificate: Certificate) {
        calls += Call.NotifyNow(certificate.id)
    }

    override suspend fun cancel(certificateId: String) {
        calls += Call.Cancel(certificateId)
    }

    fun reset() = calls.clear()

    fun scheduleCount(): Int = calls.count { it is Call.ScheduleTimed }
    fun notifyCount(): Int = calls.count { it is Call.NotifyNow }
    fun cancelCount(): Int = calls.count { it is Call.Cancel }
}
