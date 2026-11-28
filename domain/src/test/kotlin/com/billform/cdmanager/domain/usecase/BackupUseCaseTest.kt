package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.DisposalDecision
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.port.BackupEntry
import com.billform.cdmanager.domain.testdoubles.Certificates
import com.billform.cdmanager.domain.testdoubles.FakeBackupService
import com.billform.cdmanager.domain.testdoubles.FixedClock
import com.billform.cdmanager.domain.testdoubles.InMemoryCertificateRepository
import com.billform.cdmanager.domain.testdoubles.InMemoryTombstoneRepository
import com.billform.cdmanager.domain.testdoubles.RecordingReminderScheduler
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * 覆盖 T-25 ~ T-28、T-35、T-36。
 *
 * 说明：本文件验证导入/导出的**用例编排语义**；真实 JSON 编解码（含 E009/E010 文本解析）
 * 由 :data 模块的 JsonBackupService 及其单测负责。
 */
class BackupUseCaseTest {

    private val today = LocalDate.parse("2026-03-01")

    private fun setup(
        existing: List<Certificate> = emptyList(),
        entries: List<BackupEntry> = emptyList(),
        decodeError: ErrorCode? = null,
    ): Triple<InMemoryCertificateRepository, RecordingReminderScheduler, FakeBackupService> = Triple(
        InMemoryCertificateRepository(existing),
        RecordingReminderScheduler(),
        FakeBackupService(entries = entries, decodeError = decodeError),
    )

    private fun importUseCase(
        repository: InMemoryCertificateRepository,
        scheduler: RecordingReminderScheduler,
        backup: FakeBackupService,
    ) = ImportBackupUseCase(
        repository,
        backup,
        InMemoryTombstoneRepository(),
        scheduler,
        FixedClock.at(today),
    )

    // T-25
    @Test
    fun `导出_包含全部存单且不含系统内部字段`() = runTest {
        val source = listOf(
            Certificates.certificate(id = "A"),
            Certificates.certificate(id = "B", tailNumber = "0099", maturityDate = "2027-01-01"),
        )
        val repository = InMemoryCertificateRepository(source)
        val backup = FakeBackupService()

        val json = ExportBackupUseCase(repository, backup).invoke()

        assertEquals(source, backup.encodedCertificates)
        assertEquals("A\nB", json)
    }

    // T-25（导入方向的数据等价）
    @Test
    fun `导入_保留原id与决策_数据等价`() = runTest {
        val source = Certificates.certificate(
            id = "A",
            maturityDate = "2026-09-01",
            disposalDecision = DisposalDecision.RETAIN,
        )
        val repository = InMemoryCertificateRepository()
        val (_, scheduler, backup) = setup(entries = listOf(FakeBackupService.entryOf(source)))

        val result = importUseCase(repository, scheduler, backup).invoke("ignored")

        assertEquals(1, result.imported)
        val stored = repository.findById("A")
        assertNotNull(stored)
        assertEquals(source.bankName, stored!!.bankName)
        assertEquals(source.tailNumber, stored.tailNumber)
        assertEquals(source.ownerCode, stored.ownerCode)
        assertEquals(source.depositDate, stored.depositDate)
        assertEquals(source.maturityDate, stored.maturityDate)
        assertEquals(source.createdAt, stored.createdAt)
        assertEquals(DisposalDecision.RETAIN, stored.disposalDecision)
    }

    // T-26
    @Test
    fun `导入_非法JSON_返回E009`() = runTest {
        val (repository, scheduler, _) = setup()

        assertEquals(
            ErrorCode.E009,
            errorCodeOf {
                ImportBackupUseCase(
                    repository,
                    FakeBackupService(decodeError = ErrorCode.E009),
                    InMemoryTombstoneRepository(),
                    scheduler,
                    FixedClock.at(today),
                ).invoke("bad")
            },
        )
    }

    // T-27
    @Test
    fun `导入_版本不支持_返回E010`() = runTest {
        val (repository, scheduler, _) = setup()

        assertEquals(
            ErrorCode.E010,
            errorCodeOf {
                ImportBackupUseCase(
                    repository,
                    FakeBackupService(decodeError = ErrorCode.E010),
                    InMemoryTombstoneRepository(),
                    scheduler,
                    FixedClock.at(today),
                ).invoke("v99")
            },
        )
    }

