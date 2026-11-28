package com.billform.cdmanager.domain.model

import java.time.Instant

/**
 * 删除墓碑：记录某个存单 id 已被删除及其删除时刻。
 *
 * 用于云同步时阻止「本地已删除、云端仍旧数据」的情况把记录复活（R27）。
 * 不参与任何界面展示。
 */
data class SyncTombstone(
    val certificateId: String,
    val deletedAt: Instant,
)
