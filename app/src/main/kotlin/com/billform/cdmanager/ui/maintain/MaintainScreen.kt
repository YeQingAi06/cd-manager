package com.billform.cdmanager.ui.maintain

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.CertificateStatus
import com.billform.cdmanager.domain.model.Urgency
import com.billform.cdmanager.ui.components.ConfirmDialog
import com.billform.cdmanager.ui.components.EmptyState
import com.billform.cdmanager.ui.theme.CardPalette

/** 维护界面首页：两个子入口（UI-08）。 */
@Composable
fun MaintainScreen(
    onAddCertificate: () -> Unit,
    onOpenList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "维护",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        EntryCard(
            title = "新增存单",
            subtitle = "录入一张新的银行存单",
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            onClick = onAddCertificate,
        )
        EntryCard(
            title = "现有列表",
            subtitle = "查看、修改或删除已有存单",
            icon = { Icon(Icons.Default.List, contentDescription = null) },
            onClick = onOpenList,
        )
    }
}

@Composable
private fun EntryCard(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Card(modifier = Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)) {
        ListItem(
            headlineContent = { Text(title, fontWeight = FontWeight.SemiBold) },
            supportingContent = { Text(subtitle) },
            leadingContent = icon,
        )
    }
}

/** 现有存单列表：每行含修改 / 删除标识（UI-09 / UI-10）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CertificateListScreen(
    viewModel: CertificateListViewModel,
    onEdit: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val certificates by viewModel.certificates.collectAsStateWithLifecycle()
    val today = viewModel.today

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("现有存单") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        if (certificates.isEmpty()) {
            EmptyState(
                title = "暂无存单",
                hint = "返回维护页新增一张存单",
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                items(certificates, key = { it.id }) { certificate ->
                    CertificateRow(
                        certificate = certificate,
                        today = today,
                        onEdit = { onEdit(certificate.id) },
                        onDelete = { viewModel.requestDelete(certificate) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    viewModel.pendingDelete?.let { target ->
        ConfirmDialog(
            title = "删除存单",
            message = "确定删除该存单吗？\n银行：${target.bankName}\n尾号：${target.tailNumber}\n户主：${target.ownerCode}",
            confirmText = "删除",
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::cancelDelete,
        )
    }
}

@Composable
private fun CertificateRow(
    certificate: Certificate,
    today: java.time.LocalDate,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val status = certificate.status(today)
    val statusSuffix = when (status) {
        CertificateStatus.ACTIVE -> ""
        CertificateStatus.PENDING_DISPOSAL -> " · 待处置"
        CertificateStatus.EXPIRED -> " · 已过期"
    }
    // 快到期 → 黄色背景；已到期 → 红色背景（UI-22）
    val urgency = certificate.urgency(today)
    val rowBackground = when (urgency) {
        Urgency.NEARING -> CardPalette.nearingRowBackground
        Urgency.EXPIRED -> CardPalette.expiredRowBackground
        Urgency.NORMAL -> Color.Transparent
    }
    val accent = when (urgency) {
        Urgency.NEARING -> CardPalette.nearingRowText
        Urgency.EXPIRED -> CardPalette.expiredRowText
        Urgency.NORMAL -> null
    }

    ListItem(
        modifier = Modifier.background(rowBackground),
        headlineContent = {
            Text(
                text = "${certificate.bankName} ${certificate.tailNumber}",
                color = accent ?: Color.Unspecified,
                fontWeight = if (accent != null) FontWeight.SemiBold else null,
            )
        },
        supportingContent = {
            val autoRenewSuffix = if (certificate.autoRenew) {
                " · ${certificate.rolloverCountLabel(today)}"
            } else {
                ""
            }
            Text(
                text = "户主 ${certificate.ownerCode} · 存期 ${certificate.termYearsLabel}$autoRenewSuffix · 到期 ${certificate.effectiveMaturityDate(today)}$statusSuffix",
                color = accent ?: Color.Unspecified,
            )
        },
        trailingContent = {
            Column {
                Spacer(Modifier.height(4.dp))
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "修改")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "删除")
                }
            }
        },
    )
}
