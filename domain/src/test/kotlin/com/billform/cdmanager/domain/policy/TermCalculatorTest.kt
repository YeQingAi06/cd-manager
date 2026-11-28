package com.billform.cdmanager.domain.policy

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 覆盖 T-74、T-75，契约见 docs/03-规格契约.md §1.1（R36 / R37）。
 */
class TermCalculatorTest {

    // T-74
    @Test
    fun `按年限算到期日_同月同日`() {
        assertEquals(
            LocalDate.parse("2028-11-28"),
            TermCalculator.maturityOf(LocalDate.parse("2025-11-28"), 3),
        )
        assertEquals(
            LocalDate.parse("2026-11-28"),
            TermCalculator.maturityOf(LocalDate.parse("2025-11-28"), 1),
        )
    }

    // T-74 边界：闰日归一到 2 月 28 日
    @Test
    fun `按年限算到期日_闰日_归一到二月末`() {
        assertEquals(
            LocalDate.parse("2025-02-28"),
            TermCalculator.maturityOf(LocalDate.parse("2024-02-29"), 1),
        )
    }

    // T-75
    @Test
    fun `由日期反算整年数_向下取整`() {
        assertEquals(3, TermCalculator.yearsBetween(LocalDate.parse("2025-11-28"), LocalDate.parse("2028-11-28")))
        assertEquals(2, TermCalculator.yearsBetween(LocalDate.parse("2025-11-28"), LocalDate.parse("2028-11-27")))
        assertEquals(0, TermCalculator.yearsBetween(LocalDate.parse("2026-03-01"), LocalDate.parse("2026-09-01")))
    }

    // T-75：不足一年或超出上限 → null（界面显示「—」）
    @Test
    fun `反算可落库年限_不足一年为null`() {
        assertNull(TermCalculator.derivedYearsOrNull(LocalDate.parse("2026-03-01"), LocalDate.parse("2026-09-01")))
        assertEquals(3, TermCalculator.derivedYearsOrNull(LocalDate.parse("2025-11-28"), LocalDate.parse("2028-11-28")))
    }
}
