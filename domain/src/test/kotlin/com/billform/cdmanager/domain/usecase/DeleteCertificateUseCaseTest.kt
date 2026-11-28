package com.billform.cdmanager.domain.usecase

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

/** 覆盖 T-14、T-33、T-43。 */
class DeleteCertificateUseCaseTest {

    private val today = LocalDate.parse("2026-03-01")

    private fun newUseCase(
        repository: InMemoryCertificateRepository,
        tombstones: InMemoryTombstoneRepository = InMemoryTombstoneRepository(),
        scheduler: RecordingReminderScheduler = RecordingReminderScheduler(),
    ) = DeleteCertificateUseCase(repository, tombstones, scheduler, FixedClock.at(today))

    // T-14
    @Test
    fun `删除_清除记录与提醒`() = runTest {
        val repository = InMemoryCertificateRepository(listOf(Certificates.certificate(id = "A")))
        val scheduler = RecordingReminderScheduler()

        newUseCase(repository, scheduler = scheduler).invoke("A")

        assertEquals(0, repository.getAll().size)
        assertEquals(1, scheduler.cancelCount())
        assertTrue(scheduler.calls.single() is RecordingReminderScheduler.Call.Cancel)
    }

    @Test
    fun `删除_无待触发提醒时仍执行取消_保证I2`() = runTest {
        val repository = InMemoryCertificateRepository(listOf(Certificates.certificate(id = "A")))
        val scheduler = RecordingReminderScheduler()

        newUseCase(repository, scheduler = scheduler).invoke("A")

        assertEquals(
            listOf("A"),
            scheduler.calls.map { (it as RecordingReminderScheduler.Call.Cancel).certificateId },
        )
    }

    // T-43
    @Test
    fun `删除_写入墓碑_避免云端复活`() = runTest {
        val repository = InMemoryCertificateRepository(listOf(Certificates.certificate(id = "A")))
        val tombstones = InMemoryTombstoneRepository()

        newUseCase(repository, tombstones).invoke("A")

        assertEquals(1, tombstones.current.size)
        assertEquals("A", tombstones.current.single().certificateId)
        assertEquals(Certificates.instant("2026-03-01"), tombstones.current.single().deletedAt)
    }

    // T-33
    @Test
    fun `目标不存在_返回E007`() = runTest {
        val useCase = newUseCase(InMemoryCertificateRepository())

        assertEquals(ErrorCode.E007, errorCodeOf { useCase("missing") })
    }
}