    // T-28
    @Test
    fun `导入_非法条目跳过并计数`() = runTest {
        val valid1 = Certificates.certificate(id = "A", tailNumber = "0001")
        val valid2 = Certificates.certificate(id = "B", tailNumber = "0002", maturityDate = "2027-01-01")
        val invalid = BackupEntry(
            id = "BAD",
            bankName = "农业银行",
            tailNumber = "123456", // 超 4 位 → E002
            ownerCode = "老张",
            depositDate = "2026-03-01",
            maturityDate = "2026-09-01",
            createdAt = "2026-03-01T00:00:00Z",
            updatedAt = "2026-03-01T00:00:00Z",
        )

        val repository = InMemoryCertificateRepository()
        val (_, scheduler, backup) = setup(
            entries = listOf(FakeBackupService.entryOf(valid1), invalid, FakeBackupService.entryOf(valid2)),
        )

        val result = importUseCase(repository, scheduler, backup).invoke("ignored")

        assertEquals(2, result.imported)
        assertEquals(1, result.skipped)
        assertEquals(2, repository.getAll().size)
    }

    // T-35
    @Test
    fun `导入后_未到期存单重排提醒_已到期不排程`() = runTest {
        val active1 = Certificates.certificate(id = "A", tailNumber = "0001", maturityDate = "2026-09-01")
        val active2 = Certificates.certificate(id = "B", tailNumber = "0002", maturityDate = "2026-10-01")
        val expired = Certificates.certificate(id = "C", tailNumber = "0003", maturityDate = "2026-01-01")

        val repository = InMemoryCertificateRepository()
        val (_, scheduler, backup) = setup(
            entries = listOf(active1, active2, expired).map { FakeBackupService.entryOf(it) },
        )

        importUseCase(repository, scheduler, backup).invoke("ignored")

        assertEquals(2, scheduler.scheduleCount())
        assertEquals(0, scheduler.notifyCount())
    }

    // T-36
    @Test
    fun `导入冲突_id冲突与唯一键冲突均跳过并计数`() = runTest {
        val existing = Certificates.certificate(id = "A", tailNumber = "0001")
        val repository = InMemoryCertificateRepository(listOf(existing))

        val idConflict = Certificates.certificate(id = "A", tailNumber = "0009")
        val keyConflict = Certificates.certificate(id = "NEW", tailNumber = "0001") // 同唯一键
        val duplicateInFileTwice = Certificates.certificate(id = "D", tailNumber = "0004")
        val fresh = Certificates.certificate(id = "F", tailNumber = "0005", maturityDate = "2027-05-01")

        val (_, scheduler, backup) = setup(
            entries = listOf(
                FakeBackupService.entryOf(idConflict),
                FakeBackupService.entryOf(keyConflict),
                FakeBackupService.entryOf(duplicateInFileTwice),
                FakeBackupService.entryOf(duplicateInFileTwice),
                FakeBackupService.entryOf(fresh),
            ),
        )

        val result = importUseCase(repository, scheduler, backup).invoke("ignored")

        assertEquals(2, result.imported) // duplicateInFileTwice(先出现) + fresh
        assertEquals(3, result.skipped)  // idConflict + keyConflict + 文件内重复
        assertEquals(3, repository.getAll().size)
    }

    // T-78
    @Test
    fun `导入_v1文件无年限_按日期反算`() = runTest {
        // 旧备份条目无 termYears（模拟 schemaVersion = 1 的文档）
        val legacy = BackupEntry(
            id = "OLD",
            bankName = "农商银行",
            tailNumber = "1245",
            ownerCode = "老李",
            depositDate = "2025-11-28",
            maturityDate = "2028-11-28",
            createdAt = "2025-11-28T00:00:00Z",
            updatedAt = "2025-11-28T00:00:00Z",
        )
        val repository = InMemoryCertificateRepository()
        val (_, scheduler, backup) = setup(entries = listOf(legacy))

        importUseCase(repository, scheduler, backup).invoke("ignored")

        assertEquals(3, repository.findById("OLD")?.termYears)
    }
}
