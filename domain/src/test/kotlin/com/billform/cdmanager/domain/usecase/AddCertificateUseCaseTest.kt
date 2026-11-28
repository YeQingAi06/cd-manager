package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.CertificateInput
import com.billform.cdmanager.domain.model.CertificateStatus
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.testdoubles.Certificates
import com.billform.cdmanager.domain.testdoubles.FixedClock
import com.billform.cdmanager.domain.testdoubles.InMemoryCertificateRepository
import com.billform.cdmanager.domain.testdoubles.RecordingReminderScheduler
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 覆盖 T-06 与场景 S-01 / S-05 / S-06 / S-07。
 */
class AddCertificateUseCaseTest {

    private fun input(
        bankName: String = "农业银行",
        tailNumber: String = "23",
        ownerCode: String = "老张",
        depositDate: String = "2026-03-01",
        maturityDate: String = "2026-09-01",
    ) = CertificateInput(
        bankName = bankName,
        tailNumber = tailNumber,
        ownerCode = ownerCode,
        depositDate = LocalDate.parse(depositDate),
        maturityDate = LocalDate.parse(maturityDate),
    )

    private fun newUseCase(
        clock: FixedClock,
        repository: InMemoryCertificateRepository = InMemoryCertificateRepository(),
        scheduler: RecordingReminderScheduler = RecordingReminderScheduler(),
    ) = AddCertificateUseCase(repository, scheduler, clock)

    // S-01
    @Test
    fun `新增成功_保存并排提醒于到期日前三天八点`() = runTest {
        val repository = InMemoryCertificateRepository()
        val scheduler = RecordingReminderScheduler()
        val clock = FixedClock.at(LocalDate.parse("2026-03-01"))

        val saved = newUseCase(clock, repository, scheduler)(input())

        assertEquals("0023", saved.tailNumber)
        assertEquals(CertificateStatus.ACTIVE, saved.status(LocalDate.parse("2026-03-01")))
        assertEquals(1, repository.getAll().size)
        assertEquals(1, scheduler.scheduleCount())
        assertEquals(
            Certificates.instant("2026-08-29", hour = 8),
            scheduler.calls.filterIsInstance<RecordingReminderScheduler.Call.ScheduleTimed>().single().triggerAt,
        )
    }

    // S-06 / T-11 集成
    @Test
    fun `进入提醒窗口_立即补提醒且不排定时提醒`() = runTest {
        val scheduler = RecordingReminderScheduler()
        val clock = FixedClock.at(LocalDate.parse("2026-08-30"), hour = 9)

        newUseCase(clock, scheduler = scheduler)(input())

        assertEquals(1, scheduler.notifyCount())
        assertEquals(0, scheduler.scheduleCount())
    }

    // S-07
    @Test
    fun `已到期新增_不产生提醒排程`() = runTest {
        val scheduler = RecordingReminderScheduler()
        val clock = FixedClock.at(LocalDate.parse("2026-09-01"))

        val saved = newUseCase(clock, scheduler = scheduler)(
            input(depositDate = "2026-08-01", maturityDate = "2026-08-31")
        )

        assertEquals(CertificateStatus.PENDING_DISPOSAL, saved.status(LocalDate.parse("2026-09-01")))
        assertEquals(0, scheduler.scheduleCount())
        assertEquals(0, scheduler.notifyCount())
        assertEquals(0, scheduler.cancelCount())
    }

    // T-06
    @Test
    fun `唯一键_四项全同_返回E005`() = runTest {
        val repository = InMemoryCertificateRepository()
        val clock = FixedClock.at(LocalDate.parse("2026-03-01"))
        val useCase = newUseCase(clock, repository)

        useCase(input())

        assertEquals(
            ErrorCode.E005,
            errorCodeOf { useCase(input(tailNumber = "0023")) },
        )
        // 失败不新增记录
        assertEquals(1, repository.getAll().size)
    }

    // S-05
    @Test
    fun `唯一键_部分相同_允许保存`() = runTest {
        val repository = InMemoryCertificateRepository()
        val clock = FixedClock.at(LocalDate.parse("2026-03-01"))
        val useCase = newUseCase(clock, repository)

        useCase(input())
        useCase(input(maturityDate = "2027-03-01"))

        assertEquals(2, repository.getAll().size)
    }

    @Test
    fun `校验失败_不落库不排提醒`() = runTest {
        val repository = InMemoryCertificateRepository()
        val scheduler = RecordingReminderScheduler()
        val clock = FixedClock.at(LocalDate.parse("2026-03-01"))
        val useCase = newUseCase(clock, repository, scheduler)

        assertEquals(ErrorCode.E002, errorCodeOf { useCase(input(tailNumber = "12345")) })

        assertEquals(0, repository.getAll().size)
        assertEquals(0, scheduler.calls.size)
    }
}
