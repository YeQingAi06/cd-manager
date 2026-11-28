package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.SyncResult
import com.billform.cdmanager.domain.model.SyncSnapshot
import com.billform.cdmanager.domain.policy.SyncDiff
import com.billform.cdmanager.domain.policy.SyncMergePolicy
import com.billform.cdmanager.domain.port.CertificateRepository
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.port.ReminderScheduler
import com.billform.cdmanager.domain.port.SyncCredentialsStore
import com.billform.cdmanager.domain.port.SyncDocumentCodec
import com.billform.cdmanager.domain.port.SyncRemoteStore
import com.billform.cdmanager.domain.port.TombstoneRepository
import java.time.Duration

/**
 * UC-11 云同步：读取两端快照 → 合并 → 写回本地 → 必要时回写云端。
 *
 * 任一步失败都不修改本地数据（R30）；未配置凭据时抛 `E011`（R31）。
 * 结果按方向分列统计本地变化与云端变化（R40）。
 */
class SyncCertificatesUseCase(
    private val credentialStore: SyncCredentialsStore,
    private val remoteStore: SyncRemoteStore,
    private val codec: SyncDocumentCodec,
    private val certificateRepository: CertificateRepository,
    private val tombstoneRepository: TombstoneRepository,
    private val clock: Clock,
    private val scheduler: ReminderScheduler,
) {

    suspend operator fun invoke(): SyncResult {
        val credentials = credentialStore.current() ?: throw DomainException(ErrorCode.E011)

        // ① 本地快照
        val local = readLocalSnapshot()

        // ② 下载云端文档；不存在时视为空快照
        val remoteDocument = remoteStore.download(credentials)
        val remote = if (remoteDocument == null) {
            SyncSnapshot()
        } else {
            codec.decode(remoteDocument)
        }

        // ③ 合并
        val merged = SyncMergePolicy.merge(local, remote)

        // ④ 统计两侧变化（R40）
        val localCounts = SyncDiff.between(local, merged)
        val cloudCounts = SyncDiff.between(remote, merged)

        // ⑤ 写回本地
        applyLocally(local, merged)

        // ⑥ 结果与云端不一致才回写（R28）
        val uploaded = if (remoteDocument == null || merged != remote) {
            remoteStore.upload(credentials, codec.encode(merged))
            true
        } else {
            false
        }

        // ⑦ 清理超期墓碑（R29）
        tombstoneRepository.purgeBefore(clock.now().minus(TOMBSTONE_RETENTION))

        return SyncResult(local = localCounts, cloud = cloudCounts, uploaded = uploaded)
    }

    private suspend fun readLocalSnapshot(): SyncSnapshot = SyncSnapshot(
        certificates = certificateRepository.getAll(),
        tombstones = tombstoneRepository.getAll(),
    )

    private suspend fun applyLocally(local: SyncSnapshot, merged: SyncSnapshot) {
        val localById = local.certificates.associateBy { it.id }
        val mergedById = merged.certificates.associateBy { it.id }

        // 需要重排提醒的记录（新增 / 更新），以及需要取消提醒的记录 id（删除）
        val reminderTargets = mutableListOf<Certificate>()
        val removedIds = mutableListOf<String>()

        for (certificate in merged.certificates) {
            val existing = localById[certificate.id]
            when {
                existing == null -> {
                    certificateRepository.insert(certificate)
                    reminderTargets += certificate
                }

                existing != certificate -> {
                    certificateRepository.update(certificate)
                    reminderTargets += certificate
                }
            }
        }

        for (certificate in local.certificates) {
            if (certificate.id !in mergedById) {
                // 已由墓碑表达删除，此处不再写新墓碑
                certificateRepository.delete(certificate.id)
                removedIds += certificate.id
            }
        }

        val localTombstoneIds = local.tombstones.mapTo(mutableSetOf()) { it.certificateId }
        for (tombstone in merged.tombstones) {
            if (tombstone.certificateId !in localTombstoneIds) {
                tombstoneRepository.insert(tombstone)
            }
        }

        // 提醒同步（R34）：云端写入的记录按当前规则重排；云端删除的记录取消提醒
        for (certificate in reminderTargets) {
            syncReminder(certificate, cancelFirst = true, clock = clock, scheduler = scheduler)
        }
        for (id in removedIds) {
            scheduler.cancel(id)
        }
    }

    private companion object {
        /** 墓碑保留期（R29）。 */
        val TOMBSTONE_RETENTION: Duration = Duration.ofDays(90)
    }
}
