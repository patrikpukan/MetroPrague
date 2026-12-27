package dev.pukan.metroprague.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.wear.data.WidgetStationRepository
import dev.pukan.metroprague.wear.ui.WearAppRoot
import dev.pukan.metroprague.wear.ui.WidgetStationScreen
import dev.pukan.metroprague.wear.widget.WidgetRefresher
import javax.inject.Inject
import kotlinx.coroutines.launch

/** The widget's setting. An activity of its own, because the system's widget editor opens it too. */
@AndroidEntryPoint
class WidgetStationActivity : ComponentActivity() {
    @Inject
    lateinit var widgetStationRepository: WidgetStationRepository

    @Inject
    lateinit var widgetRefresher: WidgetRefresher

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WearAppRoot {
                val choice by widgetStationRepository.choice.collectAsStateWithLifecycle(initialValue = null)
                WidgetStationScreen(choice = choice, onSelect = ::select)
            }
        }
    }

    private fun select(key: FavoriteKey) {
        lifecycleScope.launch {
            widgetStationRepository.select(key)
            widgetRefresher.push()
            setResult(RESULT_OK)
            finish()
        }
    }
}
