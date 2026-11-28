package com.billform.cdmanager.domain.testdoubles

import com.billform.cdmanager.domain.model.CalendarOption
import com.billform.cdmanager.domain.port.ReminderCalendarGateway

/** 记录清理次数的提醒日历替身，用于 R34 / UI-18 断言。 */
class FakeReminderCalendarGateway(
    private val calendars: List<CalendarOption> = emptyList(),
    private var selected: Long? = null,
    private val orphanCount: Int = 0,
) : ReminderCalendarGateway {

    var cleanupCalls: Int = 0
        private set

    override suspend fun listWritableCalendars(): List<CalendarOption> = calendars

    override suspend fun selectedCalendarId(): Long? = selected

    override suspend fun selectCalendar(calendarId: Long?) {
        selected = calendarId
    }

    override suspend fun cleanupOrphanEvents(): Int {
        cleanupCalls++
        return orphanCount
    }
}
