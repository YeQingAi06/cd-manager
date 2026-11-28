package com.billform.cdmanager.data.repository

import com.billform.cdmanager.data.local.SyncTombstoneDao
import com.billform.cdmanager.data.local.SyncTombstoneEntity
import com.billform.cdmanager.domain.model.SyncTombstone
import com.billform.cdmanager.domain.port.TombstoneRepository
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 基于 Room 的删除墓碑仓储实现。 */
class RoomTombstoneRepository(
    private val dao: SyncTombstoneDao,
) : TombstoneRepository {

    override fun observeAll(): Flow<List<SyncTombstone>> =
        dao.observeAll().map { list -> list.map(::toDomain) }

    override suspend fun getAll(): List<SyncTombstone> = dao.getAll().map(::toDomain)

    override suspend fun insert(tombstone: SyncTombstone) {
        dao.insert(SyncTombstoneEntity(tombstone.certificateId, tombstone.deletedAt.toString()))
    }

    override suspend fun deleteByCertificateId(certificateId: String) {
        dao.deleteByCertificateId(certificateId)
    }

    override suspend fun purgeBefore(instant: Instant): Int = dao.purgeBefore(instant.toString())

    private fun toDomain(entity: SyncTombstoneEntity) =
        SyncTombstone(entity.certificateId, Instant.parse(entity.deletedAt))
}
