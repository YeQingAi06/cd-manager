package com.billform.cdmanager.domain.model

/**
 * 预设存储年限：新增/修改界面的下拉候选（R35）。
 * 非穷举，用户可手工输入其它整年（1..50）。
 */
object TermPreset {
    val years: List<Int> = listOf(1, 2, 3, 5)
}
