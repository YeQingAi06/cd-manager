package com.billform.cdmanager.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.billform.cdmanager.BuildConfig
import com.billform.cdmanager.navigation.Destinations
import java.io.File

/** 相关信息页：版本号、发布时间、数据存储与检查更新（UI-11 / UI-23）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    viewModel: AboutViewModel,
    onOpenInfo: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state = viewModel.state
    val newerVersion = viewModel.newerVersionAvailable

    // 下载完成后拉起系统安装器（UI-23）
    LaunchedEffect(state) {
        val ready = state as? UpdateUiState.ReadyToInstall ?: return@LaunchedEffect
        if (!canInstallPackages(context)) {
            viewModel.onPermissionRequired()
            openUnknownSourcesSettings(context)
        } else {
            installApk(context, ready.file)
            viewModel.onInstallLaunched()
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("相关信息") },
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
            Text(
                text = "存单管家",
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = "记录银行存单到期日，提前三天提醒，避免错过支取时机。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text("版本号") },
                    supportingContent = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(BuildConfig.VERSION_NAME)
                            if (newerVersion != null) {
                                NewerVersionBadge(version = newerVersion.version)
                            }
                        }
                    },
                )
                ListItem(
                    headlineContent = { Text("发布时间") },
                    supportingContent = { Text(BuildConfig.BUILD_TIME) },
                )
                ListItem(
                    headlineContent = { Text("数据存储") },
                    supportingContent = {
                        Text("本机数据库存储；支持坚果云云同步（应用密码经系统密钥加密），也可导出/导入 JSON 备份")
                    },
                )
            }

            UpdateSection(
                state = state,
                message = viewModel.message,
                onCheck = viewModel::check,
            )

            // 说明子页入口（UI-24）：信息量大的内容不堆在本页
            Card(modifier = Modifier.fillMaxWidth()) {
                InfoEntry(
                    title = "隐私与数据",
                    subtitle = "数据存放位置、凭据保护与换机提示",
                    onClick = { onOpenInfo(Destinations.ABOUT_PRIVACY) },
                )
                HorizontalDivider()
                InfoEntry(
                    title = "提醒说明与免责",
                    subtitle = "提醒机制、可能影响提醒的情况与免责声明",
                    onClick = { onOpenInfo(Destinations.ABOUT_REMINDER) },
                )
                HorizontalDivider()
                InfoEntry(
                    title = "使用帮助",
                    subtitle = "三步上手、各页面说明与云同步配置",
                    onClick = { onOpenInfo(Destinations.ABOUT_HELP) },
                )
                HorizontalDivider()
                InfoEntry(
                    title = "更新日志",
                    subtitle = "各版本主要改动",
                    onClick = { onOpenInfo(Destinations.ABOUT_CHANGELOG) },
                )
            }

            // 版权与反馈（UI-11）
            Card(modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text("版权说明") },
                    supportingContent = {
                        Column {
                            Text("© 2026 存单管家　保留所有权利")
                            Text("版权所有：$FEEDBACK_EMAIL")
                        }
                    },
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("问题反馈") },
                    supportingContent = { Text("使用中遇到问题或有建议，可发送邮件至 $FEEDBACK_EMAIL") },
                    modifier = Modifier.clickable { sendFeedbackEmail(context) },
                )
            }

            Text(
                text = "点击「问题反馈」可直接唤起邮件应用。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    val available = state as? UpdateUiState.Available
    if (available != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissUpdateDialog,
            title = { Text("发现新版本") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("版本号：${available.artifact.version}")
                    Text("文件大小：${available.artifact.sizeLabel}")
                    Text(
                        text = "下载完成后将自动进入安装界面。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (canInstallPackages(context)) {
                        viewModel.confirmDownload()
                    } else {
                        viewModel.onPermissionRequired()
                        openUnknownSourcesSettings(context)
                    }
                }) { Text("下载") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissUpdateDialog) { Text("取消") }
            },
        )
    }
}

/** 说明子页入口行。 */
@Composable
private fun InfoEntry(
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

/** 「有新版本」标记：用户取消下载后显示在版本号之后（R44）。 */
@Composable
private fun NewerVersionBadge(version: String) {
    Row(
        modifier = Modifier
            .background(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "有新版本 $version",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** 检查更新区：按钮 + 进度 + 结果文案（UI-23）。 */
@Composable
private fun UpdateSection(
    state: UpdateUiState,
    message: String?,
    onCheck: () -> Unit,
) {
    val busy = state is UpdateUiState.Checking || state is UpdateUiState.Downloading

    Card(modifier = Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text("检查更新") },
            supportingContent = {
                Text("从云端查看是否有新版本；发现新版本时可选择下载并安装")
            },
        )

        if (state is UpdateUiState.Downloading) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "正在下载… ${state.percent}%",
                    style = MaterialTheme.typography.bodyMedium,
                )
                LinearProgressIndicator(
                    progress = { state.percent / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Button(
                onClick = onCheck,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    when (state) {
                        is UpdateUiState.Checking -> "检查中…"
                        is UpdateUiState.Downloading -> "下载中…"
                        else -> "检查更新"
                    }
                )
            }
        }

        message?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
            )
        }
    }
}

/** 是否已允许本应用安装未知来源应用（API 26+）。 */
private fun canInstallPackages(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
        context.packageManager.canRequestPackageInstalls()

/** 跳转「安装未知应用」授权页。 */
private fun openUnknownSourcesSettings(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }.onFailure {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }
}

/** 经 FileProvider 把已下载的安装包交给系统安装器。 */
private fun installApk(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, APK_MIME_TYPE)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

/** 唤起邮件应用撰写反馈邮件；设备无邮件客户端时静默忽略。 */
private fun sendFeedbackEmail(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$FEEDBACK_EMAIL"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/** 版权归属与反馈邮箱（UI-11）。公开仓库使用占位邮箱，本地构建可自行替换。 */
private const val FEEDBACK_EMAIL = "example@example.com"

private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
