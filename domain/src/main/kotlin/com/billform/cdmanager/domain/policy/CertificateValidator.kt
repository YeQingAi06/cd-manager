package com.billform.cdmanager.domain.policy

import com.billform.cdmanager.domain.model.CertificateInput
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.ValidatedCertificateInput
import java.time.LocalDate

/**
 * 存单输入校验与规范化，见 docs/03-规格契约.md §1.1。
 *
 * 规则来源：R1 / R2 / R3 / R4 / R35 / R37。任一不满足即抛 [DomainException]。
 */
object CertificateValidator {

    private val TAIL_NUMBER_REGEX = Regex("^\\d{1,4}$")

    fun validate(input: CertificateInput): ValidatedCertificateInput {
        val bankName = input.bankName.trim()
        if (bankName.isEmpty() || bankName.length > 20) {
            throw DomainException(ErrorCode.E001)
        }

        val rawTailNumber = input.tailNumber.trim()
        if (!TAIL_NUMBER_REGEX.matches(rawTailNumber)) {
            throw DomainException(ErrorCode.E002)
        }
        val tailNumber = rawTailNumber.padStart(4, '0')

        val ownerCode = input.ownerCode.trim()
        if (ownerCode.isEmpty() || ownerCode.length > 20) {
            throw DomainException(ErrorCode.E003)
        }

        val depositDate = input.depositDate
            ?: throw DomainException(ErrorCode.E004)
        val maturityDate = input.maturityDate
            ?: throw DomainException(ErrorCode.E004)

        if (!maturityDate.isAfter(depositDate)) {
            throw DomainException(ErrorCode.E004)
        }

        val termYears = resolveTermYears(input.termYears, depositDate, maturityDate)
        // 自动转存必须能确定存储年限，否则无法推算后续转存周期。
        if (input.autoRenew && termYears == null) {
            throw DomainException(ErrorCode.E017)
        }

        return ValidatedCertificateInput(
            bankName = bankName,
            tailNumber = tailNumber,
            ownerCode = ownerCode,
            depositDate = depositDate,
            maturityDate = maturityDate,
            termYears = termYears,
            autoRenew = input.autoRenew,
        )
    }

    /**
     * 解析存储年限（R35 / R37）：
     * - 为空 → 由存入日期与到期日期反算（不足 1 年则为 null）；
     * - 非整数或超出 1..50 → `E017`。
     */
    private fun resolveTermYears(raw: String?, depositDate: LocalDate, maturityDate: LocalDate): Int? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return TermCalculator.derivedYearsOrNull(depositDate, maturityDate)
        }
        val parsed = trimmed.toIntOrNull() ?: throw DomainException(ErrorCode.E017)
        if (parsed !in TermCalculator.MIN_YEARS..TermCalculator.MAX_YEARS) {
            throw DomainException(ErrorCode.E017)
        }
        return parsed
    }
}
