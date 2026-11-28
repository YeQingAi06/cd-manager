package com.billform.cdmanager.data.reminder

import android.content.Context
import com.billform.cdmanager.data.local.CertificateDao
import com.billform.cdmanager.data.prefs.DataStoreReminderCalendarStore
import com.billform.cdmanager.domain.model.CalendarOption
import com.billform.cdmanager.domain.port.ReminderCalendarGateway

/**
 * 提醒日历管理实现（R33 / R34）。CalendarContract 细节封在 [CalendarEventAdapter] 内。
 */
class AndroidReminderCalendarGateway(
    context: Context,
    private val dao: CertificateDao,
    private val store: DataStoreReminderCalendarStore,
) : ReminderCalendarGateway {

    private val adapter = CalendarEventAdapter(context)

    override suspend fun listWritableCalendars(): List<CalendarOption> = adapter.writableCalendars()

    override suspend fun selectedCalendarId(): Long? = store.selectedCalendarId()

    override suspend fun selectCalendar(calendarId: Long?) = store.saveSelectedCalendarId(calendarId)

    override suspend fun cleanupOrphanEvents(): Int {
        val usedEventIds = dao.getAll()
            .mapNotNull { it.calendarEventId }
            .toSet()
        return adapter.deleteOrphanEvents(usedEventIds)
    }
}
