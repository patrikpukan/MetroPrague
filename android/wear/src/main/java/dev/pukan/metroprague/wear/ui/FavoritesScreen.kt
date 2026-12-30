package dev.pukan.metroprague.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.AmbientMode
import androidx.wear.compose.foundation.LocalAmbientModeManager
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListHeaderDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.model.Line
import dev.pukan.metroprague.ui.model.DepartureDisplay
import dev.pukan.metroprague.ui.model.FollowingDepartureDisplay
import dev.pukan.metroprague.wear.R

@Composable
fun FavoritesScreen(
    uiState: FavoritesUiState,
    onRefresh: () -> Unit,
    onOpenWidgetStation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    ScreenScaffold(scrollState = columnState, modifier = modifier) { contentPadding ->
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@ScreenScaffold
        }
        TransformingLazyColumn(state = columnState, contentPadding = contentPadding) {
            item(key = "header") {
                ListHeader(
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                        .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                    transformation = SurfaceTransformation(transformationSpec),
                ) {
                    Text(
                        stringResource(
                            if (uiState.favorites.isEmpty()) R.string.favorites_empty_title else R.string.favorites_title,
                        ),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (uiState.favorites.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.favorites_empty_body),
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                items(
                    items = uiState.favorites,
                    key = { "${it.key.stationId}-${it.key.line}-${it.key.terminusStationId}" },
                ) { favorite ->
                    FavoriteCard(
                        favorite = favorite,
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = onRefresh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                        transformation = SurfaceTransformation(transformationSpec),
                    )
                }
                item(key = "widget-station") {
                    FilledTonalButton(
                        onClick = onOpenWidgetStation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                        transformation = SurfaceTransformation(transformationSpec),
                        label = { Text(stringResource(R.string.widget_station_title)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoriteCard(
    favorite: FavoriteUiState,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
) {
    val resources = LocalResources.current
    val isAmbient = LocalAmbientModeManager.current?.currentAmbientMode is AmbientMode.Ambient
    val refreshLabel = stringResource(R.string.refresh)
    val isTime = favorite.next is DepartureDisplay.Countdown ||
        favorite.next is DepartureDisplay.Now ||
        favorite.next is DepartureDisplay.AtTime

    Card(
        onClick = onRefresh,
        modifier = modifier.semantics { onClick(label = refreshLabel, action = null) },
        transformation = transformation,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LineBadge(favorite.line)
            Text(
                text = favorite.stationName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = stringResource(R.string.direction_toward, favorite.destination),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = when {
                    isRefreshing && favorite.next == DepartureDisplay.Stale -> stringResource(R.string.refreshing)
                    isAmbient -> favorite.next.ambientText(resources)
                    else -> favorite.next.text(resources)
                },
                // Numeral styles have fixed-width digits, so the countdown does not jitter.
                style = if (isTime) MaterialTheme.typography.numeralSmall else MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            favorite.following?.let { following ->
                Text(
                    text = stringResource(R.string.departure_following, following.text(resources)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

private val previewState = FavoritesUiState(
    isLoading = false,
    favorites = listOf(
        FavoriteUiState(
            key = FavoriteKey("namesti-republiky", Line.B, "cerny-most"),
            stationName = "Náměstí Republiky",
            line = Line.B,
            destination = "Černý Most",
            next = DepartureDisplay.Countdown(minutes = 2, seconds = 45),
            following = FollowingDepartureDisplay.InMinutes(6),
        ),
    ),
)

@WearPreviewDevices
@WearPreviewFontScales
@Composable
private fun FavoritesScreenPreview() {
    MaterialTheme { FavoritesScreen(previewState, onRefresh = {}, onOpenWidgetStation = {}) }
}

@WearPreviewDevices
@Composable
private fun FavoritesScreenEmptyPreview() {
    MaterialTheme { FavoritesScreen(FavoritesUiState(isLoading = false), onRefresh = {}, onOpenWidgetStation = {}) }
}
