package com.billform.cdmanager.domain.port

import com.billform.cdmanager.domain.model.SyncCredentialsSummary
import com.billform.cdmanager.domain.model.WebDavCredentials
import kotlinx.coroutines.flow.Flow

/**
 * 云同步凭据存储端口。实现见 :data 的 KeystoreSyncCredentialsStore。
 *
 * 应用密码加密落盘；[observeSummary] 不得暴露明文密码。
 */
interface SyncCredentialsStore {

    /** 读取完整凭据（含密码）供同步执行使用；未配置时返回 null。 */
    suspend fun current(): WebDavCredentials?

    /** 供界面展示的摘要（不含密码）。 */
    fun observeSummary(): Flow<SyncCredentialsSummary>

    suspend fun save(credentials: WebDavCredentials)

    suspend fun clear()
}
