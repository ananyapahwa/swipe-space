package com.ananya.swipespace.ui.largest

import com.ananya.swipespace.data.media.MediaFilter
import com.ananya.swipespace.data.media.MediaItem
import com.ananya.swipespace.data.media.MediaSummary
import com.ananya.swipespace.data.media.MediaType
import com.ananya.swipespace.data.media.PageKey
import com.ananya.swipespace.data.repo.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A pretend gallery that pages exactly like the real MediaStore query does. */
class FakeMediaRepository(sizes: List<Long>) : MediaRepository {
    private val all = sizes.mapIndexed { i, size ->
        MediaItem(
            id = (i + 1).toLong(), type = MediaType.Photo, sizeBytes = size,
            dateMillis = 0, displayName = "f$i", folder = "Camera", mimeType = "image/jpeg", durationMs = 0,
        )
    }.sortedWith(compareByDescending<MediaItem> { it.sizeBytes }.thenByDescending { it.id })

    var pageCalls = 0

    override suspend fun loadPage(filter: MediaFilter, after: PageKey?, limit: Int): List<MediaItem> {
        pageCalls++
        return all.filter {
            after == null || it.sizeBytes < after.sizeBytes || (it.sizeBytes == after.sizeBytes && it.id < after.id)
        }.take(limit)
    }

    override suspend fun summary(filter: MediaFilter) = MediaSummary(all.size, all.sumOf { it.sizeBytes })
    override suspend fun generation() = 1L
}

@OptIn(ExperimentalCoroutinesApi::class)
class LargestFilesViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun pagesThroughEverything_largestFirst_noDuplicates() = runTest {
        // 120 files, many with equal sizes, to exercise the tie-breaking in the page key.
        val repo = FakeMediaRepository(List(120) { (it % 7).toLong() * 1000 + 1 })
        val vm = LargestFilesViewModel(repo, MediaFilter.All)

        repeat(5) { vm.loadMore() }
        val items = vm.state.value.items

        assertEquals(120, items.size)
        assertEquals(120, items.map { it.id }.toSet().size)
        assertTrue(items.zipWithNext().all { (a, b) -> a.sizeBytes >= b.sizeBytes })
        assertTrue(vm.state.value.endReached)
        assertEquals(MediaSummary(120, repo.summary(MediaFilter.All).totalBytes), vm.state.value.summary)
    }

    @Test fun emptyGallery_endsImmediately() = runTest {
        val vm = LargestFilesViewModel(FakeMediaRepository(emptyList()), MediaFilter.All)
        assertTrue(vm.state.value.items.isEmpty())
        assertTrue(vm.state.value.endReached)
    }

    @Test fun loadMore_afterEnd_doesNotQueryAgain() = runTest {
        val repo = FakeMediaRepository(List(10) { 100L })
        val vm = LargestFilesViewModel(repo, MediaFilter.All)
        val calls = repo.pageCalls
        vm.loadMore()
        assertEquals(calls, repo.pageCalls)
    }
}
