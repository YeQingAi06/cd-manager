package com.billform.cdmanager.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.billform.cdmanager.ui.LocalAppContainer
import com.billform.cdmanager.ui.aboutViewModelFactory
import com.billform.cdmanager.ui.bills.BillsScreen
import com.billform.cdmanager.ui.billsViewModelFactory
import com.billform.cdmanager.ui.calendarInfoViewModelFactory
import com.billform.cdmanager.ui.certificateFormViewModelFactory
import com.billform.cdmanager.ui.certificateListViewModelFactory
import com.billform.cdmanager.ui.firstRunGuideViewModelFactory
import com.billform.cdmanager.ui.maintain.CertificateFormScreen
import com.billform.cdmanager.ui.maintain.CertificateListScreen
import com.billform.cdmanager.ui.maintain.MaintainScreen
import com.billform.cdmanager.ui.settings.AboutScreen
import com.billform.cdmanager.ui.settings.CalendarInfoScreen
import com.billform.cdmanager.ui.settings.ChangelogScreen
import com.billform.cdmanager.ui.settings.HelpScreen
import com.billform.cdmanager.ui.settings.PermissionsScreen
import com.billform.cdmanager.ui.settings.PrivacyScreen
import com.billform.cdmanager.ui.settings.ReminderNoticeScreen
import com.billform.cdmanager.ui.settings.SettingsScreen
import com.billform.cdmanager.ui.settingsViewModelFactory
import com.billform.cdmanager.ui.startup.FirstRunGuideDialog
import com.billform.cdmanager.ui.upcoming.UpcomingScreen
import com.billform.cdmanager.ui.upcomingViewModelFactory

private data class BottomItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

private val bottomItems = listOf(
    BottomItem(Destinations.BILLS, "单据", Icons.AutoMirrored.Filled.List),
    BottomItem(Destinations.UPCOMING, "临期", Icons.Default.Schedule),
    BottomItem(Destinations.MAINTAIN, "维护", Icons.Default.Build),
    BottomItem(Destinations.SETTINGS, "设置", Icons.Default.Settings),
)

private val bottomRoutes = bottomItems.map { it.route }.toSet()

@Composable
fun AppNavHost(modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        modifier = modifier,
        bottomBar = {
            if (currentRoute in bottomRoutes) {
                BottomBar(navController = navController, currentRoute = currentRoute)
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Destinations.BILLS,
            modifier = Modifier.padding(padding),
        ) {
            composable(Destinations.BILLS) {
                BillsScreen(viewModel = viewModel(factory = billsViewModelFactory(container)))
            }

            composable(Destinations.UPCOMING) {
                UpcomingScreen(viewModel = viewModel(factory = upcomingViewModelFactory(container)))
            }

            composable(Destinations.MAINTAIN) {
                MaintainScreen(
                    onAddCertificate = { navController.navigate(Destinations.certificateForm()) },
                    onOpenList = { navController.navigate(Destinations.CERTIFICATE_LIST) },
                )
            }

            composable(Destinations.SETTINGS) {
                SettingsScreen(
                    viewModel = viewModel(factory = settingsViewModelFactory(container)),
                    onOpenAbout = { navController.navigate(Destinations.ABOUT) },
                    onOpenPermissions = { navController.navigate(Destinations.SETTINGS_PERMISSIONS) },
                    onOpenCalendarInfo = { navController.navigate(Destinations.SETTINGS_CALENDAR) },
                )
            }

            composable(Destinations.SETTINGS_PERMISSIONS) {
                PermissionsScreen(onBack = { navController.popBackStack() })
            }

            composable(Destinations.SETTINGS_CALENDAR) {
                CalendarInfoScreen(
                    viewModel = viewModel(factory = calendarInfoViewModelFactory(container)),
                    onBack = { navController.popBackStack() },
                )
            }

            composable(Destinations.CERTIFICATE_LIST) {
                CertificateListScreen(
                    viewModel = viewModel(factory = certificateListViewModelFactory(container)),
                    onEdit = { id -> navController.navigate(Destinations.certificateForm(id)) },
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = Destinations.CERTIFICATE_FORM_ROUTE,
                arguments = listOf(
                    navArgument(Destinations.ARG_CERTIFICATE_ID) {
                        type = NavType.StringType
                        defaultValue = ""
                    }
                ),
            ) { entry ->
                val certificateId = entry.arguments
                    ?.getString(Destinations.ARG_CERTIFICATE_ID)
                    ?.takeIf { it.isNotBlank() }

                CertificateFormScreen(
                    viewModel = viewModel(factory = certificateFormViewModelFactory(container, certificateId)),
                    onFinished = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                )
            }

            composable(Destinations.ABOUT) {
                AboutScreen(
                    viewModel = viewModel(factory = aboutViewModelFactory(container, LocalContext.current)),
                    onOpenInfo = { route -> navController.navigate(route) },
                    onBack = { navController.popBackStack() },
                )
            }

            composable(Destinations.ABOUT_PRIVACY) {
                PrivacyScreen(onBack = { navController.popBackStack() })
            }

            composable(Destinations.ABOUT_REMINDER) {
                ReminderNoticeScreen(onBack = { navController.popBackStack() })
            }

            composable(Destinations.ABOUT_HELP) {
                HelpScreen(onBack = { navController.popBackStack() })
            }

            composable(Destinations.ABOUT_CHANGELOG) {
                ChangelogScreen(onBack = { navController.popBackStack() })
            }
        }

        // 首次进入引导：确认后进入使用帮助，返回时回到进入前的页面（R47 / UI-25）
        FirstRunGuideDialog(
            viewModel = viewModel(factory = firstRunGuideViewModelFactory(container)),
            onOpenHelp = { navController.navigate(Destinations.ABOUT_HELP) },
        )
    }
}

@Composable
private fun BottomBar(navController: NavHostController, currentRoute: String?) {
    NavigationBar {
        bottomItems.forEach { item ->
            NavigationBarItem(
                selected = currentRoute == item.route,
                onClick = {
                    if (currentRoute == item.route) return@NavigationBarItem
                    navController.navigate(item.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label) },
            )
        }
    }
}
