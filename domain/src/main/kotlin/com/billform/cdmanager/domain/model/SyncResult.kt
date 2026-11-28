package com.billform.cdmanager.domain.model

/** 一次同步中某一侧（本地 / 云端）的数据变化条数（R40）。 */
data class SyncCounts(
    val added: Int = 0,
    val updated: Int = 0,
    val removed: Int = 0,
) {
    val isEmpty: Boolean get() = added == 0 && updated == 0 && removed == 0
}

/**
 * 一次云同步的结果，按方向分列（R40）。
 *
 * @param local 合并结果相对**本地快照**的变化（云端数据写入本机）
 * @param cloud 合并结果相对**云端快照**的变化（本机数据回写云端）
 * @param uploaded 是否回写了云端（R28）
 */
data class SyncResult(
    val local: SyncCounts = SyncCounts(),
    val cloud: SyncCounts = SyncCounts(),
    val uploaded: Boolean = false,
) {
    val hasChanges: Boolean get() = !local.isEmpty || !cloud.isEmpty

    companion object {
        val NO_CHANGES = SyncResult()
    }
}
