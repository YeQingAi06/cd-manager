package com.billform.cdmanager.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.SyncCounts
import com.billform.cdmanager.domain.model.SyncCredentialsSummary
import com.billform.cdmanager.domain.port.SyncCredentialsStore
import com.billform.cdmanager.domain.usecase.ClearSyncCredentialsUseCase
import com.billform.cdmanager.domain.usecase.ExportBackupUseCase
import com.billform.cdmanager.domain.usecase.ImportBackupUseCase
import com.billform.cdmanager.domain.usecase.SaveSyncCredentialsUseCase
import com.billform.cdmanager.domain.usecase.SyncCertificatesUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 设置页（UC-07 / UC-08 / UC-11 / UC-12 / UI-11 / UI-17）。 */
class SettingsViewModel(
    private val exportBackup: ExportBackupUseCase,
    private val importBackup: ImportBackupUseCase,
    credentialStore: SyncCredentialsStore,
    private val saveSyncCredentials: SaveSyncCredentialsUseCase,
    private val clearSyncCredentials: ClearSyncCredentialsUseCase,
    private val syncCertificates: SyncCertificatesUseCase,
) : ViewModel() {

    val credentials: StateFlow<SyncCredentialsSummary> = credentialStore.observeSummary()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SyncCredentialsSummary.NOT_CONFIGURED,
        )

    var message: String? by mutableStateOf(null)
        private set

    var syncing: Boolean by mutableStateOf(false)
        private set

    var syncMessage: String? by mutableStateOf(null)
        private set

    fun exportJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { exportBackup() }
                .onSuccess(onReady)
                .onFailure { message = "导出失败：${it.message}" }
        }
    }

    fun importJson(json: String) {
        viewModelScope.launch {
            runCatching { importBackup(json) }
                .onSuccess { result -> message = "导入完成：新增 ${result.imported} 条，跳过 ${result.skipped} 条" }
                .onFailure { message = "导入失败：${it.domainMessage()}" }
        }
    }

    fun clearMessage() {
        message = null
    }

    // ---- 云同步（UC-11 / UC-12） ----

    fun saveCredentials(serverUrl: String, username: String, appPassword: String) {
        viewModelScope.launch {
            runCatching { saveSyncCredentials(serverUrl, username, appPassword) }
                .onSuccess { syncMessage = "云同步配置已保存" }
                .onFailure { syncMessage = it.domainMessage() }
        }
    }

    fun clearCredentials() {
        viewModelScope.launch {
            runCatching { clearSyncCredentials() }
                .onSuccess { syncMessage = "已清除云同步配置" }
        }
    }

    fun syncNow() {
        if (syncing) return
        viewModelScope.launch {
            syncing = true
            syncMessage = null
            runCatching { syncCertificates() }
                .onSuccess { result ->
                    syncMessage = if (!result.hasChanges) {
                        "已是最新，无需同步"
                    } else {
                        "同步完成\n本地：${result.local.describe()}\n云端：${result.cloud.describe()}"
                    }
                }
                .onFailure { syncMessage = "同步失败：${it.domainMessage()}" }
            syncing = false
        }
    }

    fun clearSyncMessage() {
        syncMessage = null
    }
}

private fun Throwable.domainMessage(): String =
    if (this is DomainException) errorCode.message else message.orEmpty()

/** 同步计数文案（UI-17 / R40）。 */
private fun SyncCounts.describe(): String = "新增 $added，更新 $updated，删除 $removed"
