package com.billform.cdmanager.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncTombstoneDao {

    @Query("SELECT * FROM sync_tombstone")
    fun observeAll(): Flow<List<SyncTombstoneEntity>>

    @Query("SELECT * FROM sync_tombstone")
    suspend fun getAll(): List<SyncTombstoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SyncTombstoneEntity)

    @Query("DELETE FROM sync_tombstone WHERE certificateId = :certificateId")
    suspend fun deleteByCertificateId(certificateId: String)

    @Query("DELETE FROM sync_tombstone WHERE deletedAt < :instant")
    suspend fun purgeBefore(instant: String): Int
}
