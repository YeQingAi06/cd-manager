package com.billform.cdmanager.domain.policy

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 提醒排程动作，见 docs/03-规格契约.md §4.2。
 */
sealed interface ReminderAction {
    /** 未到触发点：安排定时提醒（日历事件 + 精确闹钟）。 */
    data class Schedule(val triggerAt: Instant) : ReminderAction

    /** 已进入提醒窗口：立即补发一条本地通知，不写日历事件。 */
    data object NotifyNow : ReminderAction

    /** 已到期：不排程。 */
    data object None : ReminderAction
}

/**
 * 提醒时间策略，见 docs/03-规格契约.md §4.1 / §4.2。
 *
 * `triggerAt = 到期日期前 3 天的 08:00`（设备本地时区）。
 */
object ReminderPolicy {

    private const val REMIND_DAYS_BEFORE = 3L
    private const val REMIND_HOUR = 8

    /** 提醒触发时刻：到期日前三天 08:00。 */
    fun triggerAt(maturityDate: LocalDate, zone: ZoneId): ZonedDateTime =
        maturityDate.minusDays(REMIND_DAYS_BEFORE)
            .atTime(REMIND_HOUR, 0)
            .atZone(zone)

    /** 到期时刻：到期日 00:00。 */
    fun expireAt(maturityDate: LocalDate, zone: ZoneId): ZonedDateTime =
        maturityDate.atStartOfDay(zone)

    /**
     * 日历事件时刻（R32）。
     *
     * - 未到提醒时刻 → 与闹钟同一时刻 [triggerAt]；
     * - 提醒时刻已过但尚未到期 → 到期日 08:00（兜底，保证日历通道与通知通道并行）；
     * - 已到期 → 不写日历事件。
     */
    fun calendarEventAt(now: Instant, maturityDate: LocalDate, zone: ZoneId): ZonedDateTime? {
        val trigger = triggerAt(maturityDate, zone)
        return when {
            now.isBefore(trigger.toInstant()) -> trigger
            now.isBefore(expireAt(maturityDate, zone).toInstant()) ->
                maturityDate.atTime(REMIND_HOUR, 0).atZone(zone)
            else -> null
        }
    }

    /** 依据当前时刻给出排程决策。 */
    fun decide(now: Instant, maturityDate: LocalDate, zone: ZoneId): ReminderAction {
        val trigger = triggerAt(maturityDate, zone).toInstant()
        val expire = expireAt(maturityDate, zone).toInstant()
        return when {
            now.isBefore(trigger) -> ReminderAction.Schedule(trigger)
            now.isBefore(expire) -> ReminderAction.NotifyNow
            else -> ReminderAction.None
        }
    }
}
