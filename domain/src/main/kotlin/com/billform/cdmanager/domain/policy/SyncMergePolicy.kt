package com.billform.cdmanager.domain.policy

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.SyncSnapshot
import com.billform.cdmanager.domain.model.SyncTombstone

/**
 * 云同步合并策略（R21–R26）。
 *
 * 纯函数：给定本机与云端快照，产出一份合并结果。
 * 保证**幂等**（`merge(a, a) == a`）与**对称**（`merge(a, b)` 与 `merge(b, a)` 等价且排序一致）——
 * 为此同一条数据在时间戳相同时以内容摘要打破平局，而不是依赖遍历顺序。
 */
object SyncMergePolicy {

    fun merge(local: SyncSnapshot, remote: SyncSnapshot): SyncSnapshot {
        val certificatesById = (local.certificates + remote.certificates)
            .groupBy { it.id }
            .mapValues { (_, versions) -> versions.maxWithOrNull(certificateOrder)!! }

        val tombstonesById = (local.tombstones + remote.tombstones)
            .groupBy { it.certificateId }
            .mapValues { (_, versions) -> versions.maxWithOrNull(tombstoneOrder)!! }

        val survivingCertificates = mutableListOf<Certificate>()
        val survivingTombstones = mutableListOf<SyncTombstone>()

        for (id in certificatesById.keys + tombstonesById.keys) {
            val certificate = certificatesById[id]
            val tombstone = tombstonesById[id]

            when {
                // 时间戳相等时保留存单，避免因精度问题误删（R23）
                certificate != null && tombstone == null -> survivingCertificates += certificate
                certificate == null && tombstone != null -> survivingTombstones += tombstone
                certificate != null && tombstone != null ->
                    if (tombstone.deletedAt > certificate.updatedAt) {
                        survivingTombstones += tombstone
                    } else {
                        survivingCertificates += certificate
                    }
            }
        }

        return SyncSnapshot(
            certificates = survivingCertificates.sortedWith(CertificateMaturityComparator.thenBy { it.id }),
            tombstones = survivingTombstones.sortedWith(compareBy({ it.deletedAt }, { it.certificateId })),
        )
    }

    private val certificateOrder: Comparator<Certificate> =
        compareBy<Certificate> { it.updatedAt }.thenBy { it.digest() }

    private val tombstoneOrder: Comparator<SyncTombstone> =
        compareBy<SyncTombstone> { it.deletedAt }.thenBy { it.certificateId }

    private fun Certificate.digest(): String = listOf(
        id,
        bankName,
        tailNumber,
        ownerCode,
        depositDate.toString(),
        maturityDate.toString(),
        createdAt.toString(),
        updatedAt.toString(),
        disposalDecision?.name.orEmpty(),
        autoRenew.toString(),
    ).joinToString("|")
}
