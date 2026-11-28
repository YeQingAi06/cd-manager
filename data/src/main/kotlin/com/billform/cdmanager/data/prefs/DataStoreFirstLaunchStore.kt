package com.billform.cdmanager.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.billform.cdmanager.domain.port.FirstLaunchStore
import kotlinx.coroutines.flow.first

private val Context.firstLaunchDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "first_launch")

/**
 * 首次启动引导标记的本机持久化（R47）。
 *
 * 与同步文档、提醒日历均无关，仅记录「是否已询问过使用说明」。
 */
class DataStoreFirstLaunchStore(private val context: Context) : FirstLaunchStore {

    override suspend fun isGuidePrompted(): Boolean =
        context.firstLaunchDataStore.data.first()[KEY_GUIDE_PROMPTED] ?: false

    override suspend fun markGuidePrompted() {
        context.firstLaunchDataStore.edit { preferences ->
            preferences[KEY_GUIDE_PROMPTED] = true
        }
    }

    private companion object {
        val KEY_GUIDE_PROMPTED = booleanPreferencesKey("guide_prompted")
    }
}
