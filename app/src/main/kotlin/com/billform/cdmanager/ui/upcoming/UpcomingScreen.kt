package com.billform.cdmanager.ui.upcoming

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.billform.cdmanager.ui.components.CertificatePager

/** 临期界面：只展示已过期与距到期 30 天内的存单，不限条数（UI-06 / R14 / R41）。 */
@Composable
fun UpcomingScreen(
    viewModel: UpcomingViewModel,
    modifier: Modifier = Modifier,
) {
    val certificates by viewModel.certificates.collectAsStateWithLifecycle()

    CertificatePager(
        certificates = certificates,
        today = viewModel.today,
        emptyTitle = "无临期存单",
        emptyHint = "当前没有已过期或 30 天内到期的存单",
        modifier = modifier,
    )
}
