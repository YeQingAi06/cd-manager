package com.billform.cdmanager.domain.testdoubles

import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.ReleaseArtifact
import com.billform.cdmanager.domain.model.WebDavCredentials
import com.billform.cdmanager.domain.port.AppUpdateRemoteStore
import java.io.File

/**
 * 云端安装包替身：返回预置的最新安装包，并记录下载调用。
 */
class FakeAppUpdateRemoteStore(
    private var latest: ReleaseArtifact? = ReleaseArtifact(
        fileName = "cdmanager-release-9.9.9.apk",
        version = "9.9.9",
        sizeBytes = 1024L * 1024,
        downloadUrl = "https://example.com/cdmanager/apk-release/cdmanager-release-9.9.9.apk",
    ),
    /** 非空时 [fetchLatestRelease] 抛出对应错误码。 */
    private val fetchError: ErrorCode? = null,
    /** 非空时 [downloadRelease] 抛出对应错误码。 */
    private val downloadError: ErrorCode? = null,
) : AppUpdateRemoteStore {

    var fetchCount: Int = 0
        private set

    var downloadCount: Int = 0
        private set

    fun setLatest(artifact: ReleaseArtifact?) {
        latest = artifact
    }

    override suspend fun fetchLatestRelease(credentials: WebDavCredentials): ReleaseArtifact? {
        fetchCount++
        fetchError?.let { throw DomainException(it) }
        return latest
    }

    override suspend fun downloadRelease(
        credentials: WebDavCredentials,
        artifact: ReleaseArtifact,
        targetFile: File,
        onProgress: (Int) -> Unit,
    ) {
        downloadCount++
        downloadError?.let { throw DomainException(it) }
        targetFile.parentFile?.mkdirs()
        targetFile.writeBytes(ByteArray(16))
        onProgress(100)
    }
}
