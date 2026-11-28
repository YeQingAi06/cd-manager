package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.CertificateStatus
import com.billform.cdmanager.domain.model.DisposalDecision
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.SyncTombstone
import com.billform.cdmanager.domain.port.CertificateRepository
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.port.ReminderScheduler
import com.billform.cdmanager.domain.port.TombstoneRepository

/**
 * UC-04 处置已到期存单。
 *
 * 幂等：仅对 RETAIN 成立 —— 已处置为 RETAIN 的存单重复提交 RETAIN 为无操作成功；
 * 提交 DELETE 返回 E008。DELETE 处置后记录已物理删除，重复提交返回 E007。
 */
class DisposeExpiredCertificateUseCase(
    private val repository: CertificateRepository,
    private val tombstoneRepository: TombstoneRepository,
    private val scheduler: ReminderScheduler,
    private val clock: Clock,
) {
    suspend operator fun invoke(id: String, decision: DisposalDecision) {
        val certificate = repository.findById(id) ?: throw DomainException(ErrorCode.E007)
        val status = certificate.status(clock.today())

        // RETAIN 幂等：已保留的存单再次提交 RETAIN 视为成功且无副作用。
        if (status == CertificateStatus.EXPIRED &&
            certificate.disposalDecision == decision &&
            decision == DisposalDecision.RETAIN
        ) {
            return
        }

        if (status != CertificateStatus.PENDING_DISPOSAL) {
            throw DomainException(ErrorCode.E008)
        }

        when (decision) {
            DisposalDecision.DELETE -> {
                repository.delete(id)
                // 写墓碑，避免云端旧数据把删除的记录复活（R27）
                tombstoneRepository.insert(SyncTombstone(certificateId = id, deletedAt = clock.now()))
                scheduler.cancel(id)
            }

            DisposalDecision.RETAIN -> {
                repository.update(
                    certificate.copy(
                        disposalDecision = DisposalDecision.RETAIN,
                        updatedAt = clock.now(),
                    )
                )
                scheduler.cancel(id)
            }
        }
    }
}
