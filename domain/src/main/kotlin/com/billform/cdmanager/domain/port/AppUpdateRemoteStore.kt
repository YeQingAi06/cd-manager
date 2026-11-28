package com.billform.cdmanager.domain.port

import com.billform.cdmanager.domain.model.ReleaseArtifact
import com.billform.cdmanager.domain.model.WebDavCredentials
import java.io.File

/**
 * 云端安装包端口（R43 / R44 / ADR-014）。
 *
 * 实现见 :data 的 WebDavUpdateRemoteStore；目录为 `<serverUrl>/cdmanager/apk-release/`。
 */
interface AppUpdateRemoteStore {

    /**
     * 列出云端安装包目录，返回**版本号最高**的安装包。
     *
     * 只读取文件名与大小，不下载文件体；目录不存在或没有可解析版本号的 apk 时返回 null。
     */
    suspend fun fetchLatestRelease(credentials: WebDavCredentials): ReleaseArtifact?

    /**
     * 下载安装包到 [targetFile]（覆盖写）。
     *
     * @param onProgress 下载进度 0..100（可能在工作线程回调）
     */
    suspend fun downloadRelease(
        credentials: WebDavCredentials,
        artifact: ReleaseArtifact,
        targetFile: File,
        onProgress: (Int) -> Unit,
    )
}
