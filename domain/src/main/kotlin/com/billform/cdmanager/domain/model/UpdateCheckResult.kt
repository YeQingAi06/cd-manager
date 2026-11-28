package com.billform.cdmanager.domain.model

/** 检查更新结果（R43）。 */
sealed interface UpdateCheckResult {

    /**
     * 当前已是最新：云端没有安装包，或云端版本不高于本机。
     * @param latest 云端最新安装包；为 null 表示云端目录不存在或无可用安装包
     */
    data class UpToDate(val latest: ReleaseArtifact? = null) : UpdateCheckResult

    /** 云端存在更高版本。 */
    data class NewerAvailable(val artifact: ReleaseArtifact) : UpdateCheckResult
}
