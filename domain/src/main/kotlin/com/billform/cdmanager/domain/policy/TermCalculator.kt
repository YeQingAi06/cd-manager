package com.billform.cdmanager.domain.policy

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 存储年限与到期日期的互算（R36 / R37）。
 *
 * - 由「存入日期 + 年限」得到期日：**同月同日**，闰日归一到 2 月 28 日（`plusYears` 语义）；
 * - 由「存入日期 + 到期日期」得年限：**完整整年数**，不足一年向下取整。
 */
object TermCalculator {

    const val MIN_YEARS = 1
    const val MAX_YEARS = 50

    /** 存入日期 + 年限 → 到期日期。 */
    fun maturityOf(depositDate: LocalDate, termYears: Int): LocalDate =
        depositDate.plusYears(termYears.toLong())

    /** 两个日期之间的完整整年数（向下取整），可能为 0。 */
    fun yearsBetween(depositDate: LocalDate, maturityDate: LocalDate): Int =
        ChronoUnit.YEARS.between(depositDate, maturityDate).toInt()

    /**
     * 反算可落库的年限：不足 1 年或超出上限时返回 null（界面显示「—」）。
     */
    fun derivedYearsOrNull(depositDate: LocalDate, maturityDate: LocalDate): Int? =
        yearsBetween(depositDate, maturityDate).takeIf { it in MIN_YEARS..MAX_YEARS }
}
