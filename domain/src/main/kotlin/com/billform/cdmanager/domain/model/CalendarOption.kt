package com.billform.cdmanager.domain.model

/**
 * 可写入提醒的设备日历（R33）。
 *
 * [id] 为系统日历 ID，仅在本机有意义，因此不参与云同步（ADR-013）。
 */
data class CalendarOption(
    val id: Long,
    val displayName: String,
    val accountName: String,
) {
    /** 供界面展示的名称：账号与日历同名时只显示一次。 */
    val label: String
        get() = if (accountName.isBlank() || accountName == displayName) {
            displayName
        } else {
            "$displayName（$accountName）"
        }
}
