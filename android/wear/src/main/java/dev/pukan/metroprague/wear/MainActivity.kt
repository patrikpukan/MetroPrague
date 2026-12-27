package dev.pukan.metroprague.wear

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.compose.foundation.AmbientTickEffect
import androidx.wear.compose.foundation.LocalAmbientModeManager
import dagger.hilt.android.AndroidEntryPoint
import dev.pukan.metroprague.wear.ui.FavoritesScreen
import dev.pukan.metroprague.wear.ui.FavoritesViewModel
import dev.pukan.metroprague.wear.ui.WearAppRoot
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: FavoritesViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.keepFresh() }
        }
        setContent {
            WearAppRoot {
                LocalAmbientModeManager.current?.AmbientTickEffect { viewModel.onAmbientTick() }
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                FavoritesScreen(
                    uiState = uiState,
                    onRefresh = viewModel::onRefresh,
                    onOpenWidgetStation = { startActivity(Intent(this, WidgetStationActivity::class.java)) },
                )
            }
        }
    }
}
