package com.billform.cdmanager.permission

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * 权限状态查询与降级判断，见 docs/03-规格契约.md §4.4。
 */
object PermissionCoordinator {

    fun calendarPermissions(): Array<String> = arrayOf(
        Manifest.permission.READ_CALENDAR,
        Manifest.permission.WRITE_CALENDAR,
    )

    /** API 33+ 才需要动态申请通知权限。 */
    fun notificationPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            emptyArray()
        }

    fun hasCalendarPermission(context: Context): Boolean =
        calendarPermissions().all { granted(context, it) }

    fun hasNotificationPermission(context: Context): Boolean =
        notificationPermissions().all { granted(context, it) }

    fun canScheduleExactAlarm(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    /** 尚未授予的运行时权限，用于设置页的「申请授权」入口。 */
    fun missingRuntimePermissions(context: Context): List<String> =
        (calendarPermissions() + notificationPermissions()).filterNot { granted(context, it) }

    private fun granted(context: Context, permission: String): Boolean {
        if (permission == Manifest.permission.POST_NOTIFICATIONS &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        ) {
            return true
        }
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
}
