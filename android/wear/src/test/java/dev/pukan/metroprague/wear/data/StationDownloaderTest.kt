package dev.pukan.metroprague.wear.data

import dev.pukan.metroprague.domain.repository.MetroDataRepository
import dev.pukan.metroprague.domain.repository.MetroDataStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StationDownloaderTest {
    @Test
    fun `a download waits for a running one instead of being dropped`() = runTest {
        val widgetDownload = CompletableDeferred<Unit>()
        val downloaded = mutableListOf<Set<String>>()
        val downloader = StationDownloader(
            object : MetroDataRepository {
                private var isBusy = false
                override val status = emptyFlow<MetroDataStatus>()
                override suspend fun reload() = Unit

                // Ignores overlapping calls, as the real repository does.
                override suspend fun refreshStations(stationIds: Set<String>) {
                    if (isBusy) return
                    isBusy = true
                    if (downloaded.isEmpty()) widgetDownload.await()
                    downloaded += stationIds
                    isBusy = false
                }
            },
        )

        launch { downloader.download(setOf("a")) }
        runCurrent()
        launch { downloader.download(setOf("a", "b", "c")) }
        runCurrent()
        assertEquals(emptyList<Set<String>>(), downloaded)

        widgetDownload.complete(Unit)
        runCurrent()
        assertEquals(listOf(setOf("a"), setOf("a", "b", "c")), downloaded)
    }
}
