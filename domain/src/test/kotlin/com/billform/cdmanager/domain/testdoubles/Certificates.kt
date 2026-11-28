package com.billform.cdmanager.domain.testdoubles

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.DisposalDecision
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 测试数据工厂，减少各测试文件中的样板。 */
object Certificates {

    val ZONE: ZoneId = ZoneId.of("Asia/Shanghai")

    fun instant(date: String, hour: Int = 0): Instant =
        LocalDate.parse(date).atTime(hour, 0).atZone(ZONE).toInstant()

    fun certificate(
        id: String = "id-1",
        bankName: String = "农业银行",
        tailNumber: String = "0023",
        ownerCode: String = "老张",
        depositDate: String = "2026-03-01",
        termYears: Int? = null,
        maturityDate: String = "2026-09-01",
        createdAt: Instant = instant("2026-03-01"),
        updatedAt: Instant = createdAt,
        disposalDecision: DisposalDecision? = null,
        autoRenew: Boolean = false,
    ): Certificate = Certificate(
        id = id,
        bankName = bankName,
        tailNumber = tailNumber,
        ownerCode = ownerCode,
        depositDate = LocalDate.parse(depositDate),
        termYears = termYears,
        maturityDate = LocalDate.parse(maturityDate),
        createdAt = createdAt,
        updatedAt = updatedAt,
        disposalDecision = disposalDecision,
        autoRenew = autoRenew,
    )
}
