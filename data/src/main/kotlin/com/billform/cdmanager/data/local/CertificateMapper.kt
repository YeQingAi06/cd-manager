package com.billform.cdmanager.data.local

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.DisposalDecision
import com.billform.cdmanager.domain.policy.TermCalculator
import java.time.Instant
import java.time.LocalDate

/** 领域对象与持久化实体之间的映射（防腐层）。 */
internal object CertificateMapper {

    fun toDomain(entity: CertificateEntity): Certificate {
        val depositDate = LocalDate.parse(entity.depositDate)
        val maturityDate = LocalDate.parse(entity.maturityDate)
        return Certificate(
            id = entity.id,
            bankName = entity.bankName,
            tailNumber = entity.tailNumber,
            ownerCode = entity.ownerCode,
            depositDate = depositDate,
            // 历史数据无年限时按 R37 反算，保证所有界面都有值（R38）
            termYears = entity.termYears
                ?: TermCalculator.derivedYearsOrNull(depositDate, maturityDate),
            maturityDate = maturityDate,
            createdAt = Instant.parse(entity.createdAt),
            updatedAt = Instant.parse(entity.updatedAt),
            disposalDecision = entity.disposalDecision?.let { DisposalDecision.valueOf(it) },
            autoRenew = entity.autoRenew,
        )
    }

    fun toEntity(certificate: Certificate, calendarEventId: Long?): CertificateEntity = CertificateEntity(
        id = certificate.id,
        bankName = certificate.bankName,
        tailNumber = certificate.tailNumber,
        ownerCode = certificate.ownerCode,
        depositDate = certificate.depositDate.toString(),
        termYears = certificate.termYears
            ?: TermCalculator.derivedYearsOrNull(certificate.depositDate, certificate.maturityDate),
        maturityDate = certificate.maturityDate.toString(),
        createdAt = certificate.createdAt.toString(),
        updatedAt = certificate.updatedAt.toString(),
        disposalDecision = certificate.disposalDecision?.name,
        calendarEventId = calendarEventId,
        autoRenew = certificate.autoRenew,
    )
}
