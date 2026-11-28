package com.billform.cdmanager.domain.policy

import com.billform.cdmanager.domain.testdoubles.Certificates
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 覆盖 T-08 ~ T-12、T-39，契约见 docs/03-规格契约.md §4.1 / §4.2。
 */
class ReminderPolicyTest {

    private val zone: ZoneId = Certificates.ZONE

    private fun at(date: String, hour: Int = 0, minute: Int = 0): Instant =
        LocalDate.parse(date).atTime(hour, minute).atZone(zone).toInstant()

    // T-08
    @Test
    fun `触发时刻_为到期日前三天八点`() {
        val trigger = ReminderPolicy.triggerAt(LocalDate.parse("2026-09-01"), zone)
        assertEquals(LocalDate.parse("2026-08-29"), trigger.toLocalDate())
        assertEquals(8, trigger.hour)
        assertEquals(0, trigger.minute)
    }

    // T-09
    @Test
    fun `触发时刻_跨月与跨年`() {
        assertEquals(
            LocalDate.parse("2026-02-27"),
            ReminderPolicy.triggerAt(LocalDate.parse("2026-03-02"), zone).toLocalDate(),
        )
        assertEquals(
            LocalDate.parse("2026-12-30"),
            ReminderPolicy.triggerAt(LocalDate.parse("2027-01-02"), zone).toLocalDate(),
        )
    }

    // T-10
    @Test
    fun `未到触发点_排定时提醒`() {
        val action = ReminderPolicy.decide(
            now = at("2026-08-01", 9),
            maturityDate = LocalDate.parse("2026-09-01"),
            zone = zone,
        )
        assertTrue(action is ReminderAction.Schedule)
        assertEquals(at("2026-08-29", 8), (action as ReminderAction.Schedule).triggerAt)
    }

    // T-11
    @Test
    fun `在窗口内_立即补提醒`() {
        val action = ReminderPolicy.decide(
            now = at("2026-08-30", 9),
            maturityDate = LocalDate.parse("2026-09-01"),
            zone = zone,
        )
        assertEquals(ReminderAction.NotifyNow, action)
    }

    // T-12
    @Test
    fun `已到期_不排程`() {
        assertEquals(
            ReminderAction.None,
            ReminderPolicy.decide(at("2026-09-01"), LocalDate.parse("2026-09-01"), zone),
        )
        assertEquals(
            ReminderAction.None,
            ReminderPolicy.decide(at("2026-09-02"), LocalDate.parse("2026-09-01"), zone),
        )
    }

    // 边界：恰好在触发时刻
    @Test
    fun `恰在触发时刻_进入补提醒窗口`() {
        assertEquals(
            ReminderAction.NotifyNow,
            ReminderPolicy.decide(at("2026-08-29", 8), LocalDate.parse("2026-09-01"), zone),
        )
    }

    // T-39
    @Test
    fun `窗口内多次决策_每次均为补提醒`() {
        val maturity = LocalDate.parse("2026-09-01")
        repeat(2) {
            assertEquals(ReminderAction.NotifyNow, ReminderPolicy.decide(at("2026-08-30", 9), maturity, zone))
        }
    }

    // T-70
    @Test
    fun `日历事件时刻_未到提醒点_与触发时刻一致`() {
        val eventAt = ReminderPolicy.calendarEventAt(
            now = at("2026-08-01", 9),
            maturityDate = LocalDate.parse("2026-09-01"),
            zone = zone,
        )
        assertEquals(LocalDate.parse("2026-08-29"), eventAt!!.toLocalDate())
        assertEquals(8, eventAt.hour)
    }

    // T-70
    @Test
    fun `日历事件时刻_提醒点已过未到期_用到期日八点`() {
        val eventAt = ReminderPolicy.calendarEventAt(
            now = at("2026-08-30", 9),
            maturityDate = LocalDate.parse("2026-09-01"),
            zone = zone,
        )
        assertEquals(LocalDate.parse("2026-09-01"), eventAt!!.toLocalDate())
        assertEquals(8, eventAt.hour)
    }

    // T-70
    @Test
    fun `日历事件时刻_已到期_不写日历`() {
        assertNull(
            ReminderPolicy.calendarEventAt(
                now = at("2026-09-01"),
                maturityDate = LocalDate.parse("2026-09-01"),
                zone = zone,
            )
        )
    }
}
