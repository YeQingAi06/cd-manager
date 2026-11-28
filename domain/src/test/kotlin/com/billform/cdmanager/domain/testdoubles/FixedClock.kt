package com.billform.cdmanager.domain.testdoubles

import com.billform.cdmanager.domain.port.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 固定时钟，消除时间不确定性。见 docs/04-测试场景.md §5。 */
class FixedClock(
    private var instant: Instant,
    override val zone: ZoneId = ZoneId.of("Asia/Shanghai"),
) : Clock {

    override fun now(): Instant = instant

    fun set(instant: Instant) {
        this.instant = instant
    }

    companion object {
        /** 以「本地日期 + 时刻」构造固定时钟。 */
        fun at(date: LocalDate, hour: Int = 0, minute: Int = 0, zone: ZoneId = ZoneId.of("Asia/Shanghai")): FixedClock =
            FixedClock(date.atTime(hour, minute).atZone(zone).toInstant(), zone)
    }
}
