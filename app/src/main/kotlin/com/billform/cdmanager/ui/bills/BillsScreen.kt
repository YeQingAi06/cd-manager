package com.billform.cdmanager.ui.bills

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.billform.cdmanager.ui.components.CertificatePager

/** 单据界面：分页卡片 + x/y 计数（UI-02 / UI-03 / UI-07）。 */
@Composable
fun BillsScreen(
    viewModel: BillsViewModel,
    modifier: Modifier = Modifier,
) {
    val certificates by viewModel.certificates.collectAsStateWithLifecycle()

    CertificatePager(
        certificates = certificates,
        today = viewModel.today,
        emptyTitle = "暂无存单",
        emptyHint = "前往底部「维护」 → 「新增存单」录入第一张存单",
        modifier = modifier,
    )
}
