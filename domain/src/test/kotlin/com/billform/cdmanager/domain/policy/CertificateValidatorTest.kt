package com.billform.cdmanager.domain.policy

import com.billform.cdmanager.domain.model.CertificateInput
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * 覆盖 T-01 ~ T-05，契约见 docs/03-规格契约.md §1.1。
 */
class CertificateValidatorTest {

    private fun input(
        bankName: String = "农业银行",
        tailNumber: String = "23",
        ownerCode: String = "老张",
        depositDate: LocalDate? = LocalDate.parse("2026-03-01"),
        maturityDate: LocalDate? = LocalDate.parse("2026-09-01"),
        termYears: String? = null,
        autoRenew: Boolean = false,
    ) = CertificateInput(bankName, tailNumber, ownerCode, depositDate, maturityDate, termYears, autoRenew)

    private fun errorCodeOf(input: CertificateInput): ErrorCode =
        assertThrows(DomainException::class.java) { CertificateValidator.validate(input) }.errorCode

    // T-01
    @Test
    fun `尾号规范化_补零到四位`() {
        assertEquals("0023", CertificateValidator.validate(input(tailNumber = "23")).tailNumber)
        assertEquals("0000", CertificateValidator.validate(input(tailNumber = "0")).tailNumber)
        assertEquals("1234", CertificateValidator.validate(input(tailNumber = "1234")).tailNumber)
    }

    // T-02
    @Test
    fun `尾号非法输入_返回E002`() {
        assertEquals(ErrorCode.E002, errorCodeOf(input(tailNumber = "12345")))
        assertEquals(ErrorCode.E002, errorCodeOf(input(tailNumber = "12a4")))
        assertEquals(ErrorCode.E002, errorCodeOf(input(tailNumber = "")))
        assertEquals(ErrorCode.E002, errorCodeOf(input(tailNumber = "一二三四")))
    }

    // T-03
    @Test
    fun `银行名_空或超长_返回E001`() {
        assertEquals(ErrorCode.E001, errorCodeOf(input(bankName = "   ")))

        val bank20 = "长".repeat(20)
        assertEquals(bank20, CertificateValidator.validate(input(bankName = bank20)).bankName)

        assertEquals(ErrorCode.E001, errorCodeOf(input(bankName = "长".repeat(21))))
    }

    // T-04
    @Test
    fun `户主代号_边界_1与20与21`() {
        assertEquals("甲", CertificateValidator.validate(input(ownerCode = "甲")).ownerCode)

        val owner20 = "甲".repeat(20)
        assertEquals(owner20, CertificateValidator.validate(input(ownerCode = owner20)).ownerCode)

        assertEquals(ErrorCode.E003, errorCodeOf(input(ownerCode = "甲".repeat(21))))
        assertEquals(ErrorCode.E003, errorCodeOf(input(ownerCode = "")))
    }

    // T-05
    @Test
    fun `到期日期_不晚于存入日期_返回E004`() {
        assertEquals(
            ErrorCode.E004,
            errorCodeOf(input(depositDate = LocalDate.parse("2026-03-01"), maturityDate = LocalDate.parse("2026-02-28"))),
        )
        assertEquals(
            ErrorCode.E004,
            errorCodeOf(input(depositDate = LocalDate.parse("2026-03-01"), maturityDate = LocalDate.parse("2026-03-01"))),
        )
        assertEquals(
            LocalDate.parse("2026-03-02"),
            CertificateValidator.validate(
                input(depositDate = LocalDate.parse("2026-03-01"), maturityDate = LocalDate.parse("2026-03-02"))
            ).maturityDate,
        )
    }

    // 反例：日期缺失
    @Test
    fun `日期缺失_返回E004`() {
        assertEquals(ErrorCode.E004, errorCodeOf(input(depositDate = null)))
        assertEquals(ErrorCode.E004, errorCodeOf(input(maturityDate = null)))
    }

    @Test
    fun `银行与户主_去首尾空格`() {
        val validated = CertificateValidator.validate(
            input(bankName = "  农业银行 ", ownerCode = " 老张 ")
        )
        assertEquals("农业银行", validated.bankName)
        assertEquals("老张", validated.ownerCode)
    }

    // T-76
    @Test
    fun `存储年限_非整数或越界_返回E017`() {
        assertEquals(ErrorCode.E017, errorCodeOf(input(termYears = "三年")))
        assertEquals(ErrorCode.E017, errorCodeOf(input(termYears = "3.5")))
        assertEquals(ErrorCode.E017, errorCodeOf(input(termYears = "0")))
        assertEquals(ErrorCode.E017, errorCodeOf(input(termYears = "-1")))
        assertEquals(ErrorCode.E017, errorCodeOf(input(termYears = "51")))
    }

    // T-76 边界
    @Test
    fun `存储年限_边界_1与50成功`() {
        assertEquals(1, CertificateValidator.validate(input(termYears = "1")).termYears)
        assertEquals(50, CertificateValidator.validate(input(termYears = "50")).termYears)
    }

    // T-77
    @Test
    fun `存储年限_为空_按日期反算`() {
        val validated = CertificateValidator.validate(
            input(
                depositDate = LocalDate.parse("2025-11-28"),
                maturityDate = LocalDate.parse("2028-11-28"),
            )
        )
        assertEquals(3, validated.termYears)
    }

    // T-77：用户填写的年限优先，不反向覆盖到期日期
    @Test
    fun `存储年限_已填_原样保留_不校验与日期一致`() {
        val validated = CertificateValidator.validate(
            input(
                depositDate = LocalDate.parse("2025-11-28"),
                maturityDate = LocalDate.parse("2027-11-28"),
                termYears = "3",
            )
        )
        assertEquals(3, validated.termYears)
        assertEquals(LocalDate.parse("2027-11-28"), validated.maturityDate)
    }

    // 自动转存：必须能确定存储年限
    @Test
    fun `自动转存_不足一年且无年限_返回E017`() {
        assertEquals(
            ErrorCode.E017,
            errorCodeOf(
                input(
                    depositDate = LocalDate.parse("2026-03-01"),
                    maturityDate = LocalDate.parse("2026-09-01"),
                    autoRenew = true,
                )
            ),
        )
    }

    @Test
    fun `自动转存_年限可反算_通过并保留标记`() {
        val validated = CertificateValidator.validate(
            input(
                depositDate = LocalDate.parse("2025-11-28"),
                maturityDate = LocalDate.parse("2028-11-28"),
                autoRenew = true,
            )
        )
        assertEquals(3, validated.termYears)
        assertEquals(true, validated.autoRenew)
    }
}
