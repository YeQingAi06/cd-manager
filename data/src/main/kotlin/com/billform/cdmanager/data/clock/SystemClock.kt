package com.billform.cdmanager.data.clock

import com.billform.cdmanager.domain.port.Clock
import java.time.Instant
import java.time.ZoneId

/** 系统时钟实现。 */
class SystemClock(
    override val zone: ZoneId = ZoneId.systemDefault(),
) : Clock {
    override fun now(): Instant = Instant.now()
}
