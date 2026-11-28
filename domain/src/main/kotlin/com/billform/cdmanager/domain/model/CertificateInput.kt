package com.billform.cdmanager.domain.model

import java.time.LocalDate

/**
 * 用户输入的原始存单数据（未校验、未规范化）。
 *
 * [termYears] 为原始文本（可为空、可非法），由 [com.billform.cdmanager.domain.policy.CertificateValidator] 解析（R35–R37）。
 */
data class CertificateInput(
    val bankName: String,
    val tailNumber: String,
    val ownerCode: String,
    val depositDate: LocalDate?,
    val maturityDate: LocalDate?,
    val termYears: String? = null,
    /** 是否自动转存。 */
    val autoRenew: Boolean = false,
)

/** 校验并规范化后的存单数据。 */
data class ValidatedCertificateInput(
    val bankName: String,
    val tailNumber: String,
    val ownerCode: String,
    val depositDate: LocalDate,
    val maturityDate: LocalDate,
    /** 规范化后的存储年限；为空表示不足 1 年或未提供且无法反算 */
    val termYears: Int? = null,
    val autoRenew: Boolean = false,
)
