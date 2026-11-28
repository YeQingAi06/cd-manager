package com.billform.cdmanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.lifecycle.viewmodel.compose.viewModel
import com.billform.cdmanager.navigation.AppNavHost
import com.billform.cdmanager.ui.LocalAppContainer
import com.billform.cdmanager.ui.PermissionGate
import com.billform.cdmanager.ui.startup.StartupPromptDialog
import com.billform.cdmanager.ui.startup.StartupSyncViewModel
import com.billform.cdmanager.ui.startupPromptViewModelFactory
import com.billform.cdmanager.ui.startupSyncViewModelFactory
import com.billform.cdmanager.ui.theme.CdManagerTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as CdManagerApp).container

        setContent {
            CdManagerTheme {
                CompositionLocalProvider(LocalAppContainer provides container) {
                    PermissionGate {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AppNavHost()
                            // 冷启动自动云同步：静默执行，未配置或失败都不打扰用户（R31 / UI-17）
                            viewModel<StartupSyncViewModel>(
                                factory = startupSyncViewModelFactory(container)
                            )
                            // 启动时汇总快到期与已到期未处理存单（R11 / R19 / UI-12 / UI-15）
                            StartupPromptDialog(viewModel(factory = startupPromptViewModelFactory(container)))
                        }
                    }
                }
            }
        }
    }
}
