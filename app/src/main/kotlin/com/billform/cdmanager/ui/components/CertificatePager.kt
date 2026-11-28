package com.billform.cdmanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.billform.cdmanager.domain.model.Certificate
import java.time.LocalDate

/**
 * 分页卡片容器：单页显示 1 张卡片，左右滑动切换，有界不循环。
 * 见 docs/03-规格契约.md UI-02 / UI-03 / UI-06。
 *
 * Pager 默认即有界（首张再回滑、末张再前滑均停留在当前页），符合 UI-02。
 */
@Composable
fun CertificatePager(
    certificates: List<Certificate>,
    today: LocalDate,
    emptyTitle: String,
    emptyHint: String,
    modifier: Modifier = Modifier,
) {
    if (certificates.isEmpty()) {
        EmptyState(title = emptyTitle, hint = emptyHint, modifier = modifier)
        return
    }

    val pagerState = rememberPagerState(pageCount = { certificates.size })

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            Text(
                text = "${pagerState.currentPage + 1} / ${certificates.size}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp),
            pageSpacing = 16.dp,
        ) { page ->
            CertificateCard(
                certificate = certificates[page],
                today = today,
                paletteIndex = page,
            )
        }

        Spacer(Modifier.height(16.dp))
        PageIndicator(
            currentPage = pagerState.currentPage,
            pageCount = certificates.size,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun PageIndicator(currentPage: Int, pageCount: Int, modifier: Modifier = Modifier) {
    // 页数较多时省略点阵，避免过长
    if (pageCount > 8) return

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pageCount) { index ->
            val active = index == currentPage
            Box(
                modifier = Modifier
                    .size(if (active) 10.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
            )
        }
    }
}
