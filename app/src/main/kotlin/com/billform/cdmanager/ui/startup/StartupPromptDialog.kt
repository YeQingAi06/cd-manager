package com.billform.cdmanager.ui.startup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.DisposalDecision
import java.time.LocalDate

/**
 * 启动提醒弹窗（UI-12 / UI-15）。
 *
 * - 已到期未处理：提供「删除 / 保留」
 * - 快到期：仅提示（到期日前三天内）
 */
@Composable
fun StartupPromptDialog(viewModel: StartupPromptViewModel) {
    if (!viewModel.visible) return

    val prompt = viewModel.prompt
    val today = viewModel.today

    AlertDialog(
        onDismissRequest = viewModel::dismiss,
        title = { Text("存单提醒（共 ${prompt.total} 条）") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (prompt.pendingDisposal.isNotEmpty()) {
                    SectionTitle("已到期，请选择删除或保留")
                    prompt.pendingDisposal.forEach { certificate ->
                        PendingDisposalRow(
                            certificate = certificate,
                            today = today,
                            onDecision = viewModel::decide,
                        )
                    }
                }

                if (prompt.nearingMaturity.isNotEmpty()) {
                    SectionTitle("即将到期，请提前准备")
                    prompt.nearingMaturity.forEach { certificate ->
                        NearingRow(certificate = certificate, today = today)
                    }
                }

                Text(
                    text = "直接关闭对话框可稍后再处理。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::dismiss) { Text("知道了") }
        },
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun PendingDisposalRow(
    certificate: Certificate,
    today: LocalDate,
    onDecision: (String, DisposalDecision) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CertificateSummary(certificate = certificate, today = today, modifier = Modifier.weight(1f))
            TextButton(onClick = { onDecision(certificate.id, DisposalDecision.DELETE) }) { Text("删除") }
            TextButton(onClick = { onDecision(certificate.id, DisposalDecision.RETAIN) }) { Text("保留") }
        }
        HorizontalDivider()
    }
}

@Composable
private fun NearingRow(certificate: Certificate, today: LocalDate) {
    Column(modifier = Modifier.fillMaxWidth()) {
        CertificateSummary(
            certificate = certificate,
            today = today,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        HorizontalDivider()
    }
}

@Composable
private fun CertificateSummary(
    certificate: Certificate,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = "${certificate.bankName} ${certificate.tailNumber}",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = buildString {
                append("户主 ${certificate.ownerCode} · 存期 ${certificate.termYearsLabel}")
                if (certificate.autoRenew) {
                    append(" · ${certificate.rolloverCountLabel(today)}")
                }
                append(" · 到期 ${certificate.effectiveMaturityDate(today)}")
                append(" · ${certificate.daysToMaturityLabel(today)}")
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
