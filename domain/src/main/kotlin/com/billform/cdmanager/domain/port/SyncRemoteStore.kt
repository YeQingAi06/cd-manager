package com.billform.cdmanager.domain.port

import com.billform.cdmanager.domain.model.WebDavCredentials

/**
 * 云端同步文档读写端口。实现见 :data 的 WebDavSyncRemoteStore。
 *
 * 远端路径由实现固定（`cdmanager/sync.json`），不在本端口暴露。
 */
interface SyncRemoteStore {

    /** 下载同步文档；远端不存在时返回 null。 */
    suspend fun download(credentials: WebDavCredentials): String?

    /** 覆盖写入同步文档，必要时创建目录。 */
    suspend fun upload(credentials: WebDavCredentials, document: String)
}
