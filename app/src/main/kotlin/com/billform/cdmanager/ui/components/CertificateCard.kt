package com.billform.cdmanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.CertificateStatus
import com.billform.cdmanager.domain.model.Urgency
import com.billform.cdmanager.ui.theme.CardPalette
import java.time.LocalDate

/**
 * 存单卡片（带弧边的彩色卡片），见 docs/03-规格契约.md UI-04 / UI-05。
 *
 * @param paletteIndex 卡片在显示序列中的序号，用于颜色循环（R15）
 */
@Composable
fun CertificateCard(
    certificate: Certificate,
    today: LocalDate,
    paletteIndex: Int,
    modifier: Modifier = Modifier,
) {
    val status = certificate.status(today)
    val colors = if (status == CertificateStatus.EXPIRED) {
        CardPalette.expired
    } else {
        CardPalette.colorsAt(paletteIndex)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(360.dp)
            .background(
                brush = Brush.verticalGradient(listOf(colors.start, colors.end)),
                shape = RoundedCornerShape(28.dp),
            )
            .alpha(if (status == CertificateStatus.EXPIRED) 0.85f else 1f)
            .padding(24.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column {
                    Text(
                        text = certificate.bankName,
                        color = colors.content,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "尾号 ${certificate.tailNumber}",
                        color = colors.content.copy(alpha = 0.9f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (certificate.autoRenew) {
                        StatusBadge(
                            label = "自动转存",
                            visible = true,
                            contentColor = colors.content,
                        )
                    }
                    StatusBadge(
                        label = certificate.statusLabel(today),
                        visible = status != CertificateStatus.ACTIVE,
                        contentColor = colors.content,
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            LabeledValue("户主代号", certificate.ownerCode, colors.content)
            Spacer(Modifier.height(14.dp))
            LabeledValue("存入日期", certificate.depositDate.toString(), colors.content)
            Spacer(Modifier.height(14.dp))
            LabeledValue("存储年限", certificate.termYearsLabel, colors.content)
            Spacer(Modifier.height(14.dp))
            LabeledValue("到期日期", certificate.effectiveMaturityDate(today).toString(), colors.content)
            if (certificate.autoRenew) {
                Spacer(Modifier.height(14.dp))
                LabeledValue("转存次数", certificate.rolloverCountLabel(today), colors.content)
            }

            Spacer(Modifier.weight(1f))

            DaysToMaturityLabel(
                certificate = certificate,
                today = today,
                contentColor = colors.content,
            )
        }
    }
}

/**
 * 剩余天数标签（UI-04 / UI-22）：
 * 快到期 → 黄色醒目文字；已到期 → 更显眼的红色；其余保持卡片正文色。
 * 强调态加半透明深色底，保证任意卡片底色下都可读。
 */
@Composable
private fun DaysToMaturityLabel(
    certificate: Certificate,
    today: LocalDate,
    contentColor: Color,
) {
    val label = certificate.daysToMaturityLabel(today)
    val highlight = when (certificate.urgency(today)) {
        Urgency.NEARING -> CardPalette.nearingHighlight
        Urgency.EXPIRED -> CardPalette.expiredHighlight
        Urgency.NORMAL -> null
    }

    if (highlight == null) {
        Text(
            text = label,
            color = contentColor,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Box(
            modifier = Modifier
                .background(CardPalette.highlightBackdrop, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Text(
                text = label,
                color = highlight,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun LabeledValue(label: String, value: String, contentColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            color = contentColor.copy(alpha = 0.75f),
            fontSize = 14.sp,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            text = value,
            color = contentColor,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun StatusBadge(label: String, visible: Boolean, contentColor: Color) {
    if (!visible) return
    Box(
        modifier = Modifier
            .background(
                color = contentColor.copy(alpha = 0.22f),
                shape = RoundedCornerShape(20.dp),
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(text = label, color = contentColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
