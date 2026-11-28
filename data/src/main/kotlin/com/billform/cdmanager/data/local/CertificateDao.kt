package com.billform.cdmanager.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CertificateDao {

    @Query("SELECT * FROM certificate")
    fun observeAll(): Flow<List<CertificateEntity>>

    @Query("SELECT * FROM certificate")
    suspend fun getAll(): List<CertificateEntity>

    @Query("SELECT * FROM certificate WHERE id = :id")
    suspend fun findById(id: String): CertificateEntity?

    /**
     * 唯一键冲突查询（银行 + 尾号 + 户主 + 到期日）。
     * `excludeId` 为 null 时不做排除（新增场景）。
     */
    @Query(
        """
        SELECT * FROM certificate
        WHERE (:excludeId IS NULL OR id != :excludeId)
          AND bankName = :bankName
          AND tailNumber = :tailNumber
          AND ownerCode = :ownerCode
          AND maturityDate = :maturityDate
        LIMIT 1
        """
    )
    suspend fun findDuplicate(
        bankName: String,
        tailNumber: String,
        ownerCode: String,
        maturityDate: String,
        excludeId: String?,
    ): CertificateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CertificateEntity)

    @Update
    suspend fun update(entity: CertificateEntity)

    @Query("DELETE FROM certificate WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE certificate SET calendarEventId = :eventId WHERE id = :id")
    suspend fun updateCalendarEventId(id: String, eventId: Long?)
}
