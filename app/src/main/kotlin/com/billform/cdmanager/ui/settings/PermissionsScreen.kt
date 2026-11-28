package com.billform.cdmanager.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.billform.cdmanager.permission.PermissionCoordinator

/**
 * 提醒权限子页（UI-16 / UI-26）。
 *
 * 从设置页迁出，避免设置页被三行权限状态与按钮撑长。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // 从系统设置页返回后刷新权限状态（UI-16）
    var permissionTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permissionTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasCalendar = remember(permissionTick) { PermissionCoordinator.hasCalendarPermission(context) }
    val hasNotification = remember(permissionTick) { PermissionCoordinator.hasNotificationPermission(context) }
    val canExactAlarm = remember(permissionTick) { PermissionCoordinator.canScheduleExactAlarm(context) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissionTick++ }

    fun requestRuntimePermissions() {
        val missing = PermissionCoordinator.missingRuntimePermissions(context)
        if (missing.isEmpty()) {
            openAppDetailsSettings(context)
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("提醒权限") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text("权限状态") },
                    supportingContent = {
                        Column {
                            PermissionRow(
                                label = "写入日历",
                                granted = hasCalendar,
                                hint = "未授权时仅保留应用内通知",
                                onGrant = { requestRuntimePermissions() },
                            )
                            PermissionRow(
                                label = "发送通知",
                                granted = hasNotification,
                                hint = "未授权时仅写入系统日历",
                                onGrant = { requestRuntimePermissions() },
                            )
                            PermissionRow(
                                label = "精确闹钟",
                                granted = canExactAlarm,
                                hint = "未授权时提醒时间可能有偏差",
                                onGrant = { openExactAlarmSettings(context) },
                            )
                        }
                    },
                )
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = { requestRuntimePermissions() },
                        modifier = Modifier.weight(1f),
                    ) { Text("申请授权") }

                    OutlinedButton(
                        onClick = { openAppDetailsSettings(context) },
                        modifier = Modifier.weight(1f),
                    ) { Text("系统设置") }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text("权限说明") },
                    supportingContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("· 写入日历：到期提醒会写入系统日历，未授权时只保留应用内通知。")
                            Text("· 发送通知：到期提醒会弹出通知，未授权时只写入系统日历。")
                            Text("· 精确闹钟：未授权时提醒时间可能被系统推迟。")
                            Text("· 三项全未授权时仍可正常增删改查存单，只是不会收到提醒。")
                        }
                    },
                )
            }
        }
    }
}

/** 单行权限：名称与授权状态同一行，未授权时在下一行给出降级说明（UI-16）。 */
@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    hint: String,
    onGrant: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = if (granted) "已授权" else "未授权",
                style = MaterialTheme.typography.labelMedium,
                color = if (granted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
            Spacer(Modifier.weight(1f))
            if (!granted) {
                TextButton(onClick = onGrant) { Text("去授权") }
            }
        }
        if (!granted) {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 跳转系统「精确闹钟」授权页（API 31+）。 */
private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        )
    }.onFailure { openAppDetailsSettings(context) }
}

/** 跳转本应用的系统设置详情页（权限被永久拒绝时的兜底入口）。 */
private fun openAppDetailsSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        )
    }
}
