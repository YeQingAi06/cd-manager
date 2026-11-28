package com.billform.cdmanager.domain.model

import java.util.Locale

/**
 * 云端可下载的安装包（R43）。
 *
 * [downloadUrl] 由适配器按云端目录与文件名拼出。
 */
data class ReleaseArtifact(
    val fileName: String,
    val version: String,
    val sizeBytes: Long,
    val downloadUrl: String,
) {
    /** 界面展示的文件大小文案，如「11.5 MB」/「820 KB」。 */
    val sizeLabel: String
        get() {
            val kb = sizeBytes / 1024.0
            return if (kb >= 1024) {
                String.format(Locale.US, "%.1f MB", kb / 1024)
            } else {
                "${kb.toInt().coerceAtLeast(1)} KB"
            }
        }
}
