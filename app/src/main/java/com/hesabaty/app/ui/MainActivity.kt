package com.hesabaty.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hesabaty.app.logic.Prefs
import com.hesabaty.app.ui.screens.AlertsScreen
import com.hesabaty.app.ui.screens.AnalysisScreen
import com.hesabaty.app.ui.screens.HomeScreen
import com.hesabaty.app.ui.screens.ObligationEditScreen
import com.hesabaty.app.ui.screens.ObligationsScreen
import com.hesabaty.app.ui.screens.PlansScreen
import com.hesabaty.app.ui.screens.SettingsScreen
import com.hesabaty.app.ui.screens.SetupScreen
import com.hesabaty.app.ui.screens.TransactionsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HesabatyTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Root()
                }
            }
        }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab("home", "الرئيسية", Icons.Filled.Home),
    Tab("txns", "الحركات", Icons.AutoMirrored.Filled.List),
    Tab("analysis", "التحليل", Icons.Filled.Info),
    Tab("plans", "الخطط", Icons.Filled.Star),
    Tab("obligations", "الالتزامات", Icons.Filled.DateRange)
)

@Composable
private fun Root() {
    val ctx = LocalContext.current
    val vm: AppViewModel = viewModel()
    var setupDone by remember { mutableStateOf(Prefs.setupDone(ctx)) }
    if (!setupDone) {
        SetupScreen(vm) {
            Prefs.setSetupDone(ctx)
            setupDone = true
        }
        return
    }

    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    fun go(r: String) = nav.navigate(r) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    Scaffold(
        containerColor = C.Bg,
        bottomBar = {
            if (TABS.any { it.route == route }) {
                NavigationBar(containerColor = Color.White) {
                    TABS.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { go(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = C.Green, selectedTextColor = C.Green,
                                indicatorColor = C.GreenBg, unselectedIconColor = C.Muted, unselectedTextColor = C.Muted
                            )
                        )
                    }
                }
            }
        }
    ) { pad ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad)) {
            composable("home") { HomeScreen(vm, onNavigate = { r -> if (TABS.any { it.route == r }) go(r) else nav.navigate(r) }) }
            composable("txns") { TransactionsScreen(vm) }
            composable("analysis") { AnalysisScreen(vm) }
            composable("plans") { PlansScreen(vm) }
            composable("obligations") { ObligationsScreen(vm, onEdit = { id -> nav.navigate("obl/$id") }) }
            composable("obl/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                ObligationEditScreen(vm, entry.arguments?.getLong("id") ?: 0L, onBack = { nav.popBackStack() })
            }
            composable("alerts") { AlertsScreen(vm, onBack = { nav.popBackStack() }) }
            composable("settings") { SettingsScreen(vm, onBack = { nav.popBackStack() }) }
        }
    }
}
