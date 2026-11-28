package com.billform.cdmanager.data.reminder

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.billform.cdmanager.domain.model.CalendarOption
import com.billform.cdmanager.domain.model.Certificate
import java.time.ZonedDateTime

/**
 * 系统日历适配器（防腐层）：把 CalendarContract 的 ContentValues / Cursor 封在本类内。
 */
internal class CalendarEventAdapter(
    private val context: Context,
) {

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * 写入日历事件并附加 0 分钟提醒。
     *
     * @param preferredCalendarId 用户选定的日历（R33）；为 null 或不可写时退化为第一个可写日历
     * @return 事件 id；无权限、无可写日历或写入失败时返回 null（静默降级）。
     */
    fun insertEvent(
        certificate: Certificate,
        triggerAt: ZonedDateTime,
        preferredCalendarId: Long? = null,
        maturityDate: java.time.LocalDate = certificate.maturityDate,
    ): Long? {
        if (!hasPermission()) return null
        val calendarId = writableCalendarId(preferredCalendarId) ?: return null

        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.TITLE, titleOf(certificate))
            put(CalendarContract.Events.DESCRIPTION, descriptionOf(certificate, maturityDate))
            put(CalendarContract.Events.DTSTART, triggerAt.toInstant().toEpochMilli())
            put(CalendarContract.Events.DTEND, triggerAt.plusHours(1).toInstant().toEpochMilli())
            put(CalendarContract.Events.EVENT_TIMEZONE, triggerAt.zone.id)
            put(CalendarContract.Events.HAS_ALARM, 1)
            put(CalendarContract.Events.ALL_DAY, 0)
        }

        return try {
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                ?: return null
            val eventId = ContentUris.parseId(uri)
            insertReminder(eventId)
            eventId
        } catch (e: SecurityException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /** 删除日历事件及其提醒；无权限时静默降级。 */
    fun deleteEvent(eventId: Long) {
        if (!hasPermission()) return
        try {
            context.contentResolver.delete(
                CalendarContract.Reminders.CONTENT_URI,
                "${CalendarContract.Reminders.EVENT_ID} = ?",
                arrayOf(eventId.toString()),
            )
            context.contentResolver.delete(
                ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId),
                null,
                null,
            )
        } catch (e: SecurityException) {
            // 静默降级
        }
    }

    /** 设备上可写的日历列表（R33）；无权限或查询失败时返回空列表。 */
    fun writableCalendars(): List<CalendarOption> {
        if (!hasPermission()) return emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
        )
        return try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                null,
                null,
                null,
            )?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        if (cursor.getInt(3) < CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR) continue
                        add(
                            CalendarOption(
                                id = cursor.getLong(0),
                                displayName = cursor.getString(1).orEmpty(),
                                accountName = cursor.getString(2).orEmpty(),
                            )
                        )
                    }
                }
            } ?: emptyList()
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    /**
     * 删除标题属于本应用、但事件 id 不在 [usedEventIds] 中的残留事件（R34）。
     * @return 删除条数
     */
    fun deleteOrphanEvents(usedEventIds: Set<Long>): Int {
        if (!hasPermission()) return 0
        val projection = arrayOf(CalendarContract.Events._ID, CalendarContract.Events.TITLE)
        val orphanIds = mutableListOf<Long>()
        try {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                "${CalendarContract.Events.TITLE} LIKE ?",
                arrayOf("$TITLE_PREFIX%"),
                null,
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val eventId = cursor.getLong(0)
                    if (eventId !in usedEventIds) orphanIds += eventId
                }
            }
        } catch (e: SecurityException) {
            return 0
        }
        orphanIds.forEach(::deleteEvent)
        return orphanIds.size
    }

    private fun insertReminder(eventId: Long) {
        val values = ContentValues().apply {
            put(CalendarContract.Reminders.EVENT_ID, eventId)
            put(CalendarContract.Reminders.MINUTES, 0)
            put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
        }
        context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, values)
    }

    private fun writableCalendarId(preferredCalendarId: Long?): Long? {
        val calendars = writableCalendars()
        if (preferredCalendarId != null && calendars.any { it.id == preferredCalendarId }) {
            return preferredCalendarId
        }
        return calendars.firstOrNull()?.id
    }

    private fun titleOf(certificate: Certificate): String =
        "$TITLE_PREFIX${certificate.bankName} ${certificate.tailNumber}"

    private fun descriptionOf(certificate: Certificate, maturityDate: java.time.LocalDate): String =
        "户主 ${certificate.ownerCode}，到期日 $maturityDate，请提前准备"

    companion object {
        /** 本应用写入的日历事件标题前缀，用于识别与清理残留事件（R34）。 */
        const val TITLE_PREFIX = "存单到期提醒："
    }
}
