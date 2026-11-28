package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.CertificateInput
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.policy.CertificateValidator
import com.billform.cdmanager.domain.port.CertificateRepository
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.port.ReminderScheduler
import java.util.UUID

/**
 * UC-01 新增存单。
 * 后置：落库 → 排提醒 → 返回新记录。任一校验失败即不落库、不排提醒。
 */
class AddCertificateUseCase(
    private val repository: CertificateRepository,
    private val scheduler: ReminderScheduler,
    private val clock: Clock,
) {
    suspend operator fun invoke(input: CertificateInput): Certificate {
        val validated = CertificateValidator.validate(input)

        repository.findDuplicate(
            bankName = validated.bankName,
            tailNumber = validated.tailNumber,
            ownerCode = validated.ownerCode,
            maturityDate = validated.maturityDate,
        )?.let { throw DomainException(ErrorCode.E005) }

        val now = clock.now()
        val certificate = Certificate(
            id = UUID.randomUUID().toString(),
            bankName = validated.bankName,
            tailNumber = validated.tailNumber,
            ownerCode = validated.ownerCode,
            depositDate = validated.depositDate,
            termYears = validated.termYears,
            maturityDate = validated.maturityDate,
            createdAt = now,
            updatedAt = now,
            disposalDecision = null,
            autoRenew = validated.autoRenew,
        )

        repository.insert(certificate)
        syncReminder(certificate, cancelFirst = false, clock = clock, scheduler = scheduler)
        return certificate
    }
}
