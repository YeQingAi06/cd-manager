package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.testdoubles.Certificates
import com.billform.cdmanager.domain.testdoubles.FakeReminderCalendarGateway
import com.billform.cdmanager.domain.testdoubles.FixedClock
import com.billform.cdmanager.domain.testdoubles.InMemoryCertificateRepository
import com.billform.cdmanager.domain.testdoubles.RecordingReminderScheduler
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 覆盖 T-73，契约见 docs/03-规格契约.md R32/R34 与 UI-18。
 */
class RepairRemindersUseCaseTest {

    private val today = LocalDate.parse("2026-06-01")

    @Test
    fun `修复提醒_清理残留并重建未到期提醒`() = runTest {
        val repository = InMemoryCertificateRepository(
            listOf(
                Certificates.certificate(id = "active", maturityDate = "2026-09-01"),
                Certificates.certificate(id = "window", maturityDate = "2026-06-02"),
                Certificates.certificate(id = "expired", maturityDate = "2026-05-01"),
            )
        )
        val scheduler = RecordingReminderScheduler()
        val gateway = FakeReminderCalendarGateway(orphanCount = 2)

        val result = RepairRemindersUseCase(
            repository = repository,
            scheduler = scheduler,
            calendarGateway = gateway,
            clock = FixedClock.at(today),
        )()

        assertEquals(2, result.cleanedEvents)
        assertEquals(1, gateway.cleanupCalls)
        assertEquals(2, result.rebuiltReminders)
        assertEquals(1, scheduler.scheduleCount())
        assertEquals(1, scheduler.notifyCount())
        assertTrue(
            scheduler.calls.any {
                it is RecordingReminderScheduler.Call.Cancel && it.certificateId == "expired"
            }
        )
    }
}
