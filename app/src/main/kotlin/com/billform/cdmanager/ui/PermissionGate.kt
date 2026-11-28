package com.billform.cdmanager.ui

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.billform.cdmanager.permission.PermissionCoordinator

/**
 * 首次启动申请日历与通知权限（docs/03-规格契约.md §4.4）。
 * 拒绝不阻塞使用，仅做通道降级；授权状态在设置页可见。
 */
@Composable
fun PermissionGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* 结果不阻塞流程，降级行为由提醒适配器自行处理 */ }

    var requested by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (requested) return@LaunchedEffect
        requested = true

        val missing = buildList {
            (PermissionCoordinator.calendarPermissions() + PermissionCoordinator.notificationPermissions())
                .forEach { permission ->
                    if (ContextCompat.checkSelfPermission(context, permission) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        add(permission)
                    }
                }
        }

        if (missing.isNotEmpty()) {
            launcher.launch(missing.toTypedArray())
        }
    }

    content()
}
