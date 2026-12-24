package dev.pukan.metroprague.ui.screens.home

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pukan.metroprague.R
import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.model.Line
import dev.pukan.metroprague.ui.model.DepartureDisplay
import dev.pukan.metroprague.ui.model.FollowingDepartureDisplay
import dev.pukan.metroprague.ui.model.label
import dev.pukan.metroprague.ui.theme.MetroPragueTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onRemoveFavorite: (FavoriteKey) -> Unit,
    onNavigateToSearch: () -> Unit,
    modifier: Modifier = Modifier,
    onUndoRemoveFavorite: (FavoriteKey) -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val currentOnRemoveFavorite by rememberUpdatedState(onRemoveFavorite)
    val currentOnUndoRemoveFavorite by rememberUpdatedState(onUndoRemoveFavorite)
    val removeActionLabel = stringResource(R.string.favorite_remove)
    val undoLabel = stringResource(R.string.favorite_removed_undo)

    Scaffold(
        modifier = modifier.testTag("HomeScreen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                modifier = Modifier.testTag("HomeTopAppBar"),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ShortNavigationBarDefaults.containerColor,
                    scrolledContainerColor = ShortNavigationBarDefaults.containerColor,
                ),
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                        .consumeWindowInsets(contentPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
            uiState.favorites.isEmpty() -> {
                HomeEmptyState(
                    onNavigateToSearch = onNavigateToSearch,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                        .consumeWindowInsets(contentPadding),
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                        .consumeWindowInsets(contentPadding),
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = uiState.favorites,
                            key = { it.favoriteTagKey() },
                            contentType = { "favorite_card" },
                        ) { favorite ->
                            val removedMessage = stringResource(
                                R.string.favorite_removed_message,
                                favorite.stationName,
                            )
                            SwipeToRemoveCard(
                                onRemove = {
                                    currentOnRemoveFavorite(favorite.key)
                                    scope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val result = snackbarHostState.showSnackbar(
                                            message = removedMessage,
                                            actionLabel = undoLabel,
                                            duration = SnackbarDuration.Short,
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            currentOnUndoRemoveFavorite(favorite.key)
                                        }
                                    }
                                },
                                removeActionLabel = removeActionLabel,
                                modifier = Modifier
                                    .animateItem()
                                    .testTag("FavoriteCard_${favorite.favoriteTagKey()}"),
                            ) {
                                FavoriteCard(favorite = favorite)
                            }
                        }
                    }
                    if (uiState.isRefreshing) {
                        LinearWavyProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .testTag("HomeRefreshIndicator"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeEmptyState(
    onNavigateToSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.home_empty_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = stringResource(R.string.home_empty_body),
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = onNavigateToSearch,
            modifier = Modifier.padding(top = 24.dp),
        ) {
            Text(stringResource(R.string.home_empty_action))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FavoriteCard(
    favorite: FavoriteCardUiState,
    modifier: Modifier = Modifier,
) {
    val isTimeValue = favorite.nextDeparture is DepartureDisplay.Countdown ||
        favorite.nextDeparture is DepartureDisplay.Now ||
        favorite.nextDeparture is DepartureDisplay.AtTime

    Card(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = favorite.stationName,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color(favorite.lineColorHex)),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.line_label, favorite.lineLetter),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Text(
                    text = stringResource(R.string.direction_toward, favorite.terminusName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (isTimeValue) {
                    Text(
                        text = favorite.nextDeparture.label(),
                        modifier = Modifier.testTag("FavoriteNextDeparture_${favorite.favoriteTagKey()}"),
                        style = MaterialTheme.typography.headlineMediumEmphasized.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                    )
                } else {
                    Text(
                        text = favorite.nextDeparture.label(),
                        modifier = Modifier
                            .widthIn(max = 136.dp)
                            .testTag("FavoriteNextDeparture_${favorite.favoriteTagKey()}"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                    )
                }
                favorite.followingDeparture?.let { following ->
                    Text(
                        text = stringResource(R.string.home_following_departure, following.label()),
                        modifier = Modifier.testTag("FavoriteFollowingDeparture_${favorite.favoriteTagKey()}"),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

private fun FavoriteCardUiState.favoriteTagKey(): String =
    "${key.stationId}-${key.line}-${key.terminusStationId}"

@Composable
fun HomeScreenRoute(
    onNavigateToSearch: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.onScreenEntered()
        onStopOrDispose {}
    }
    HomeScreen(
        uiState = uiState,
        onRemoveFavorite = viewModel::onRemoveFavorite,
        onNavigateToSearch = onNavigateToSearch,
        onUndoRemoveFavorite = viewModel::onUndoRemoveFavorite,
    )
}

private val previewFavorite = FavoriteCardUiState(
    key = FavoriteKey("muzeum", Line.A, "depo-hostivar"),
    stationName = "Muzeum",
    lineLetter = "A",
    lineColorHex = Line.A.colorHex,
    terminusName = "Depo Hostivař",
    nextDeparture = DepartureDisplay.Countdown(minutes = 3, seconds = 21),
    followingDeparture = FollowingDepartureDisplay.InMinutes(7),
)

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun HomeScreenEmptyLightPreview() {
    MetroPragueTheme(dynamicColor = false) {
        HomeScreen(HomeUiState(isLoading = false), {}, {})
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeScreenEmptyDarkPreview() {
    MetroPragueTheme(darkTheme = true, dynamicColor = false) {
        HomeScreen(HomeUiState(isLoading = false), {}, {})
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun HomeScreenPopulatedLightPreview() {
    MetroPragueTheme(dynamicColor = false) {
        HomeScreen(HomeUiState(isLoading = false, favorites = listOf(previewFavorite)), {}, {})
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeScreenPopulatedDarkPreview() {
    MetroPragueTheme(darkTheme = true, dynamicColor = false) {
        HomeScreen(HomeUiState(isLoading = false, favorites = listOf(previewFavorite)), {}, {})
    }
}
