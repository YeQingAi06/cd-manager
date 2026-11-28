package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.SyncCounts
import com.billform.cdmanager.domain.model.SyncSnapshot
import com.billform.cdmanager.domain.model.SyncTombstone
import com.billform.cdmanager.domain.model.WebDavCredentials
import com.billform.cdmanager.domain.testdoubles.Certificates
import com.billform.cdmanager.domain.testdoubles.FakeSyncDocumentCodec
import com.billform.cdmanager.domain.testdoubles.FakeSyncRemoteStore
import com.billform.cdmanager.domain.testdoubles.FixedClock
import com.billform.cdmanager.domain.testdoubles.InMemoryCertificateRepository
import com.billform.cdmanager.domain.testdoubles.InMemorySyncCredentialsStore
import com.billform.cdmanager.domain.testdoubles.InMemoryTombstoneRepository
import com.billform.cdmanager.domain.testdoubles.RecordingReminderScheduler
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 覆盖 T-51 ~ T-56、T-71、T-72、T-82、T-83，
 * 契约见 docs/03-规格契约.md UC-11 与 R27–R31、R40。
 */
class SyncCertificatesUseCaseTest {

    private val today = LocalDate.parse("2026-06-01")
    private val credentials = WebDavCredentials("https://dav.jianguoyun.com/dav/", "me@example.com", "app-pass")

    private class Fixture(
        val certificates: InMemoryCertificateRepository,
        val tombstones: InMemoryTombstoneRepository,
        val remote: FakeSyncRemoteStore,
        val codec: FakeSyncDocumentCodec,
        val scheduler: RecordingReminderScheduler,
        val useCase: SyncCertificatesUseCase,
    )

    private fun fixture(
        localCertificates: List<Certificate> = emptyList(),
        localTombstones: List<SyncTombstone> = emptyList(),
        remoteSnapshot: SyncSnapshot? = null,
        configured: Boolean = true,
        downloadError: ErrorCode? = null,
    ): Fixture {
        val certificates = InMemoryCertificateRepository(localCertificates)
        val tombstones = InMemoryTombstoneRepository(localTombstones)
        val codec = FakeSyncDocumentCodec()
        val remote: FakeSyncRemoteStore = if (remoteSnapshot != null) {
            val document = "remote-doc"
            codec.register(document, remoteSnapshot)
            FakeSyncRemoteStore(initialDocument = document, downloadError = downloadError)
        } else {
            FakeSyncRemoteStore(downloadError = downloadError)
        }
        val scheduler = RecordingReminderScheduler()

        return Fixture(
            certificates = certificates,
            tombstones = tombstones,
            remote = remote,
            codec = codec,
            scheduler = scheduler,
            useCase = SyncCertificatesUseCase(
                credentialStore = InMemorySyncCredentialsStore(if (configured) credentials else null),
                remoteStore = remote,
                codec = codec,
                certificateRepository = certificates,
                tombstoneRepository = tombstones,
                clock = FixedClock.at(today),
                scheduler = scheduler,
            ),
        )
    }

    // T-51
    @Test
    fun `同步_首次上传本地快照并回写云端`() = runTest {
        val f = fixture(localCertificates = listOf(Certificates.certificate(id = "A")))

        val result = f.useCase()

        assertEquals(1, f.remote.uploadCount)
        // 本地无变化；云端新增 1 条
        assertTrue(result.local.isEmpty)
        assertEquals(SyncCounts(added = 1), result.cloud)
        assertTrue(result.uploaded)
        assertEquals(listOf("A"), f.codec.lastEncoded?.certificates?.map { it.id })
    }

    // T-52 / T-82（云端比本地多 → 只增加本地）
    @Test
    fun `同步_云端比本地多_只计本地新增`() = runTest {
        val f = fixture(
            remoteSnapshot = SyncSnapshot(
                certificates = listOf(Certificates.certificate(id = "R", tailNumber = "0009")),
            ),
        )

        val result = f.useCase()

        assertEquals(SyncCounts(added = 1), result.local)
        assertTrue(result.cloud.isEmpty)
        assertEquals(1, f.certificates.getAll().size)
        assertEquals("0009", f.certificates.findById("R")!!.tailNumber)
    }

    // T-82（本地比云端多 → 只计云端新增）
    @Test
    fun `同步_本地比云端多_只计云端新增`() = runTest {
        val shared = Certificates.certificate(id = "A")
        val f = fixture(
            localCertificates = listOf(shared, Certificates.certificate(id = "B", tailNumber = "0002")),
            remoteSnapshot = SyncSnapshot(certificates = listOf(shared)),
        )

        val result = f.useCase()

        assertTrue(result.local.isEmpty)
        assertEquals(SyncCounts(added = 1), result.cloud)
        assertEquals(1, f.remote.uploadCount)
    }

