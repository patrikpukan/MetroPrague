package dev.pukan.metroprague

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.pukan.metroprague.data.repository.MetroDataAutoReloader
import dev.pukan.metroprague.ui.screens.MainScreen
import dev.pukan.metroprague.ui.theme.AppThemeViewModel
import dev.pukan.metroprague.ui.theme.MetroPragueTheme
import dev.pukan.metroprague.ui.theme.resolveTheme
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var metroDataAutoReloader: MetroDataAutoReloader

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            // Polls only while the app is visible; leaving it stops waiting for the next reload.
            repeatOnLifecycle(Lifecycle.State.STARTED) { metroDataAutoReloader.run() }
        }
        setContent {
            val appThemeViewModel: AppThemeViewModel = hiltViewModel()
            val themePreference by appThemeViewModel.themePreference.collectAsStateWithLifecycle()
            val darkTheme = resolveTheme(themePreference, isSystemInDarkTheme())

            MetroPragueTheme(darkTheme = darkTheme) {
                MainScreen()
            }
        }
    }
}
