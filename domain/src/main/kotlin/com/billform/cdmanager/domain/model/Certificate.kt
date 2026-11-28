package com.billform.cdmanager.domain.model

import com.billform.cdmanager.domain.policy.RolloverCalculator
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 存单聚合根。字段契约见 docs/03-规格契约.md §1。
 *
 * 注意：`calendarEventId` 属系统内部字段，由 :data 持有，不进入领域模型，
 * 提醒的取消按 [id] 经 ReminderScheduler 端口完成。
 */
data class Certificate(
    val id: String,
    val bankName: String,
    /** 已规范化的 4 位尾号 */
    val tailNumber: String,
    val ownerCode: String,
    val depositDate: LocalDate,
    /** 存储年限（整年），选填；见 R35 */
    val termYears: Int? = null,
    /**
     * 首次到期日。自动转存存单以该日期为锚点，按 [termYears] 循环推算当前周期到期日。
     */
    val maturityDate: LocalDate,
    val createdAt: Instant,
    val updatedAt: Instant,
    val disposalDecision: DisposalDecision? = null,
    /** 是否自动转存（到期后自动续存，无需人工处置）。 */
    val autoRenew: Boolean = false,
) {

    /** 当前周期：已转存次数与本轮到期日。 */
    fun rolloverCycle(today: LocalDate): RolloverCalculator.Cycle =
        RolloverCalculator.cycle(
            maturityDate = maturityDate,
            termYears = termYears,
            autoRenew = autoRenew,
            today = today,
        )

    /**
     * 当前生效的到期日：自动转存存单按转存周期推算，其余存单即 [maturityDate]。
     * 逾期 30 天内仍返回本轮到期日，超过 30 天进入下一轮。
     */
    fun effectiveMaturityDate(today: LocalDate): LocalDate = rolloverCycle(today).maturityDate

    /** 已完成的转存次数；非自动转存存单恒为 0。 */
    fun rolloverCount(today: LocalDate): Int = rolloverCycle(today).count

    /** 派生状态，见 docs/01-统一语言.md §2。自动转存存单始终有效，不进入待处置。 */
    fun status(today: LocalDate): CertificateStatus = when {
        isAutoRenewable() -> CertificateStatus.ACTIVE
        today.isBefore(maturityDate) -> CertificateStatus.ACTIVE
        disposalDecision == DisposalDecision.RETAIN -> CertificateStatus.EXPIRED
        else -> CertificateStatus.PENDING_DISPOSAL
    }

    /** 距离当前周期到期的天数，可为负（已过期，含自动转存的 30 天宽限期）。 */
    fun daysToMaturity(today: LocalDate): Long =
        ChronoUnit.DAYS.between(today, effectiveMaturityDate(today))

    /**
     * 紧迫度，见 UI-22：
     * 已到期（含今日到期）→ `EXPIRED`；距到期 1..3 天 → `NEARING`；其余 → `NORMAL`。
     */
    fun urgency(today: LocalDate): Urgency {
        val days = daysToMaturity(today)
        return when {
            days <= 0L -> Urgency.EXPIRED
            days <= Urgency.NEARING_WINDOW_DAYS -> Urgency.NEARING
            else -> Urgency.NORMAL
        }
    }

    /** 状态文案，见 docs/03-规格契约.md §1 派生字段。 */
    fun statusLabel(today: LocalDate): String = status(today).label

    /**
     * 剩余天数展示文案，见 docs/03-规格契约.md §1 派生字段。
     * `>0` →「剩 N 天到期」；`=0` →「今日到期」；`<0` →「已过期 N 天」。
     * 自动转存剩余满 1 年时改为「剩 X 年 Y 天到期」。
     */
    fun daysToMaturityLabel(today: LocalDate): String {
        val days = daysToMaturity(today)
        return when {
            days > 0 -> if (autoRenew) autoRenewRemainingLabel(today, days) else "剩 $days 天到期"
            days == 0L -> "今日到期"
            else -> "已过期 ${-days} 天"
        }
    }

    /** 存储年限展示文案（UI-20）：有值 →「N 年」；为空 →「—」。 */
    val termYearsLabel: String
        get() = termYears?.let { "$it 年" } ?: "—"

    /** 自动转存展示文案：自动转存 →「已转存 N 次」；否则 →「—」。 */
    fun rolloverCountLabel(today: LocalDate): String =
        if (autoRenew) "已转存 ${rolloverCount(today)} 次" else "—"

    /** 唯一键四要素，见 docs/03-规格契约.md §1.2。 */
    fun uniqueKey(): CertificateKey =
        CertificateKey(bankName, tailNumber, ownerCode, maturityDate)

    private fun isAutoRenewable(): Boolean =
        autoRenew && termYears != null && termYears >= 1

    private fun autoRenewRemainingLabel(today: LocalDate, days: Long): String {
        if (days < 365L) return "剩 $days 天到期"
        val maturity = effectiveMaturityDate(today)
        val years = ChronoUnit.YEARS.between(today, maturity)
        val remainingDays = ChronoUnit.DAYS.between(today.plusYears(years), maturity)
        return if (remainingDays == 0L) "剩 $years 年到期" else "剩 $years 年 $remainingDays 天到期"
    }
}

/** 唯一键：银行 + 尾号 + 户主代号 + 到期日期（四项全同）。 */
data class CertificateKey(
    val bankName: String,
    val tailNumber: String,
    val ownerCode: String,
    val maturityDate: LocalDate,
)
