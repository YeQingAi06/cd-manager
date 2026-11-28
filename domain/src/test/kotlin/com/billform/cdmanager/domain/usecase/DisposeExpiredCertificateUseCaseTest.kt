package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.CertificateStatus
import com.billform.cdmanager.domain.model.DisposalDecision
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.testdoubles.Certificates
import com.billform.cdmanager.domain.testdoubles.FixedClock
import com.billform.cdmanager.domain.testdoubles.InMemoryCertificateRepository
import com.billform.cdmanager.domain.testdoubles.InMemoryTombstoneRepository
import com.billform.cdmanager.domain.testdoubles.RecordingReminderScheduler
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 覆盖 T-16 ~ T-19、T-33、T-34、T-44 与场景 S-08 / S-09。
 */
class DisposeExpiredCertificateUseCaseTest {

    private val today = LocalDate.parse("2026-09-01")

    private class Fixture(
        val repository: InMemoryCertificateRepository,
        val tombstones: InMemoryTombstoneRepository,
        val scheduler: RecordingReminderScheduler,
        val useCase: DisposeExpiredCertificateUseCase,
    )

    private fun fixture(decision: DisposalDecision? = null): Fixture {
        val repository = InMemoryCertificateRepository(
            listOf(
                Certificates.certificate(
                    id = "A",
                    maturityDate = "2026-08-01",
                    disposalDecision = decision,
                )
            )
        )
        val tombstones = InMemoryTombstoneRepository()
        val scheduler = RecordingReminderScheduler()
        return Fixture(
            repository = repository,
            tombstones = tombstones,
            scheduler = scheduler,
            useCase = DisposeExpiredCertificateUseCase(
                repository,
                tombstones,
                scheduler,
                FixedClock.at(today),
            ),
        )
    }

    // T-16
    @Test
    fun `处置_删除_记录消失且取消提醒`() = runTest {
        val f = fixture()

        f.useCase("A", DisposalDecision.DELETE)

        assertEquals(0, f.repository.getAll().size)
        assertEquals(1, f.scheduler.cancelCount())
    }

    // T-44
    @Test
    fun `处置_删除_写入墓碑`() = runTest {
        val f = fixture()

        f.useCase("A", DisposalDecision.DELETE)

        assertEquals(listOf("A"), f.tombstones.current.map { it.certificateId })
    }

    // T-17
    @Test
    fun `处置_保留_转EXPIRED并清提醒`() = runTest {
        val f = fixture()

        f.useCase("A", DisposalDecision.RETAIN)

        val stored = f.repository.findById("A")!!
        assertEquals(DisposalDecision.RETAIN, stored.disposalDecision)
        assertEquals(CertificateStatus.EXPIRED, stored.status(today))
        assertEquals(1, f.scheduler.cancelCount())
        assertTrue(f.tombstones.current.isEmpty())
    }

    // T-18 / S-09
    @Test
    fun `处置_幂等_同决策成功异决策E008`() = runTest {
        val f = fixture(decision = DisposalDecision.RETAIN)

        f.useCase("A", DisposalDecision.RETAIN)

        assertEquals(DisposalDecision.RETAIN, f.repository.findById("A")!!.disposalDecision)
        assertEquals(0, f.scheduler.calls.size)

        assertEquals(ErrorCode.E008, errorCodeOf { f.useCase("A", DisposalDecision.DELETE) })
        assertEquals(DisposalDecision.RETAIN, f.repository.findById("A")!!.disposalDecision)
    }

    // T-19
    @Test
    fun `处置_未到期_返回E008`() = runTest {
        val repository = InMemoryCertificateRepository(
            listOf(Certificates.certificate(id = "A", maturityDate = "2026-09-02"))
        )
        val scheduler = RecordingReminderScheduler()
        val useCase = DisposeExpiredCertificateUseCase(
            repository,
            InMemoryTombstoneRepository(),
            scheduler,
            FixedClock.at(today),
        )

        assertEquals(ErrorCode.E008, errorCodeOf { useCase("A", DisposalDecision.RETAIN) })
        assertTrue(scheduler.calls.isEmpty())
    }

    // T-33
    @Test
    fun `目标不存在_返回E007`() = runTest {
        val f = fixture()

        assertEquals(ErrorCode.E007, errorCodeOf { f.useCase("missing", DisposalDecision.RETAIN) })
    }

    // T-34
    @Test
    fun `处置_DELETE重复提交_返回E007`() = runTest {
        val f = fixture()

        f.useCase("A", DisposalDecision.DELETE)

        assertEquals(ErrorCode.E007, errorCodeOf { f.useCase("A", DisposalDecision.DELETE) })
    }
}
