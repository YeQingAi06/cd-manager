package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.CertificateInput
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.policy.CertificateValidator
import com.billform.cdmanager.domain.port.CertificateRepository
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.port.ReminderScheduler

/**
 * UC-02 修改存单。
 *
 * 后置：① 字段更新；② 提醒先取消再重排；③ 处置决策按 R18 处理：
 * 编辑使已到期存单复活 → 决策重置为 null；未改变「已到期/未到期」属性 → 决策保留。
 */
class UpdateCertificateUseCase(
    private val repository: CertificateRepository,
    private val scheduler: ReminderScheduler,
    private val clock: Clock,
) {
    suspend operator fun invoke(id: String, input: CertificateInput): Certificate {
        val existing = repository.findById(id) ?: throw DomainException(ErrorCode.E007)
        val validated = CertificateValidator.validate(input)

        repository.findDuplicate(
            bankName = validated.bankName,
            tailNumber = validated.tailNumber,
            ownerCode = validated.ownerCode,
            maturityDate = validated.maturityDate,
            excludeId = id,
        )?.let { throw DomainException(ErrorCode.E005) }

        val today = clock.today()
        val wasExpired = !today.isBefore(existing.maturityDate)
        val willBeExpired = !today.isBefore(validated.maturityDate)

        // R18：仅「复活」才重置决策；其余情况保留原决策。
        val decision = if (wasExpired && !willBeExpired) null else existing.disposalDecision

        val updated = existing.copy(
            bankName = validated.bankName,
            tailNumber = validated.tailNumber,
            ownerCode = validated.ownerCode,
            depositDate = validated.depositDate,
            termYears = validated.termYears,
            maturityDate = validated.maturityDate,
            updatedAt = clock.now(),
            disposalDecision = decision,
            autoRenew = validated.autoRenew,
        )

        repository.update(updated)
        syncReminder(updated, cancelFirst = true, clock = clock, scheduler = scheduler)
        return updated
    }
}
