package com.billform.cdmanager.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 删除墓碑持久化实体（R27）。 */
@Entity(tableName = "sync_tombstone")
data class SyncTombstoneEntity(
    @PrimaryKey val certificateId: String,
    val deletedAt: String,
)
