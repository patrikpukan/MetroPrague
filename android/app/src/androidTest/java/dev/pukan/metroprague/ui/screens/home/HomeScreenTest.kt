package dev.pukan.metroprague.ui.screens.home

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.model.Line
import dev.pukan.metroprague.ui.model.DepartureDisplay
import dev.pukan.metroprague.ui.model.FollowingDepartureDisplay
import dev.pukan.metroprague.ui.theme.MetroPragueTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class HomeScreenTest {

    @Test
    fun loadingState_displaysSmallAppBarWithAppName() = runComposeUiTest {
        setContent {
            MetroPragueTheme {
                HomeScreen(
                    uiState = HomeUiState(isLoading = true),
                    onRemoveFavorite = {},
                    onNavigateToSearch = {},
                )
            }
        }

        onNodeWithTag("HomeTopAppBar").assertIsDisplayed()
        onNodeWithText("MetroPrague").assertIsDisplayed()
    }

    @Test
    fun emptyState_rendersMessageAndActionNavigates() = runComposeUiTest {
        var navigated = false
        setContent {
            MetroPragueTheme {
                HomeScreen(
                    uiState = HomeUiState(isLoading = false),
                    onRemoveFavorite = {},
                    onNavigateToSearch = { navigated = true },
                )
            }
        }

        onNodeWithTag("HomeTopAppBar").assertIsDisplayed()
        onNodeWithText("MetroPrague").assertIsDisplayed()
        onNodeWithText("No favorites yet").assertIsDisplayed()
        onNodeWithText("Search stations").performClick()

        assertTrue(navigated)
    }

    @Test
    fun populatedState_rendersCountdownAndFollowingDepartureWithoutStarButton() = runComposeUiTest {
        val key = FavoriteKey("muzeum", Line.A, "depo-hostivar")
        setContent {
            MetroPragueTheme {
                HomeScreen(
                    uiState = HomeUiState(
                        isLoading = false,
                        favorites = listOf(
                            favorite(
                                key = key,
                                stationName = "Muzeum",
                                terminusName = "Depo Hostivař",
                                nextDeparture = DepartureDisplay.Countdown(minutes = 25, seconds = 21),
                                followingDeparture = FollowingDepartureDisplay.InMinutes(2),
                            ),
                        ),
                    ),
                    onRemoveFavorite = {},
                    onNavigateToSearch = {},
                )
            }
        }

        onNodeWithTag("HomeTopAppBar").assertIsDisplayed()
        onNodeWithText("MetroPrague").assertIsDisplayed()
        onNodeWithText("25:21").assertIsDisplayed()
        onNodeWithText("Next: 2 min").assertIsDisplayed()
        onAllNodesWithContentDescription("Remove from favorites").assertCountEquals(0)

        val customActions = onNodeWithTag("FavoriteCard_muzeum-A-depo-hostivar")
            .fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
        assertTrue(customActions.any { it.label == "Remove from favorites" })
    }

    @Test
    fun populatedState_swipingRightRemovesExactKeyAndUndoRestoresIt() = runComposeUiTest {
        val firstKey = FavoriteKey("muzeum", Line.A, "depo-hostivar")
        val secondKey = FavoriteKey("florenc", Line.B, "zlicin")
        var removedKey: FavoriteKey? = null
        var undoneKey: FavoriteKey? = null
        setContent {
            MetroPragueTheme {
                HomeScreen(
                    uiState = HomeUiState(
                        isLoading = false,
                        favorites = listOf(
                            favorite(firstKey, "Muzeum", "Depo Hostivař"),
                            favorite(secondKey, "Florenc", "Zličín"),
                        ),
                    ),
                    onRemoveFavorite = { removedKey = it },
                    onNavigateToSearch = {},
                    onUndoRemoveFavorite = { undoneKey = it },
                )
            }
        }

        onNodeWithTag("FavoriteCard_muzeum-A-depo-hostivar")
            .assertIsDisplayed()
            .performTouchInput { swipeRight() }
        waitForIdle()

        assertEquals(firstKey, removedKey)
        onNodeWithText("Removed Muzeum").assertIsDisplayed()
        onNodeWithText("Undo").assertIsDisplayed().performClick()
        waitForIdle()

        assertEquals(firstKey, undoneKey)
    }

    @Test
    fun populatedState_swipeLeftAndShortSwipeRightDoNotRemoveFavorite() = runComposeUiTest {
        val key = FavoriteKey("muzeum", Line.A, "depo-hostivar")
        var removedKey: FavoriteKey? = null
        setContent {
            MetroPragueTheme {
                HomeScreen(
                    uiState = HomeUiState(
                        isLoading = false,
                        favorites = listOf(favorite(key, "Muzeum", "Depo Hostivař")),
                    ),
                    onRemoveFavorite = { removedKey = it },
                    onNavigateToSearch = {},
                )
            }
        }

        onNodeWithTag("FavoriteCard_muzeum-A-depo-hostivar").performTouchInput {
            swipeLeft()
        }
        waitForIdle()
        assertNull(removedKey)

        onNodeWithTag("FavoriteCard_muzeum-A-depo-hostivar").performTouchInput {
            swipeRight(startX = left + 10f, endX = left + width * 0.20f, durationMillis = 300L)
        }
        waitForIdle()
        assertNull(removedKey)
    }

    private fun favorite(
        key: FavoriteKey,
        stationName: String,
        terminusName: String,
        nextDeparture: DepartureDisplay = DepartureDisplay.Countdown(minutes = 2, seconds = 5),
        followingDeparture: FollowingDepartureDisplay? = FollowingDepartureDisplay.InMinutes(6),
    ) = FavoriteCardUiState(
        key = key,
        stationName = stationName,
        lineLetter = key.line.name,
        lineColorHex = key.line.colorHex,
        terminusName = terminusName,
        nextDeparture = nextDeparture,
        followingDeparture = followingDeparture,
    )
}
