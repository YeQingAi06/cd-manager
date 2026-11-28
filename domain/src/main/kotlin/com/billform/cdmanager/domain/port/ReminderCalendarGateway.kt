package com.billform.cdmanager.domain.port

import com.billform.cdmanager.domain.model.CalendarOption

/**
 * 提醒日历管理端口（R33 / R34）。
 *
 * 实现见 :data 的 AndroidReminderCalendarGateway。
 */
interface ReminderCalendarGateway {

    /** 列出设备上可写的日历；无日历权限或无可用日历时返回空列表。 */
    suspend fun listWritableCalendars(): List<CalendarOption>

    /** 当前选定的日历 ID；`null` 表示自动选择第一个可写日历。 */
    suspend fun selectedCalendarId(): Long?

    /** 选定提醒写入的日历；传 `null` 恢复自动选择。 */
    suspend fun selectCalendar(calendarId: Long?)

    /**
     * 删除标题属于本应用提醒、但本地已无对应存单的残留日历事件。
     * @return 实际删除的事件条数
     */
    suspend fun cleanupOrphanEvents(): Int
}
