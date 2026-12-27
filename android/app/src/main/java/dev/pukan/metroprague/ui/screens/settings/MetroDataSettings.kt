package dev.pukan.metroprague.ui.screens.settings

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.pukan.metroprague.R
import dev.pukan.metroprague.domain.repository.MetroDataStatus
import dev.pukan.metroprague.domain.repository.MetroReloadError
import dev.pukan.metroprague.ui.theme.MetroPragueTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MetroDataSettings(
    status: MetroDataStatus,
    onReload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = translationResources()
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.settings_metro_data), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.settings_data_description), style = MaterialTheme.typography.bodyMedium)
            val reloadedAtMillis = status.reloadedAtMillis
            if (reloadedAtMillis == null) {
                Text(stringResource(R.string.settings_data_not_loaded))
            } else {
                Text(stringResource(
                    R.string.settings_data_counts,
                    resources.getQuantityString(
                        R.plurals.settings_data_station_count,
                        status.stationCount,
                        status.stationCount,
                    ),
                    resources.getQuantityString(
                        R.plurals.settings_data_departure_count,
                        status.departureCount,
                        status.departureCount,
                    ),
                ))
                Text(stringResource(
                    R.string.settings_data_last_reload,
                    formatReloadTime(LocalContext.current, resources, reloadedAtMillis),
                ))
            }
            if (status.isReloading) {
                val message = if (status.totalStations == 0) {
                    stringResource(R.string.settings_data_loading_catalogue)
                } else {
                    resources.getQuantityString(
                        R.plurals.settings_data_loading_boards,
                        status.totalStations,
                        status.completedStations,
                        status.totalStations,
                    )
                }
                Text(message, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                if (status.totalStations == 0) {
                    LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else {
                    LinearWavyProgressIndicator(
                        progress = { status.completedStations.toFloat() / status.totalStations },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            status.error?.let { error ->
                val resource = when (error) {
                    MetroReloadError.Authentication -> R.string.settings_data_auth_error
                    MetroReloadError.RateLimited -> R.string.settings_data_rate_error
                    MetroReloadError.NetworkOrData -> R.string.settings_data_reload_error
                }
                Text(
                    stringResource(resource),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (!status.canReload) Text(stringResource(R.string.settings_data_reload_unavailable))
            Button(onClick = onReload, enabled = status.canReload && !status.isReloading) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.padding(end = ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.settings_data_reload))
            }
        }
    }
}

/**
 * Resources whose locale matches the translation on screen. When Android falls back to English for
 * an unsupported language, the configuration keeps that language, and plurals, numbers, and dates
 * would otherwise follow its rules inside English text.
 */
@Composable
private fun translationResources(): Resources {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val language = stringResource(R.string.resources_language)
    return remember(context, configuration, language) {
        if (configuration.locales[0].language == language) {
            context.resources
        } else {
            val translation = Configuration(configuration).apply { setLocale(Locale.forLanguageTag(language)) }
            context.createConfigurationContext(translation).resources
        }
    }
}

/** Uses the locale of [resources] and the 12/24-hour setting of the device. */
private fun formatReloadTime(context: Context, resources: Resources, millis: Long): String {
    val locale = resources.configuration.locales[0]
    val skeleton = if (DateFormat.is24HourFormat(context)) "yMMMdHm" else "yMMMdhm"
    return SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(Date(millis))
}

@Preview(showBackground = true)
@Composable
private fun MetroDataSettingsPreview() {
    MetroPragueTheme(dynamicColor = false) {
        MetroDataSettings(
            status = MetroDataStatus(canReload = true, isReloading = true, completedStations = 20, totalStations = 58),
            onReload = {},
        )
    }
}
