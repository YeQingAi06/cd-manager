package com.billform.cdmanager.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.billform.cdmanager.domain.model.SyncCredentialsSummary
import com.billform.cdmanager.ui.components.ConfirmDialog

/**
 * 设置界面（UI-11）。
 *
 * 结构：提醒权限 / 日历信息两个子页入口 + 数据备份 + 云同步 + 相关信息入口。
 * 内容较多的提醒权限与日历信息已迁出为独立子页（UI-26 / UI-27）。
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenAbout: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenCalendarInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val credentials by viewModel.credentials.collectAsStateWithLifecycle()
    val message = viewModel.message
    var showCredentialsDialog by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportJson { json ->
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                }
            }
        }
    }

    val openDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val json = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (json != null) viewModel.importJson(json)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "设置",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )

        // 子页入口：提醒权限（UI-26）
        Card(modifier = Modifier.fillMaxWidth()) {
            EntryRow(
                title = "提醒权限",
                subtitle = "日历、通知与精确闹钟的授权状态",
                onClick = onOpenPermissions,
            )
        }

        // 子页入口：日历信息（UI-27）
        Card(modifier = Modifier.fillMaxWidth()) {
            EntryRow(
                title = "日历信息",
                subtitle = "提醒写入的日历与残留日程清理",
                onClick = onOpenCalendarInfo,
            )
        }

        // 数据备份
        Card(modifier = Modifier.fillMaxWidth()) {
            ListItem(
                headlineContent = { Text("数据备份") },
                supportingContent = { Text("导出为 JSON 文件，便于换机或备份；导入会按唯一键去重") },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { createDocument.launch("cdmanager-backup.json") },
                    modifier = Modifier.weight(1f),
                ) { Text("导出") }

                OutlinedButton(
                    onClick = { openDocument.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    modifier = Modifier.weight(1f),
                ) { Text("导入") }
            }
        }

        // 云同步（UI-17）
        SyncSection(
            summary = credentials,
            syncing = viewModel.syncing,
            syncMessage = viewModel.syncMessage,
            onConfigure = { showCredentialsDialog = true },
            onSyncNow = viewModel::syncNow,
            onClear = { showClearConfirmDialog = true },
        )

        message?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        // 相关信息入口（UI-11：仅标题与按钮，不带介绍文案）
        Card(modifier = Modifier.fillMaxWidth()) {
            ListItem(
                headlineContent = { Text("相关信息") },
                leadingContent = { Icon(Icons.Default.Info, contentDescription = null) },
            )
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Button(onClick = onOpenAbout, modifier = Modifier.fillMaxWidth()) {
                    Text("查看相关信息")
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }

    if (showCredentialsDialog) {
        SyncCredentialsDialog(
            initialServerUrl = credentials.serverUrl,
            initialUsername = credentials.username,
            onDismiss = { showCredentialsDialog = false },
            onConfirm = { serverUrl, username, password ->
                viewModel.saveCredentials(serverUrl, username, password)
                showCredentialsDialog = false
                viewModel.syncNow()
            },
        )
    }

    // 清除配置前二次确认，避免误触丢失云端配置（R46 / UI-17）
    if (showClearConfirmDialog) {
        ConfirmDialog(
            title = "清除云同步配置",
            message = "清除后需重新填写服务器地址、账号与应用密码才能再次同步。\n本机存单数据不受影响。",
            confirmText = "清除",
            onConfirm = {
                viewModel.clearCredentials()
                showClearConfirmDialog = false
            },
            onDismiss = { showClearConfirmDialog = false },
        )
    }
}

/** 设置页的子页入口行：标题 + 说明 + 右箭头。 */
@Composable
private fun EntryRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** 设置页云同步区（UI-17）。 */
@Composable
private fun SyncSection(
    summary: SyncCredentialsSummary,
    syncing: Boolean,
    syncMessage: String?,
    onConfigure: () -> Unit,
    onSyncNow: () -> Unit,
    onClear: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text("云同步") },
            // 「清除配置」与标题同一行、靠右（UI-17）
            trailingContent = {
                if (summary.configured) {
                    TextButton(onClick = onClear, enabled = !syncing) { Text("清除配置") }
                }
            },
            supportingContent = {
                if (summary.configured) {
                    Column {
                        Text("服务器：${summary.serverUrl}", style = MaterialTheme.typography.bodySmall)
                        Text("账号：${summary.username}", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Text("未配置。配置后可多端同步存单。")
                }
            },
        )

        if (summary.configured) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onSyncNow,
                    enabled = !syncing,
                    modifier = Modifier.weight(1f),
                ) { Text(if (syncing) "同步中…" else "立即同步") }

                OutlinedButton(
                    onClick = onConfigure,
                    enabled = !syncing,
                    modifier = Modifier.weight(1f),
                ) { Text("修改配置") }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Button(onClick = onConfigure, modifier = Modifier.fillMaxWidth()) {
                    Text("配置云同步")
                }
            }
        }

        syncMessage?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .padding(16.dp),
            )
        }
    }
}
