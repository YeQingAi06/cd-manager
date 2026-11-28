package com.billform.cdmanager.domain.model

/**
 * 云同步的一份完整数据快照（R21）。
 *
 * v1.0.8 起不再包含应用设置，故不存在可空的设置字段。
 */
data class SyncSnapshot(
    val certificates: List<Certificate> = emptyList(),
    val tombstones: List<SyncTombstone> = emptyList(),
)
