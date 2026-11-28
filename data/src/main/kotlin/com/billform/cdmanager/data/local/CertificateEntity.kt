package com.billform.cdmanager.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 存单持久化实体。
 *
 * 日期以 ISO-8601 文本存储（`yyyy-MM-dd` / `Instant.toString()`），避免 TypeConverter。
 * `calendarEventId` 为系统内部字段，不进入领域模型（见 docs/02-架构边界.md §4）。
 */
@Entity(tableName = "certificate")
data class CertificateEntity(
    @PrimaryKey val id: String,
    val bankName: String,
    val tailNumber: String,
    val ownerCode: String,
    val depositDate: String,
    /** 存储年限（整年），可空；见 docs/03-规格契约.md §1 */
    val termYears: Int?,
    val maturityDate: String,
    val createdAt: String,
    val updatedAt: String,
    val disposalDecision: String?,
    val calendarEventId: Long?,
    /** 是否自动转存；迁移自 v3 时默认 false。 */
    @ColumnInfo(defaultValue = "0")
    val autoRenew: Boolean = false,
)
