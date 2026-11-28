package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.CertificateInput
import com.billform.cdmanager.domain.model.CertificateStatus
import com.billform.cdmanager.domain.model.DisposalDecision
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.testdoubles.Certificates
import com.billform.cdmanager.domain.testdoubles.FixedClock
import com.billform.cdmanager.domain.testdoubles.InMemoryCertificateRepository
import com.billform.cdmanager.domain.testdoubles.RecordingReminderScheduler
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 覆盖 T-07、T-15、T-31、T-32、T-33 与场景 S-10。
 */
class UpdateCertificateUseCaseTest {

    private val today = LocalDate.parse("2026-03-01")

    private fun input(
        maturityDate: String = "2026-10-01",
        depositDate: String = "2026-03-01",
    ): CertificateInput = CertificateInput(
        bankName = "农业银行",
        tailNumber = "0023",
        ownerCode = "老张",
        depositDate = LocalDate.parse(depositDate),
        maturityDate = LocalDate.parse(maturityDate),
    )

    // S-10 / T-15
    @Test
    fun `修改到期日期_先取消后重排提醒`() = runTest {
        val repository = InMemoryCertificateRepository(
            listOf(Certificates.certificate(id = "A", maturityDate = "2026-09-01"))
        )
        val scheduler = RecordingReminderScheduler()
        val clock = FixedClock.at(today)
        val useCase = UpdateCertificateUseCase(repository, scheduler, clock)

        useCase("A", input(maturityDate = "2026-10-01"))

        assertEquals(2, scheduler.calls.size)
        assertTrue(scheduler.calls[0] is RecordingReminderScheduler.Call.Cancel)
        assertTrue(scheduler.calls[1] is RecordingReminderScheduler.Call.ScheduleTimed)
        assertEquals(
            Certificates.instant("2026-09-28", hour = 8),
            (scheduler.calls[1] as RecordingReminderScheduler.Call.ScheduleTimed).triggerAt,
        )
    }

    // T-31
    @Test
    fun `编辑复活_决策重置并回到ACTIVE`() = runTest {
        val repository = InMemoryCertificateRepository(
            listOf(
                Certificates.certificate(
                    id = "A",
                    depositDate = "2025-06-01",
                    maturityDate = "2026-02-01",
                    disposalDecision = DisposalDecision.RETAIN,
                )
            )
        )
        val scheduler = RecordingReminderScheduler()
        val clock = FixedClock.at(today)
        val useCase = UpdateCertificateUseCase(repository, scheduler, clock)

        val updated = useCase("A", input(maturityDate = "2026-10-01"))

        assertNull(updated.disposalDecision)
        assertEquals(CertificateStatus.ACTIVE, updated.status(today))
        assertEquals(2, scheduler.calls.size)
        assertTrue(scheduler.calls[0] is RecordingReminderScheduler.Call.Cancel)
        assertTrue(scheduler.calls[1] is RecordingReminderScheduler.Call.ScheduleTimed)
    }

    // T-32
    @Test
    fun `编辑仍已到期_决策保留且不重复排提醒`() = runTest {
        val repository = InMemoryCertificateRepository(
            listOf(
                Certificates.certificate(
                    id = "A",
                    depositDate = "2025-06-01",
                    maturityDate = "2026-01-01",
                    disposalDecision = DisposalDecision.RETAIN,
                )
            )
        )
        val scheduler = RecordingReminderScheduler()
        val clock = FixedClock.at(today)
        val useCase = UpdateCertificateUseCase(repository, scheduler, clock)

        val updated = useCase("A", input(maturityDate = "2026-02-01", depositDate = "2025-06-01"))

        assertEquals(DisposalDecision.RETAIN, updated.disposalDecision)
        assertEquals(CertificateStatus.EXPIRED, updated.status(today))
        assertEquals(1, scheduler.calls.size)
        assertTrue(scheduler.calls[0] is RecordingReminderScheduler.Call.Cancel)
    }

    // T-07
    @Test
    fun `唯一键_编辑排除自身_与他人冲突则失败`() = runTest {
        val repository = InMemoryCertificateRepository(
            listOf(
                Certificates.certificate(id = "A"),
                Certificates.certificate(id = "B", maturityDate = "2027-01-01"),
            )
        )
        val scheduler = RecordingReminderScheduler()
        val clock = FixedClock.at(today)
        val useCase = UpdateCertificateUseCase(repository, scheduler, clock)

        // 自身：到期日不变，不应冲突
        useCase("A", input(maturityDate = "2026-09-01"))

        // 与他人冲突：B 的唯一键为 农业银行/0023/老张/2027-01-01
        assertEquals(ErrorCode.E005, errorCodeOf { useCase("A", input(maturityDate = "2027-01-01")) })
    }

    // T-33
    @Test
    fun `目标不存在_返回E007`() = runTest {
        val useCase = UpdateCertificateUseCase(
            InMemoryCertificateRepository(),
            RecordingReminderScheduler(),
            FixedClock.at(today),
        )

        assertEquals(ErrorCode.E007, errorCodeOf { useCase("missing", input()) })
    }
}
