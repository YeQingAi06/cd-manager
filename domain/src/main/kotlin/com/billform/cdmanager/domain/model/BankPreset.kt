package com.billform.cdmanager.domain.model

/**
 * 预设银行：新增/修改界面的下拉候选。
 * 非穷举，用户可手工输入其它银行名。
 */
object BankPreset {
    val names: List<String> = listOf(
        "农业银行",
        "农商银行",
        "邮政银行",
        "建设银行",
        "招商银行",
        "民生银行",
    )
}
