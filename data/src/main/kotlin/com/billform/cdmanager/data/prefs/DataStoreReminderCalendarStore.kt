package com.billform.cdmanager.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.reminderCalendarDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "reminder_calendar")

/**
 * 提醒日历选择的本机持久化（R33 / ADR-013）。
 *
 * 日历 ID 因设备而异，故不进入同步文档。
 */
class DataStoreReminderCalendarStore(private val context: Context) {

    /** 选定的日历 ID；`null` 表示自动选择第一个可写日历。 */
    suspend fun selectedCalendarId(): Long? =
        context.reminderCalendarDataStore.data.first()[KEY_SELECTED_CALENDAR]

    suspend fun saveSelectedCalendarId(calendarId: Long?) {
        context.reminderCalendarDataStore.edit { preferences ->
            if (calendarId == null) {
                preferences.remove(KEY_SELECTED_CALENDAR)
            } else {
                preferences[KEY_SELECTED_CALENDAR] = calendarId
            }
        }
    }

    private companion object {
        val KEY_SELECTED_CALENDAR = longPreferencesKey("selected_calendar_id")
    }
}
