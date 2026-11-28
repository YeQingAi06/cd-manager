package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.UpdateCheckResult
import com.billform.cdmanager.domain.policy.VersionComparator
import com.billform.cdmanager.domain.port.AppUpdateRemoteStore
import com.billform.cdmanager.domain.port.SyncCredentialsStore

/**
 * UC-13 检查更新（R43 / R45）。
 *
 * 只列出云端安装包文件名与大小，不下载文件体；云端版本高于本机才算有新版本。
 * 未配置凭据 → `E011`；云端目录不存在或无可用安装包 → `E018`。
 */
class CheckForUpdateUseCase(
    private val credentialStore: SyncCredentialsStore,
    private val updateStore: AppUpdateRemoteStore,
    private val currentVersion: String,
) {
    suspend operator fun invoke(): UpdateCheckResult {
        val credentials = credentialStore.current() ?: throw DomainException(ErrorCode.E011)
        val artifact = updateStore.fetchLatestRelease(credentials)
            ?: throw DomainException(ErrorCode.E018)

        val comparison = VersionComparator.compare(artifact.version, currentVersion)
        return if (comparison != null && comparison > 0) {
            UpdateCheckResult.NewerAvailable(artifact)
        } else {
            UpdateCheckResult.UpToDate(artifact)
        }
    }
}
