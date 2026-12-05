package com.alphabitlabs.termboard

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.alphabitlabs.termboard.ui.settings.AboutScreen
import com.alphabitlabs.termboard.ui.settings.SetupScreen
import com.alphabitlabs.termboard.ui.settings.SettingsScreen
import com.alphabitlabs.termboard.ui.settings.SettingsViewModel
import com.alphabitlabs.termboard.ui.settings.SnippetsScreen
import com.alphabitlabs.termboard.ui.settings.SymbolsScreen
import com.alphabitlabs.termboard.ui.settings.ThemeScreen
import com.alphabitlabs.termboard.ui.theme.TermboardTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_KEYBOARD = "com.alphabitlabs.termboard.OPEN_KEYBOARD"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: SettingsViewModel = viewModel()
            val ui by vm.uiState.collectAsStateWithLifecycle()
            TermboardTheme(darkTheme = ui.darkTheme) {
                val nav = rememberNavController()
                NavHost(navController = nav, startDestination = "settings") {
                    composable("settings") {
                        SettingsScreen(vm = vm, onNavigate = { nav.navigate(it) })
                    }
                    composable("setup") { SetupScreen(onBack = { nav.popBackStack() }) }
                    composable("themes") { ThemeScreen(vm = vm, onBack = { nav.popBackStack() }) }
                    composable("symbols") { SymbolsScreen(vm = vm, onBack = { nav.popBackStack() }) }
                    composable("snippets") { SnippetsScreen(vm = vm, onBack = { nav.popBackStack() }) }
                    composable("about") { AboutScreen(onBack = { nav.popBackStack() }) }
                }
            }
        }
        if (intent?.getBooleanExtra(EXTRA_OPEN_KEYBOARD, false) == true) {
            // Launched from the ongoing notification: ask the system to show the IME.
            window.decorView.post {
                val imm = getSystemService(INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
                imm?.showSoftInput(window.decorView, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
            }
        }
    }
}
