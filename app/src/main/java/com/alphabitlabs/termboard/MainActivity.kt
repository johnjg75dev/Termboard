package com.alphabitlabs.termboard

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.alphabitlabs.termboard.ui.settings.AboutScreen
import com.alphabitlabs.termboard.ui.settings.AgentSettingsScreen
import com.alphabitlabs.termboard.ui.settings.CustomLayoutEditorScreen
import com.alphabitlabs.termboard.ui.settings.CustomLayoutsScreen
import com.alphabitlabs.termboard.ui.settings.MacroStudioScreen
import com.alphabitlabs.termboard.ui.settings.SettingsScreen
import com.alphabitlabs.termboard.ui.settings.SettingsViewModel
import com.alphabitlabs.termboard.ui.settings.SetupScreen
import com.alphabitlabs.termboard.ui.settings.SnippetsScreen
import com.alphabitlabs.termboard.ui.settings.SymbolsScreen
import com.alphabitlabs.termboard.ui.settings.ThemeScreen
import com.alphabitlabs.termboard.ui.settings.TypePadScreen
import com.alphabitlabs.termboard.ui.theme.TermboardTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    companion object {
        /** Legacy extra: open the type pad so the keyboard can be shown. */
        const val EXTRA_OPEN_KEYBOARD = "com.alphabitlabs.termboard.OPEN_KEYBOARD"

        /** Open the type pad — used when the host app has no text field to focus. */
        const val EXTRA_OPEN_TYPEPAD = "com.alphabitlabs.termboard.OPEN_TYPEPAD"

        /** Open the AI assistant settings — used by the keyboard's AI key. */
        const val EXTRA_OPEN_AGENT = "com.alphabitlabs.termboard.OPEN_AGENT"
    }

    /** Set by the notification / IME; consumed by the composable once navigation exists. */
    private val pendingRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingRoute.value = routeFrom(intent)
        setContent {
            val vm: SettingsViewModel = viewModel()
            val ui by vm.uiState.collectAsStateWithLifecycle()
            TermboardTheme(darkTheme = ui.darkTheme) {
                val nav = rememberNavController()
                LaunchedEffect(pendingRoute.value) {
                    val route = pendingRoute.value ?: return@LaunchedEffect
                    pendingRoute.value = null
                    if (nav.currentDestination?.route != route) nav.navigate(route)
                }
                NavHost(navController = nav, startDestination = "settings") {
                    composable("settings") {
                        SettingsScreen(vm = vm, onNavigate = { nav.navigate(it) })
                    }
                    composable("setup") { SetupScreen(onBack = { nav.popBackStack() }) }
                    composable("themes") { ThemeScreen(vm = vm, onBack = { nav.popBackStack() }) }
                    composable("symbols") { SymbolsScreen(vm = vm, onBack = { nav.popBackStack() }) }
                    composable("snippets") { SnippetsScreen(vm = vm, onBack = { nav.popBackStack() }) }
                    composable("typepad") { TypePadScreen(onBack = { nav.popBackStack() }) }
                    composable("layouts") {
                        CustomLayoutsScreen(
                            vm = vm,
                            onBack = { nav.popBackStack() },
                            onEdit = { id -> nav.navigate("layoutEditor/$id") },
                            onMacros = { nav.navigate("macros") },
                        )
                    }
                    composable("layoutEditor/{layoutId}") { entry ->
                        CustomLayoutEditorScreen(
                            layoutId = entry.arguments?.getString("layoutId").orEmpty(),
                            vm = vm,
                            onBack = { nav.popBackStack() },
                        )
                    }
                    composable("macros") { MacroStudioScreen(vm = vm, onBack = { nav.popBackStack() }) }
                    composable("agent") { AgentSettingsScreen(vm = vm, onBack = { nav.popBackStack() }) }
                    composable("about") { AboutScreen(onBack = { nav.popBackStack() }) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        routeFrom(intent)?.let { pendingRoute.value = it }
    }

    /** Which screen an external extra asks for, if any. */
    private fun routeFrom(intent: Intent?): String? {
        if (intent == null) return null
        return when {
            intent.getBooleanExtra(EXTRA_OPEN_AGENT, false) -> "agent"
            intent.getBooleanExtra(EXTRA_OPEN_TYPEPAD, false) -> "typepad"
            intent.getBooleanExtra(EXTRA_OPEN_KEYBOARD, false) -> "typepad"
            else -> null
        }
    }
}
