package com.billform.cdmanager.domain.testdoubles

import com.billform.cdmanager.domain.model.SyncTombstone
import com.billform.cdmanager.domain.port.TombstoneRepository
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** 内存墓碑仓储替身。 */
class InMemoryTombstoneRepository(
    initial: List<SyncTombstone> = emptyList(),
) : TombstoneRepository {

    private val state = MutableStateFlow(initial)

    val current: List<SyncTombstone> get() = state.value

    override fun observeAll(): Flow<List<SyncTombstone>> = state

    override suspend fun getAll(): List<SyncTombstone> = state.value

    override suspend fun insert(tombstone: SyncTombstone) {
        state.value = state.value.filterNot { it.certificateId == tombstone.certificateId } + tombstone
    }

    override suspend fun deleteByCertificateId(certificateId: String) {
        state.value = state.value.filterNot { it.certificateId == certificateId }
    }

    override suspend fun purgeBefore(instant: Instant): Int {
        val before = state.value
        state.value = before.filterNot { it.deletedAt < instant }
        return before.size - state.value.size
    }
}
