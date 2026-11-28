package com.billform.cdmanager.domain.model

/**
 * WebDAV 凭据。`appPassword` 为第三方应用专用密码，非账号登录密码。
 *
 * 应用不自建账号体系；凭据仅保存在本机，不参与云同步（R21）。
 */
data class WebDavCredentials(
    val serverUrl: String,
    val username: String,
    val appPassword: String,
)

/** 供界面展示的凭据摘要，**不含密码**。 */
data class SyncCredentialsSummary(
    val configured: Boolean,
    val serverUrl: String = "",
    val username: String = "",
) {
    companion object {
        val NOT_CONFIGURED = SyncCredentialsSummary(configured = false)
    }
}
