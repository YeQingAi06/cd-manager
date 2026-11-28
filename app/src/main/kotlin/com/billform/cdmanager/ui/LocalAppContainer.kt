package com.billform.cdmanager.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.billform.cdmanager.AppContainer

/** 手动 DI 容器的 Compose 分发入口（见 docs/02-架构边界.md ADR-005）。 */
val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("AppContainer 未提供，请检查 MainActivity 中的 CompositionLocalProvider")
}
