package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.SyncTombstone
import com.billform.cdmanager.domain.port.CertificateRepository
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.port.ReminderScheduler
import com.billform.cdmanager.domain.port.TombstoneRepository

/**
 * UC-03 删除存单。
 *
 * 后置：记录物理删除 + 写入删除墓碑（R27，避免云端旧数据复活）+ 无条件取消提醒（保证 I2）。
 */
class DeleteCertificateUseCase(
    private val repository: CertificateRepository,
    private val tombstoneRepository: TombstoneRepository,
    private val scheduler: ReminderScheduler,
    private val clock: Clock,
) {
    suspend operator fun invoke(id: String) {
        repository.findById(id) ?: throw DomainException(ErrorCode.E007)
        repository.delete(id)
        tombstoneRepository.insert(SyncTombstone(certificateId = id, deletedAt = clock.now()))
        scheduler.cancel(id)
    }
}
