package com.billform.cdmanager.domain.port

import com.billform.cdmanager.domain.model.SyncSnapshot

/**
 * 云同步文档编解码端口。实现见 :data 的 JsonSyncDocumentCodec。
 *
 * 与手动备份的 `BackupService` 是两个不同文档（见 docs/02-架构边界.md ADR-008）。
 */
interface SyncDocumentCodec {

    suspend fun encode(snapshot: SyncSnapshot): String

    /**
     * @throws com.billform.cdmanager.domain.model.DomainException E014 格式不正确 / E015 版本不支持
     */
    suspend fun decode(document: String): SyncSnapshot
}
