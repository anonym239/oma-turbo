package de.omaturbo.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import de.omaturbo.app.ui.HomeScreen
import de.omaturbo.app.ui.ResultScreen
import de.omaturbo.app.ui.WizardScreen
import de.omaturbo.app.ui.theme.TurboTheme

class MainActivity : ComponentActivity() {
    private val vm: CleanupViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val dark = when (vm.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            DisposableEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            TurboTheme(dark = dark) { TurboApp(vm) }
        }
    }
}

@Composable
fun TurboApp(vm: CleanupViewModel) {
    when (val s = vm.screen) {
        Screen.Home -> HomeScreen(vm)
        is Screen.Wizard -> WizardScreen(vm, s.index)
        Screen.Result -> ResultScreen(vm)
    }
}
