package com.billform.cdmanager.domain.policy

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 自动转存周期计算。
 *
 * `maturityDate` 为首次到期日（转存锚点）。第 N 次转存后的到期日为
 * `maturityDate + N × 存储年限`。到期后 30 天内仍按本轮到期日展示（可显示「已过期 N 天」），
 * 超过 30 天才进入下一轮转存。
 */
object RolloverCalculator {

    /** 到期后的宽限天数：超过该天数才视为已完成下一次转存。 */
    const val GRACE_DAYS = 30L

    /** 某一时刻对应的转存周期：已转存次数 + 本轮到期日。 */
    data class Cycle(
        val count: Int,
        val maturityDate: LocalDate,
    )

    fun cycle(
        maturityDate: LocalDate,
        termYears: Int?,
        autoRenew: Boolean,
        today: LocalDate,
    ): Cycle {
        if (!autoRenew || termYears == null || termYears < TermCalculator.MIN_YEARS) {
            return Cycle(count = 0, maturityDate = maturityDate)
        }

        var count = 0
        var current = maturityDate
        while (ChronoUnit.DAYS.between(current, today) > GRACE_DAYS) {
            count += 1
            current = maturityDate.plusYears(count.toLong() * termYears)
        }
        return Cycle(count = count, maturityDate = current)
    }
}
