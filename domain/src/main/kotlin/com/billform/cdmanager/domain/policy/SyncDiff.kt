package com.billform.cdmanager.domain.policy

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.SyncCounts
import com.billform.cdmanager.domain.model.SyncSnapshot
import com.billform.cdmanager.domain.model.SyncTombstone

/**
 * 同步变化统计（R40）：计算「从 [from] 到 [to]」的一侧变化条数。
 *
 * 用于分别得到「本地变化」（`between(本地, 合并)`）与「云端变化」（`between(云端, 合并)`），
 * 使界面能明确区分数据流向。
 *
 * 同一 id 的存单与墓碑互斥：由存单变为墓碑计为删除，由墓碑变为存单计为新增。
 */
object SyncDiff {

    private sealed interface Entry {
        data class Alive(val certificate: Certificate) : Entry
        data class Deleted(val tombstone: SyncTombstone) : Entry
    }

    fun between(from: SyncSnapshot, to: SyncSnapshot): SyncCounts {
        val fromEntries = entriesOf(from)
        val toEntries = entriesOf(to)

        var added = 0
        var updated = 0
        var removed = 0

        for ((id, toEntry) in toEntries) {
            val fromEntry = fromEntries[id]
            when {
                fromEntry == null -> added++
                fromEntry == toEntry -> Unit
                fromEntry::class != toEntry::class ->
                    if (toEntry is Entry.Alive) added++ else removed++
                else -> updated++
            }
        }

        for (id in fromEntries.keys) {
            if (id !in toEntries) removed++
        }

        return SyncCounts(added = added, updated = updated, removed = removed)
    }

    private fun entriesOf(snapshot: SyncSnapshot): Map<String, Entry> = buildMap {
        snapshot.certificates.forEach { put(it.id, Entry.Alive(it)) }
        snapshot.tombstones.forEach { put(it.certificateId, Entry.Deleted(it)) }
    }
}
