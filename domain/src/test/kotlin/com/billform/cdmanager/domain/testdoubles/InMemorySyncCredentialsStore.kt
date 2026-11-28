package com.billform.cdmanager.domain.testdoubles

import com.billform.cdmanager.domain.model.SyncCredentialsSummary
import com.billform.cdmanager.domain.model.WebDavCredentials
import com.billform.cdmanager.domain.port.SyncCredentialsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** 内存凭据存储替身。 */
class InMemorySyncCredentialsStore(
    initial: WebDavCredentials? = null,
) : SyncCredentialsStore {

    private val state = MutableStateFlow(initial)

    override suspend fun current(): WebDavCredentials? = state.value

    override fun observeSummary(): Flow<SyncCredentialsSummary> =
        MutableStateFlow(
            state.value?.let {
                SyncCredentialsSummary(
                    configured = true,
                    serverUrl = it.serverUrl,
                    username = it.username,
                )
            } ?: SyncCredentialsSummary.NOT_CONFIGURED
        )

    override suspend fun save(credentials: WebDavCredentials) {
        state.value = credentials
    }

    override suspend fun clear() {
        state.value = null
    }
}
