package com.billform.cdmanager.domain.testdoubles

import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.SyncSnapshot
import com.billform.cdmanager.domain.model.WebDavCredentials
import com.billform.cdmanager.domain.port.SyncDocumentCodec
import com.billform.cdmanager.domain.port.SyncRemoteStore

/** 内存云端替身：用文本槽位模拟远端文件。 */
class FakeSyncRemoteStore(
    initialDocument: String? = null,
    /** 非空时 download 抛出对应错误。 */
    private val downloadError: ErrorCode? = null,
) : SyncRemoteStore {

    var stored: String? = initialDocument
        private set

    var uploadCount: Int = 0
        private set

    override suspend fun download(credentials: WebDavCredentials): String? {
        downloadError?.let { throw DomainException(it) }
        return stored
    }

    override suspend fun upload(credentials: WebDavCredentials, document: String) {
        stored = document
        uploadCount++
    }
}

/**
 * 内存编解码替身：`encode` 产出可被 `decode` 还原的文档标记，模拟真实编解码的往返性。
 * 真实 JSON 编解码由 :data 的 JsonSyncDocumentCodec 承担。
 */
class FakeSyncDocumentCodec(
    private val decodeError: ErrorCode? = null,
) : SyncDocumentCodec {

    var lastEncoded: SyncSnapshot? = null
        private set

    override suspend fun encode(snapshot: SyncSnapshot): String {
        lastEncoded = snapshot
        val document = "doc:${snapshot.certificates.size}:${snapshot.tombstones.size}:" +
            "${snapshot.hashCode()}"
        snapshots[document] = snapshot
        return document
    }

    override suspend fun decode(document: String): SyncSnapshot {
        decodeError?.let { throw DomainException(it) }
        return snapshots[document] ?: SyncSnapshot()
    }

    /** 登记「文档文本 → 快照」的映射，供 decode 使用。 */
    fun register(document: String, snapshot: SyncSnapshot) {
        snapshots[document] = snapshot
    }

    private val snapshots = mutableMapOf<String, SyncSnapshot>()
}
