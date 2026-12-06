package com.hesabaty.app.ui

import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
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
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.verticalScroll
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hesabaty.app.logic.Prefs
import com.hesabaty.app.ui.screens.AccountsScreen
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
    /** كل ما التطبيق يتفتح بيراجع رسائل آخر 3 أيام، عشان لو أي رسالة فاتت تتسجل والرصيد يتحدث */
    override fun onResume() {
        super.onResume()
        val ok = androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_SMS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!ok || !Prefs.setupDone(this)) return
        val app = applicationContext
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                com.hesabaty.app.sms.SmsImporter.importRecent(app, days = 3, live = true)
            } catch (e: Exception) {
                com.hesabaty.app.HesabatyApp.saveCrash(app, e)
            }
        }
    }

    /** صفحة بسيطة من غير Compose بتعرض سبب آخر قفلة */
    private fun showCrash(file: java.io.File) {
        val text = file.readText()
        val pad = (16 * resources.displayMetrics.density).toInt()
        val layout = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        layout.addView(android.widget.TextView(this).apply {
            this.text = "التطبيق قفل المرة اللي فاتت. اضغط «نسخ الخطأ» وابعته لـ Claude."
            textSize = 18f
        })
        layout.addView(android.widget.Button(this).apply {
            this.text = "نسخ الخطأ"
            setOnClickListener {
                val cm = getSystemService(android.content.ClipboardManager::class.java)
                cm.setPrimaryClip(android.content.ClipData.newPlainText("crash", text))
                android.widget.Toast.makeText(this@MainActivity, "اتنسخ", android.widget.Toast.LENGTH_SHORT).show()
            }
        })
        layout.addView(android.widget.Button(this).apply {
            this.text = "امسح الخطأ وافتح التطبيق"
            setOnClickListener { file.delete(); recreate() }
        })
        layout.addView(android.widget.TextView(this).apply {
            this.text = text
            textSize = 11f
            setTextIsSelectable(true)
            textDirection = android.view.View.TEXT_DIRECTION_LTR
        })
        setContentView(android.widget.ScrollView(this).apply { addView(layout) })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val crashFile = java.io.File(filesDir, com.hesabaty.app.HesabatyApp.CRASH_FILE)
        if (crashFile.exists()) {
            showCrash(crashFile)
            return
        }
        setContent {
            HesabatyTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Root()
                }
            }
        }
    }
}

@Composable
private fun CrashScreen(text: String, onContinue: () -> Unit) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    androidx.compose.foundation.layout.Column(
        Modifier.padding(20.dp).androidx_verticalScroll(),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
    ) {
        Text("التطبيق قفل المرة اللي فاتت", fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        Text("اضغط «نسخ الخطأ» وابعته لـ Claude عشان يصلّحه.", fontSize = 14.sp, color = C.Muted)
        androidx.compose.material3.Button(
            onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(text)) },
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = C.Green)
        ) { Text("نسخ الخطأ") }
        androidx.compose.material3.OutlinedButton(onClick = onContinue) { Text("كمّل وافتح التطبيق") }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(text, fontSize = 11.sp, color = C.Ink)
        }
    }
}

@Composable
private fun Modifier.androidx_verticalScroll(): Modifier =
    this.then(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()))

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
            composable("settings") { SettingsScreen(vm, onBack = { nav.popBackStack() }, onAccounts = { nav.navigate("accounts") }) }
            composable("accounts") { AccountsScreen(vm, onBack = { nav.popBackStack() }) }
        }
    }
}
