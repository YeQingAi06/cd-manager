package com.billform.cdmanager.ui

import android.content.Context
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.billform.cdmanager.AppContainer
import com.billform.cdmanager.ui.bills.BillsViewModel
import com.billform.cdmanager.ui.maintain.CertificateFormViewModel
import com.billform.cdmanager.ui.maintain.CertificateListViewModel
import com.billform.cdmanager.ui.settings.AboutViewModel
import com.billform.cdmanager.ui.settings.CalendarInfoViewModel
import com.billform.cdmanager.ui.settings.SettingsViewModel
import com.billform.cdmanager.ui.startup.FirstRunGuideViewModel
import com.billform.cdmanager.ui.startup.StartupPromptViewModel
import com.billform.cdmanager.ui.startup.StartupSyncViewModel
import com.billform.cdmanager.ui.upcoming.UpcomingViewModel
import java.io.File

/** ViewModel 工厂集合：统一从 AppContainer 取依赖。 */

fun billsViewModelFactory(container: AppContainer) = viewModelFactory {
    initializer { BillsViewModel(container.observeCertificates, container.clock) }
}

fun upcomingViewModelFactory(container: AppContainer) = viewModelFactory {
    initializer { UpcomingViewModel(container.observeUpcoming, container.clock) }
}

fun certificateListViewModelFactory(container: AppContainer) = viewModelFactory {
    initializer {
        CertificateListViewModel(
            observeCertificates = container.observeCertificates,
            deleteCertificate = container.deleteCertificate,
            clock = container.clock,
        )
    }
}

fun certificateFormViewModelFactory(container: AppContainer, certificateId: String?) = viewModelFactory {
    initializer {
        CertificateFormViewModel(
            certificateId = certificateId,
            repository = container.certificateRepository,
            addCertificate = container.addCertificate,
            updateCertificate = container.updateCertificate,
        )
    }
}

fun settingsViewModelFactory(container: AppContainer) = viewModelFactory {
    initializer {
        SettingsViewModel(
            exportBackup = container.exportBackup,
            importBackup = container.importBackup,
            credentialStore = container.syncCredentialsStore,
            saveSyncCredentials = container.saveSyncCredentials,
            clearSyncCredentials = container.clearSyncCredentials,
            syncCertificates = container.syncCertificates,
        )
    }
}

/** 日历信息子页（UI-27）：提醒日历选择与残留提醒清理。 */
fun calendarInfoViewModelFactory(container: AppContainer) = viewModelFactory {
    initializer {
        CalendarInfoViewModel(
            gateway = container.reminderCalendarGateway,
            repairReminders = container.repairReminders,
        )
    }
}

fun startupSyncViewModelFactory(container: AppContainer) = viewModelFactory {
    initializer { StartupSyncViewModel(container.syncCertificates) }
}

fun startupPromptViewModelFactory(container: AppContainer) = viewModelFactory {
    initializer {
        StartupPromptViewModel(
            observeCertificates = container.observeCertificates,
            disposeExpiredCertificate = container.disposeExpiredCertificate,
            clock = container.clock,
        )
    }
}

/** 相关信息页：下载目录取应用外部私有目录（ADR-014）。 */
fun aboutViewModelFactory(container: AppContainer, context: Context) = viewModelFactory {
    initializer {
        val baseDir = context.getExternalFilesDir(null) ?: context.cacheDir
        AboutViewModel(
            checkForUpdate = container.checkForUpdate,
            downloadRelease = container.downloadRelease,
            downloadDir = File(baseDir, "update"),
        )
    }
}

/** 首次进入引导（R47）。 */
fun firstRunGuideViewModelFactory(container: AppContainer) = viewModelFactory {
    initializer { FirstRunGuideViewModel(container.firstLaunchStore) }
}
