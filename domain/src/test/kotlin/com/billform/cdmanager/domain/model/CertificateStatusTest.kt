package com.billform.cdmanager.domain.model

import com.billform.cdmanager.domain.testdoubles.Certificates
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 覆盖 T-13、T-37，契约见 docs/01-统一语言.md §2 与 docs/03-规格契约.md §1 派生字段。
 */
class CertificateStatusTest {

    private val today = LocalDate.parse("2026-09-01")

    // T-13
    @Test
    fun `状态由日期推导_三态正确`() {
        val active = Certificates.certificate(maturityDate = "2026-09-02")
        val pending = Certificates.certificate(maturityDate = "2026-09-01")
        val expired = Certificates.certificate(
            maturityDate = "2026-09-01",
            disposalDecision = DisposalDecision.RETAIN,
        )

        assertEquals(CertificateStatus.ACTIVE, active.status(today))
        assertEquals(CertificateStatus.PENDING_DISPOSAL, pending.status(today))
        assertEquals(CertificateStatus.EXPIRED, expired.status(today))
    }

    @Test
    fun `状态文案_与枚举一致`() {
        assertEquals("有效", Certificates.certificate(maturityDate = "2026-09-02").statusLabel(today))
        assertEquals("待处置", Certificates.certificate(maturityDate = "2026-09-01").statusLabel(today))
        assertEquals(
            "已过期",
            Certificates.certificate(maturityDate = "2026-09-01", disposalDecision = DisposalDecision.RETAIN)
                .statusLabel(today),
        )
    }

    // T-37
    @Test
    fun `剩余天数展示规则_三段`() {
        assertEquals("剩 10 天到期", Certificates.certificate(maturityDate = "2026-09-11").daysToMaturityLabel(today))
        assertEquals("今日到期", Certificates.certificate(maturityDate = "2026-09-01").daysToMaturityLabel(today))
        assertEquals("已过期 3 天", Certificates.certificate(maturityDate = "2026-08-29").daysToMaturityLabel(today))
    }

    // T-81
    @Test
    fun `紧迫度_三分支边界`() {
        // 剩余 4 天：普通
        assertEquals(
            Urgency.NORMAL,
            Certificates.certificate(maturityDate = "2026-09-05").urgency(today),
        )
        // 剩余 3 天、1 天：快到期
        assertEquals(
            Urgency.NEARING,
            Certificates.certificate(maturityDate = "2026-09-04").urgency(today),
        )
        assertEquals(
            Urgency.NEARING,
            Certificates.certificate(maturityDate = "2026-09-02").urgency(today),
        )
        // 今日到期与已过期：已到期
        assertEquals(
            Urgency.EXPIRED,
            Certificates.certificate(maturityDate = "2026-09-01").urgency(today),
        )
        assertEquals(
            Urgency.EXPIRED,
            Certificates.certificate(maturityDate = "2026-08-31").urgency(today),
        )
    }

    // T-81：已保留的过期存单同样按已到期强调
    @Test
    fun `紧迫度_已保留过期存单_仍为已到期`() {
        assertEquals(
            Urgency.EXPIRED,
            Certificates.certificate(
                maturityDate = "2026-08-01",
                disposalDecision = DisposalDecision.RETAIN,
            ).urgency(today),
        )
    }

    // 自动转存：2020-10-01 存入、3 年、自动转存
    private val autoRenewCertificate = Certificates.certificate(
        depositDate = "2020-10-01",
        termYears = 3,
        maturityDate = "2023-10-01",
        autoRenew = true,
    )

    @Test
    fun `自动转存_到期前一天_显示已转存一次`() {
        val day = LocalDate.parse("2026-09-30")
        assertEquals(1, autoRenewCertificate.rolloverCount(day))
        assertEquals("已转存 1 次", autoRenewCertificate.rolloverCountLabel(day))
        assertEquals(LocalDate.parse("2026-10-01"), autoRenewCertificate.effectiveMaturityDate(day))
        assertEquals("剩 1 天到期", autoRenewCertificate.daysToMaturityLabel(day))
    }

    @Test
    fun `自动转存_逾期三十天内_仍显示过期天数`() {
        val day = LocalDate.parse("2026-10-02")
        assertEquals(1, autoRenewCertificate.rolloverCount(day))
        assertEquals("已转存 1 次", autoRenewCertificate.rolloverCountLabel(day))
        assertEquals("已过期 1 天", autoRenewCertificate.daysToMaturityLabel(day))
        assertEquals(CertificateStatus.ACTIVE, autoRenewCertificate.status(day))
    }

    @Test
    fun `自动转存_逾期超过三十天_进入下一周期按年月日显示`() {
        val day = LocalDate.parse("2026-11-01")
        assertEquals(2, autoRenewCertificate.rolloverCount(day))
        assertEquals("已转存 2 次", autoRenewCertificate.rolloverCountLabel(day))
        assertEquals(LocalDate.parse("2029-10-01"), autoRenewCertificate.effectiveMaturityDate(day))
        assertEquals("剩 2 年 334 天到期", autoRenewCertificate.daysToMaturityLabel(day))
        assertEquals(CertificateStatus.ACTIVE, autoRenewCertificate.status(day))
    }

    @Test
    fun `非自动转存_转存次数为零`() {
        val plain = Certificates.certificate(depositDate = "2020-10-01", termYears = 3, maturityDate = "2023-10-01")
        assertEquals(0, plain.rolloverCount(LocalDate.parse("2026-11-01")))
        assertEquals("—", plain.rolloverCountLabel(LocalDate.parse("2026-11-01")))
    }
}
