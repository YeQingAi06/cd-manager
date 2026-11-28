package com.billform.cdmanager

import android.content.Context
import com.billform.cdmanager.data.DataLayer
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
import com.billform.cdmanager.domain.usecase.AddCertificateUseCase
import com.billform.cdmanager.domain.usecase.ClearSyncCredentialsUseCase
import com.billform.cdmanager.domain.usecase.CheckForUpdateUseCase
import com.billform.cdmanager.domain.usecase.DeleteCertificateUseCase
import com.billform.cdmanager.domain.usecase.DisposeExpiredCertificateUseCase
import com.billform.cdmanager.domain.usecase.DownloadReleaseUseCase
import com.billform.cdmanager.domain.usecase.ExportBackupUseCase
import com.billform.cdmanager.domain.usecase.ImportBackupUseCase
import com.billform.cdmanager.domain.usecase.ObserveCertificatesUseCase
import com.billform.cdmanager.domain.usecase.ObserveUpcomingUseCase
import com.billform.cdmanager.domain.usecase.RepairRemindersUseCase
import com.billform.cdmanager.domain.usecase.SaveSyncCredentialsUseCase
import com.billform.cdmanager.domain.usecase.SyncCertificatesUseCase
import com.billform.cdmanager.domain.usecase.UpdateCertificateUseCase

/**
 * 手动依赖装配容器（docs/02-架构边界.md ADR-005）。
 *
 * 本文件是 :app 中**唯一**允许 import `com.billform.cdmanager.data.*` 的源码，
 * 依赖规则 D3 由 ArchitectureGuardTest 兜底校验。
 * 所有依赖均以 `:domain` 端口类型持有，具体实现由 [DataLayer] 统一提供。
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    val clock: Clock = DataLayer.createClock()

    val certificateRepository: CertificateRepository = DataLayer.createCertificateRepository(appContext)

    val reminderScheduler: ReminderScheduler = DataLayer.createReminderScheduler(appContext, clock)

    val reminderCalendarGateway: ReminderCalendarGateway =
        DataLayer.createReminderCalendarGateway(appContext)

    val firstLaunchStore: FirstLaunchStore = DataLayer.createFirstLaunchStore(appContext)

    val backupService: BackupService = DataLayer.createBackupService(clock)

    val tombstoneRepository: TombstoneRepository = DataLayer.createTombstoneRepository(appContext)

    val syncCredentialsStore: SyncCredentialsStore = DataLayer.createSyncCredentialsStore(appContext)

    val syncRemoteStore: SyncRemoteStore = DataLayer.createSyncRemoteStore()

    val syncDocumentCodec: SyncDocumentCodec = DataLayer.createSyncDocumentCodec(clock)

    val appUpdateRemoteStore: AppUpdateRemoteStore = DataLayer.createAppUpdateRemoteStore()

    val addCertificate = AddCertificateUseCase(certificateRepository, reminderScheduler, clock)
    val updateCertificate = UpdateCertificateUseCase(certificateRepository, reminderScheduler, clock)
    val deleteCertificate = DeleteCertificateUseCase(
        certificateRepository,
        tombstoneRepository,
        reminderScheduler,
        clock,
    )
    val disposeExpiredCertificate = DisposeExpiredCertificateUseCase(
        certificateRepository,
        tombstoneRepository,
        reminderScheduler,
        clock,
    )
    val observeCertificates = ObserveCertificatesUseCase(certificateRepository)
    val observeUpcoming = ObserveUpcomingUseCase(certificateRepository, clock)
    val exportBackup = ExportBackupUseCase(certificateRepository, backupService)
    val importBackup = ImportBackupUseCase(
        certificateRepository,
        backupService,
        tombstoneRepository,
        reminderScheduler,
        clock,
    )

    val saveSyncCredentials = SaveSyncCredentialsUseCase(syncCredentialsStore)
    val clearSyncCredentials = ClearSyncCredentialsUseCase(syncCredentialsStore)
    val checkForUpdate = CheckForUpdateUseCase(
        credentialStore = syncCredentialsStore,
        updateStore = appUpdateRemoteStore,
        currentVersion = BuildConfig.VERSION_NAME,
    )
    val downloadRelease = DownloadReleaseUseCase(
        credentialStore = syncCredentialsStore,
        updateStore = appUpdateRemoteStore,
    )
    val repairReminders = RepairRemindersUseCase(
        repository = certificateRepository,
        scheduler = reminderScheduler,
        calendarGateway = reminderCalendarGateway,
        clock = clock,
    )
    val syncCertificates = SyncCertificatesUseCase(
        credentialStore = syncCredentialsStore,
        remoteStore = syncRemoteStore,
        codec = syncDocumentCodec,
        certificateRepository = certificateRepository,
        tombstoneRepository = tombstoneRepository,
        clock = clock,
        scheduler = reminderScheduler,
    )
}
