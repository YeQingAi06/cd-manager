package com.billform.cdmanager.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 卡片配色：6 套高对比配色，按卡片序号循环（R15 / ADR-006）。
 * 全部为深色底 + 白色文字，保证信息清晰可读。
 */
data class CardColors(
    val start: Color,
    val end: Color,
    val content: Color,
)

object CardPalette {

    private val palette: List<CardColors> = listOf(
        CardColors(start = Color(0xFF1E5F94), end = Color(0xFF2E86C1), content = Color.White), // 蓝
        CardColors(start = Color(0xFF1E8449), end = Color(0xFF28B463), content = Color.White), // 绿
        CardColors(start = Color(0xFF7D3C98), end = Color(0xFFA569BD), content = Color.White), // 紫
        CardColors(start = Color(0xFFB9770E), end = Color(0xFFDC9A1D), content = Color.White), // 橙
        CardColors(start = Color(0xFF922B21), end = Color(0xFFCD6155), content = Color.White), // 红
        CardColors(start = Color(0xFF0E6655), end = Color(0xFF17A589), content = Color.White), // 青
    )

    /** 已过期卡片的置灰色（UI-05）。 */
    val expired: CardColors = CardColors(
        start = Color(0xFF5D6D7E),
        end = Color(0xFF808B96),
        content = Color.White,
    )

    /** 快到期强调色（金黄色 / 警示路牌黄）：卡片上的「剩 N 天到期」文字（UI-22）。 */
    val nearingHighlight: Color = Color(0xFFFFD400)

    /** 已到期强调色：卡片上的「已过期 N 天 / 今日到期」红字（UI-22）。 */
    val expiredHighlight: Color = Color(0xFFFF6E6E)

    /** 强调文字背后的半透明深色底，保证任意卡片底色下都可读。 */
    val highlightBackdrop: Color = Color(0x59000000)

    /** 现有存单列表：快到期条目金黄色背景与文字色（UI-09 / UI-22）。 */
    val nearingRowBackground: Color = Color(0xFFFFF59D)
    val nearingRowText: Color = Color(0xFF6F5500)

    /** 现有存单列表：已到期条目红色背景与文字色（UI-09 / UI-22）。 */
    val expiredRowBackground: Color = Color(0xFFFFDAD6)
    val expiredRowText: Color = Color(0xFFB3261E)

    val size: Int get() = palette.size

    fun colorsAt(index: Int): CardColors = palette[index % palette.size]
}
