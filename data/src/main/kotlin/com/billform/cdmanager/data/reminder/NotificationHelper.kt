package com.billform.cdmanager.data.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * 本地通知通道。通知 ID 由存单 id 哈希决定（见 docs/02-架构边界.md §4）。
 */
internal object NotificationHelper {

    const val CHANNEL_ID = "certificate_maturity"
    private const val CHANNEL_NAME = "存单到期提醒"
    private const val LAUNCH_REQUEST_CODE = 100

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = "存单到期前的提醒通知" }
        )
    }

    /** 通知 ID：由存单 id 稳定派生，保证同一存单的通知可被覆盖（I1）。 */
    fun notificationIdOf(certificateId: String): Int = certificateId.hashCode() and 0x7FFFFFFF

    fun notify(context: Context, certificateId: String, title: String, text: String) {
        if (!canPostNotifications(context)) return

        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(launchAppIntent(context))
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationIdOf(certificateId), notification)
        } catch (e: SecurityException) {
            // 未授权通知权限：静默降级（见 docs/03-规格契约.md §4.4）
        }
    }

    /**
     * 点击通知进入应用。
     *
     * 通过 [PackageManager.getLaunchIntentForPackage] 解析启动入口，
     * 避免 :data 反向依赖 :app 的 Activity 类型（依赖规则见 docs/02-架构边界.md）。
     * 该 Intent 自带 FLAG_ACTIVITY_NEW_TASK：应用已在后台时只把任务切到前台、
     * **不重建 Activity**，因此不会重复触发启动提醒弹窗（R19「仅每次冷启动」）。
     */
    private fun launchAppIntent(context: Context): PendingIntent? {
        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)
            ?: return null

        return PendingIntent.getActivity(
            context,
            LAUNCH_REQUEST_CODE,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun canPostNotifications(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
}
