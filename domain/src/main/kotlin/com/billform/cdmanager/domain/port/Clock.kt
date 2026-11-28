package com.billform.cdmanager.domain.port

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 时间端口：屏蔽系统时钟，便于测试注入。
 * 见 docs/02-架构边界.md §5。
 */
interface Clock {
    val zone: ZoneId

    fun now(): Instant

    /** 设备本地日期的「今天」。 */
    fun today(): LocalDate = now().atZone(zone).toLocalDate()
}
