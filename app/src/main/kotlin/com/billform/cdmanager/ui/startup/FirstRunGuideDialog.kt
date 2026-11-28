package com.billform.cdmanager.ui.startup

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.billform.cdmanager.domain.port.FirstLaunchStore
import kotlinx.coroutines.launch

/**
 * 首次进入引导（R47 / UI-25）。
 *
 * 新安装后首次冷启动询问一次是否查看使用说明；**展示即标记**，因此无论用户点
 * 「查看说明」还是「以后再说」，之后都不会再询问。
 */
class FirstRunGuideViewModel(
    private val store: FirstLaunchStore,
) : ViewModel() {

    var visible: Boolean by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            if (!store.isGuidePrompted()) {
                store.markGuidePrompted()
                visible = true
            }
        }
    }

    fun dismiss() {
        visible = false
    }
}

/**
 * 首次进入引导弹窗。
 *
 * @param onOpenHelp 用户选择查看说明时跳转「使用帮助」；返回时回到进入前的页面
 */
@Composable
fun FirstRunGuideDialog(
    viewModel: FirstRunGuideViewModel,
    onOpenHelp: () -> Unit,
) {
    if (!viewModel.visible) return

    AlertDialog(
        onDismissRequest = viewModel::dismiss,
        title = { Text("查看使用说明") },
        text = {
            Text("第一次使用存单管家？可以先看看使用说明，了解如何录入存单、授权提醒与配置云同步。")
        },
        confirmButton = {
            TextButton(
                onClick = {
                    viewModel.dismiss()
                    onOpenHelp()
                }
            ) { Text("查看说明") }
        },
        dismissButton = {
            TextButton(onClick = viewModel::dismiss) { Text("以后再说") }
        },
    )
}