    // T-53 / T-82（云端墓碑删除本地记录 → 只计本地删除）
    @Test
    fun `同步_云端墓碑删除本地记录_只计本地删除`() = runTest {
        val f = fixture(
            localCertificates = listOf(Certificates.certificate(id = "A")),
            remoteSnapshot = SyncSnapshot(
                tombstones = listOf(SyncTombstone("A", Instant.parse("2026-06-05T00:00:00Z"))),
            ),
        )

        val result = f.useCase()

        assertEquals(SyncCounts(removed = 1), result.local)
        assertTrue(result.cloud.isEmpty)
        assertTrue(f.certificates.getAll().isEmpty())
    }

    // T-82（本地删除回写云端 → 只计云端删除）
    @Test
    fun `同步_本地删除回写云端_只计云端删除`() = runTest {
        val f = fixture(
            localTombstones = listOf(SyncTombstone("A", Instant.parse("2026-06-05T00:00:00Z"))),
            remoteSnapshot = SyncSnapshot(certificates = listOf(Certificates.certificate(id = "A"))),
        )

        val result = f.useCase()

        assertTrue(result.local.isEmpty)
        assertEquals(SyncCounts(removed = 1), result.cloud)
        assertEquals(1, f.remote.uploadCount)
    }

    // T-54 / T-83
    @Test
    fun `同步_二次执行无变更且不回写`() = runTest {
        val f = fixture(localCertificates = listOf(Certificates.certificate(id = "A")))

        f.useCase()
        val uploadsAfterFirst = f.remote.uploadCount
        val second = f.useCase()

        assertEquals(1, uploadsAfterFirst)
        assertEquals(uploadsAfterFirst, f.remote.uploadCount)
        assertFalse(second.uploaded)
        assertFalse(second.hasChanges)
        assertTrue(second.local.isEmpty)
        assertTrue(second.cloud.isEmpty)
    }

    // T-55
    @Test
    fun `同步_未配置凭据_返回E011且不修改数据`() = runTest {
        val f = fixture(
            localCertificates = listOf(Certificates.certificate(id = "A")),
            configured = false,
        )

        assertEquals(ErrorCode.E011, errorCodeOf { f.useCase() })
        assertEquals(1, f.certificates.getAll().size)
        assertEquals(0, f.remote.uploadCount)
    }

    // T-56
    @Test
    fun `同步_下载失败_不修改本地数据`() = runTest {
        val f = fixture(
            localCertificates = listOf(Certificates.certificate(id = "A")),
            downloadError = ErrorCode.E013,
        )

        assertEquals(ErrorCode.E013, errorCodeOf { f.useCase() })
        assertEquals(1, f.certificates.getAll().size)
        assertEquals(0, f.remote.uploadCount)
    }

    @Test
    fun `同步_清理超期墓碑`() = runTest {
        val old = SyncTombstone("OLD", Instant.parse("2026-01-01T00:00:00Z"))
        val fresh = SyncTombstone("NEW", Instant.parse("2026-05-30T00:00:00Z"))
        val f = fixture(localTombstones = listOf(old, fresh))

        f.useCase()

        assertEquals(listOf("NEW"), f.tombstones.current.map { it.certificateId })
    }

    // T-71
    @Test
    fun `同步_云端墓碑删除本地记录_取消提醒`() = runTest {
        val f = fixture(
            localCertificates = listOf(Certificates.certificate(id = "A")),
            remoteSnapshot = SyncSnapshot(
                tombstones = listOf(SyncTombstone("A", Instant.parse("2026-06-05T00:00:00Z"))),
            ),
        )

        f.useCase()

        assertEquals(
            listOf("A"),
            f.scheduler.calls
                .filterIsInstance<RecordingReminderScheduler.Call.Cancel>()
                .map { it.certificateId },
        )
    }

    // T-72
    @Test
    fun `同步_云端新增或更新_重排提醒`() = runTest {
        val f = fixture(
            localCertificates = listOf(Certificates.certificate(id = "A", tailNumber = "0001")),
            remoteSnapshot = SyncSnapshot(
                certificates = listOf(
                    Certificates.certificate(id = "R", tailNumber = "0009"),
                    Certificates.certificate(
                        id = "A",
                        tailNumber = "0001",
                        updatedAt = Certificates.instant("2026-06-05"),
                    ),
                ),
            ),
        )

        f.useCase()

        assertEquals(
            listOf("A", "R"),
            f.scheduler.calls
                .filterIsInstance<RecordingReminderScheduler.Call.ScheduleTimed>()
                .map { it.certificateId }
                .sorted(),
        )
        assertEquals(2, f.scheduler.cancelCount())
    }
}
