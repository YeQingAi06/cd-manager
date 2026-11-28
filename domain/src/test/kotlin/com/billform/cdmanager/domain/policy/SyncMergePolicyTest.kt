package com.billform.cdmanager.domain.policy

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.SyncSnapshot
import com.billform.cdmanager.domain.model.SyncTombstone
import com.billform.cdmanager.domain.testdoubles.Certificates
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 覆盖 T-45 ~ T-50，契约见 docs/03-规格契约.md UC-11 与 R22–R26。
 */
class SyncMergePolicyTest {

    private fun certificate(
        id: String,
        updatedAt: String,
        maturityDate: String = "2026-09-01",
        ownerCode: String = "老张",
    ): Certificate = Certificates.certificate(
        id = id,
        tailNumber = "0001",
        ownerCode = ownerCode,
        maturityDate = maturityDate,
        createdAt = Instant.parse("2026-03-01T00:00:00Z"),
        updatedAt = Instant.parse(updatedAt),
    )

    private fun tombstone(id: String, deletedAt: String) =
        SyncTombstone(certificateId = id, deletedAt = Instant.parse(deletedAt))

    // T-45
    @Test
    fun `合并_取最后动作时间较晚者`() {
        val local = SyncSnapshot(
            certificates = listOf(certificate("A", "2026-05-01T00:00:00Z", ownerCode = "本地")),
        )
        val remote = SyncSnapshot(
            certificates = listOf(certificate("A", "2026-06-01T00:00:00Z", ownerCode = "云端")),
        )

        val merged = SyncMergePolicy.merge(local, remote)

        assertEquals(1, merged.certificates.size)
        assertEquals("云端", merged.certificates.single().ownerCode)
    }

    // T-46
    @Test
    fun `合并_墓碑较晚则删除_存单较晚则保留`() {
        val deleted = SyncMergePolicy.merge(
            local = SyncSnapshot(certificates = listOf(certificate("A", "2026-05-01T00:00:00Z"))),
            remote = SyncSnapshot(tombstones = listOf(tombstone("A", "2026-06-01T00:00:00Z"))),
        )
        assertTrue(deleted.certificates.isEmpty())
        assertEquals(listOf("A"), deleted.tombstones.map { it.certificateId })

        val revived = SyncMergePolicy.merge(
            local = SyncSnapshot(certificates = listOf(certificate("A", "2026-07-01T00:00:00Z"))),
            remote = SyncSnapshot(tombstones = listOf(tombstone("A", "2026-06-01T00:00:00Z"))),
        )
        assertEquals(listOf("A"), revived.certificates.map { it.id })
        assertTrue(revived.tombstones.isEmpty())
    }

    // T-47
    @Test
    fun `合并_时间相等_保留存单不删除`() {
        val sameInstant = "2026-06-01T00:00:00Z"

        val merged = SyncMergePolicy.merge(
            local = SyncSnapshot(certificates = listOf(certificate("A", sameInstant))),
            remote = SyncSnapshot(tombstones = listOf(tombstone("A", sameInstant))),
        )

        assertEquals(listOf("A"), merged.certificates.map { it.id })
        assertTrue(merged.tombstones.isEmpty())
    }

    // T-48
    @Test
    fun `合并_幂等_合并结果是规范形式的不动点`() {
        val snapshot = SyncSnapshot(
            certificates = listOf(
                certificate("B", "2026-05-01T00:00:00Z", maturityDate = "2026-10-01"),
                certificate("A", "2026-05-01T00:00:00Z", maturityDate = "2026-09-01"),
            ),
            tombstones = listOf(tombstone("X", "2026-04-01T00:00:00Z")),
        )

        val once = SyncMergePolicy.merge(snapshot, snapshot)

        // 合并输出为规范形式（排序固定），再次合并不再变化
        assertEquals(once, SyncMergePolicy.merge(once, once))
        assertEquals(listOf("A", "B"), once.certificates.map { it.id })
        assertEquals(snapshot.certificates.map { it.id }.toSet(), once.certificates.map { it.id }.toSet())
        assertEquals(snapshot.tombstones, once.tombstones)
    }

    // T-49
    @Test
    fun `合并_对称_merge(a,b)等价于merge(b,a)`() {
        val local = SyncSnapshot(
            certificates = listOf(
                certificate("A", "2026-05-01T00:00:00Z", ownerCode = "本地A"),
                certificate("B", "2026-07-01T00:00:00Z", ownerCode = "本地B"),
                certificate("C", "2026-05-01T00:00:00Z", ownerCode = "仅本地"),
            ),
            tombstones = listOf(tombstone("Z", "2026-03-01T00:00:00Z")),
        )
        val remote = SyncSnapshot(
            certificates = listOf(
                certificate("A", "2026-06-01T00:00:00Z", ownerCode = "云端A"),
                certificate("B", "2026-06-01T00:00:00Z", ownerCode = "云端B"),
                certificate("D", "2026-05-01T00:00:00Z", ownerCode = "仅云端"),
            ),
            tombstones = listOf(tombstone("Y", "2026-04-01T00:00:00Z")),
        )

        assertEquals(
            SyncMergePolicy.merge(local, remote),
            SyncMergePolicy.merge(remote, local),
        )
    }

    @Test
    fun `合并_输出排序稳定_按到期日与id`() {
        val merged = SyncMergePolicy.merge(
            SyncSnapshot(
                certificates = listOf(
                    certificate("B", "2026-05-01T00:00:00Z", maturityDate = "2026-10-01"),
                    certificate("A", "2026-05-01T00:00:00Z", maturityDate = "2026-09-01"),
                )
            ),
            SyncSnapshot(),
        )

        assertEquals(listOf("A", "B"), merged.certificates.map { it.id })
    }
}
