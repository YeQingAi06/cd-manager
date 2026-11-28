package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.WebDavCredentials
import com.billform.cdmanager.domain.port.SyncCredentialsStore

/** UC-12 保存云同步凭据。字段非法返回 `E016`。 */
class SaveSyncCredentialsUseCase(
    private val credentialStore: SyncCredentialsStore,
) {
    suspend operator fun invoke(serverUrl: String, username: String, appPassword: String) {
        val url = serverUrl.trim()
        val account = username.trim()
        val password = appPassword.trim()

        if (url.isEmpty() || account.isEmpty() || password.isEmpty()) {
            throw DomainException(ErrorCode.E016)
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            throw DomainException(ErrorCode.E016)
        }

        credentialStore.save(
            WebDavCredentials(serverUrl = url, username = account, appPassword = password)
        )
    }
}

/** UC-12 清除云同步凭据；本地数据不受影响。 */
class ClearSyncCredentialsUseCase(
    private val credentialStore: SyncCredentialsStore,
) {
    suspend operator fun invoke() {
        credentialStore.clear()
    }
}
