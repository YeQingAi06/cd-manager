package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.ReleaseArtifact
import com.billform.cdmanager.domain.port.AppUpdateRemoteStore
import com.billform.cdmanager.domain.port.SyncCredentialsStore
import java.io.File

/**
 * UC-14 下载安装包（R44 / R45）。
 *
 * 落盘位置由调用方决定（应用外部私有目录）；下载完成后由界面经 `FileProvider` 拉起系统安装。
 */
class DownloadReleaseUseCase(
    private val credentialStore: SyncCredentialsStore,
    private val updateStore: AppUpdateRemoteStore,
) {
    suspend operator fun invoke(
        artifact: ReleaseArtifact,
        targetFile: File,
        onProgress: (Int) -> Unit,
    ) {
        val credentials = credentialStore.current() ?: throw DomainException(ErrorCode.E011)
        updateStore.downloadRelease(credentials, artifact, targetFile, onProgress)
    }
}
