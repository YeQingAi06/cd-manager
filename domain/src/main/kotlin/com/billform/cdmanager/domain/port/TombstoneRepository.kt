package com.billform.cdmanager.domain.port

import com.billform.cdmanager.domain.model.SyncTombstone
import java.time.Instant
import kotlinx.coroutines.flow.Flow

/**
 * 删除墓碑仓储端口。
 *
 * 删除存单时必须写入墓碑（R27），否则删除会被云端的旧数据复活。
 */
interface TombstoneRepository {

    fun observeAll(): Flow<List<SyncTombstone>>

    suspend fun getAll(): List<SyncTombstone>

    suspend fun insert(tombstone: SyncTombstone)

    /** 清除指定 id 的墓碑（例如该存单被重新导入）。 */
    suspend fun deleteByCertificateId(certificateId: String)

    /** 清理并返回被清理数量：用于墓碑保留策略（R29）。 */
    suspend fun purgeBefore(instant: Instant): Int
}
