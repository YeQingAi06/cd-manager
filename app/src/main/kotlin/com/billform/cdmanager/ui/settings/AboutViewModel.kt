package com.billform.cdmanager.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ReleaseArtifact
import com.billform.cdmanager.domain.model.UpdateCheckResult
import com.billform.cdmanager.domain.usecase.CheckForUpdateUseCase
import com.billform.cdmanager.domain.usecase.DownloadReleaseUseCase
import java.io.File
import kotlinx.coroutines.launch

/** 检查更新界面状态（UI-23）。 */
sealed interface UpdateUiState {
    data object Idle : UpdateUiState

    data object Checking : UpdateUiState

    data object UpToDate : UpdateUiState

    /** 发现新版本，等待用户确认是否下载。 */
    data class Available(val artifact: ReleaseArtifact) : UpdateUiState

    data class Downloading(val percent: Int) : UpdateUiState

    /** 下载完成，等待界面拉起系统安装器。 */
    data class ReadyToInstall(val file: File) : UpdateUiState
}

/**
 * 相关信息页的检查更新逻辑（UC-13 / UC-14 / UI-23）。
 *
 * 用户取消下载后不发起任何动作，仅保留 [newerVersionAvailable] 供界面在版本号后显示「有新版本」（R44）。
 */
class AboutViewModel(
    private val checkForUpdate: CheckForUpdateUseCase,
    private val downloadRelease: DownloadReleaseUseCase,
    private val downloadDir: File,
) : ViewModel() {

    var state: UpdateUiState by mutableStateOf(UpdateUiState.Idle)
        private set

    /** 已发现但用户尚未下载的新版本；用于显示「有新版本」标记。 */
    var newerVersionAvailable: ReleaseArtifact? by mutableStateOf(null)
        private set

    var message: String? by mutableStateOf(null)
        private set

    fun check() {
        if (state is UpdateUiState.Checking || state is UpdateUiState.Downloading) return
        viewModelScope.launch {
            state = UpdateUiState.Checking
            message = null
            runCatching { checkForUpdate() }
                .onSuccess { result ->
                    when (result) {
                        is UpdateCheckResult.NewerAvailable -> {
                            newerVersionAvailable = result.artifact
                            state = UpdateUiState.Available(result.artifact)
                        }

                        is UpdateCheckResult.UpToDate -> {
                            newerVersionAvailable = null
                            state = UpdateUiState.UpToDate
                            message = "当前已是最新版本"
                        }
                    }
                }
                .onFailure {
                    state = UpdateUiState.Idle
                    message = "检查更新失败：${it.domainMessage()}"
                }
        }
    }

    /** 用户在弹窗中点击「取消」：只保留「有新版本」标记（R44）。 */
    fun dismissUpdateDialog() {
        if (state is UpdateUiState.Available) {
            state = UpdateUiState.Idle
        }
    }

    fun confirmDownload() {
        val artifact = (state as? UpdateUiState.Available)?.artifact ?: return
        viewModelScope.launch {
            state = UpdateUiState.Downloading(0)
            message = null
            val target = File(downloadDir, artifact.fileName)
            runCatching {
                downloadRelease(artifact, target) { percent ->
                    state = UpdateUiState.Downloading(percent)
                }
            }
                .onSuccess { state = UpdateUiState.ReadyToInstall(target) }
                .onFailure {
                    state = UpdateUiState.Idle
                    message = "下载失败：${it.domainMessage()}"
                }
        }
    }

    /** 界面已拉起安装器后回到空闲态（保留新版本标记，便于用户再次操作）。 */
    fun onInstallLaunched() {
        state = UpdateUiState.Idle
    }

    fun onPermissionRequired() {
        state = UpdateUiState.Idle
        message = "请先允许本应用安装未知应用，返回后再次点击「下载」"
    }
}

private fun Throwable.domainMessage(): String =
    if (this is DomainException) errorCode.message else message.orEmpty()
