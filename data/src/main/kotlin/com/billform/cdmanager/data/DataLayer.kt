package com.billform.cdmanager.data

import android.content.Context
import com.billform.cdmanager.data.backup.JsonBackupService
import com.billform.cdmanager.data.clock.SystemClock
import com.billform.cdmanager.data.local.AppDatabase
import com.billform.cdmanager.data.prefs.DataStoreFirstLaunchStore
import com.billform.cdmanager.data.prefs.DataStoreReminderCalendarStore
import com.billform.cdmanager.data.reminder.AndroidReminderCalendarGateway
import com.billform.cdmanager.data.reminder.AndroidReminderScheduler
import com.billform.cdmanager.data.repository.RoomCertificateRepository
import com.billform.cdmanager.data.repository.RoomTombstoneRepository
import com.billform.cdmanager.data.sync.JsonSyncDocumentCodec
import com.billform.cdmanager.data.sync.KeystoreSyncCredentialsStore
import com.billform.cdmanager.data.sync.WebDavSyncRemoteStore
import com.billform.cdmanager.data.update.WebDavUpdateRemoteStore
import com.billform.cdmanager.domain.port.AppUpdateRemoteStore
import com.billform.cdmanager.domain.port.BackupService
import com.billform.cdmanager.domain.port.CertificateRepository
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.port.FirstLaunchStore
import com.billform.cdmanager.domain.port.ReminderCalendarGateway
import com.billform.cdmanager.domain.port.ReminderScheduler
import com.billform.cdmanager.domain.port.SyncCredentialsStore
import com.billform.cdmanager.domain.port.SyncDocumentCodec
import com.billform.cdmanager.domain.port.SyncRemoteStore
import com.billform.cdmanager.domain.port.TombstoneRepository

/**
 * 数据层装配入口。
 *
 * 只对外暴露 `:domain` 端口类型，使 `:app` 无需感知 Room / DataStore / 序列化库，
 * 从而在保持依赖规则 D3 的同时不破坏模块封装（见 docs/02-架构边界.md §3）。
 */
object DataLayer {

    fun createClock(): Clock = SystemClock()

    fun createCertificateRepository(context: Context): CertificateRepository =
        RoomCertificateRepository(AppDatabase.get(context).certificateDao())

    fun createReminderScheduler(context: Context, clock: Clock): ReminderScheduler =
        AndroidReminderScheduler(
            context = context,
            dao = AppDatabase.get(context).certificateDao(),
            clock = clock,
            calendarStore = DataStoreReminderCalendarStore(context),
        )

    fun createReminderCalendarGateway(context: Context): ReminderCalendarGateway =
        AndroidReminderCalendarGateway(
            context = context,
            dao = AppDatabase.get(context).certificateDao(),
            store = DataStoreReminderCalendarStore(context),
        )

    fun createFirstLaunchStore(context: Context): FirstLaunchStore =
        DataStoreFirstLaunchStore(context)

    fun createBackupService(clock: Clock): BackupService = JsonBackupService(clock)

    fun createTombstoneRepository(context: Context): TombstoneRepository =
        RoomTombstoneRepository(AppDatabase.get(context).syncTombstoneDao())

    fun createSyncCredentialsStore(context: Context): SyncCredentialsStore =
        KeystoreSyncCredentialsStore(context)

    fun createSyncRemoteStore(): SyncRemoteStore = WebDavSyncRemoteStore()

    fun createSyncDocumentCodec(clock: Clock): SyncDocumentCodec = JsonSyncDocumentCodec(clock)

    fun createAppUpdateRemoteStore(): AppUpdateRemoteStore = WebDavUpdateRemoteStore()
}
