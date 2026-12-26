package com.ananya.swipespace.ui.deck

import com.ananya.swipespace.data.media.MediaFilter
import com.ananya.swipespace.testutil.FakeDecisionRepository
import com.ananya.swipespace.domain.Decision
import com.ananya.swipespace.testutil.FakeMediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeckViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(media: FakeMediaRepository, decisions: FakeDecisionRepository = FakeDecisionRepository()) =
        DeckViewModel(media, decisions, MediaFilter.All)

    @Test fun showsLargestFirst() = runTest {
        val deck = vm(FakeMediaRepository(100, 900, 500)).state.value.deck
        assertEquals(listOf(900L, 500L, 100L), deck.queue.map { it.sizeBytes })
    }

    @Test fun swipesAreSaved_andUndoForgetsThem() = runTest {
        val decisions = FakeDecisionRepository()
        val vm = vm(FakeMediaRepository(300, 200, 100), decisions)
        vm.decide(Decision.Delete)
        vm.decide(Decision.Keep)
        assertEquals(setOf(1L, 2L), decisions.decidedIds())

        vm.undo()
        assertEquals(setOf(1L), decisions.decidedIds())
        assertEquals(2L, vm.state.value.deck.current?.id)
    }

    @Test fun decidedFiles_areNotShownAgain_inANewSession() = runTest {
        val media = FakeMediaRepository(300, 200, 100)
        val decisions = FakeDecisionRepository()
        vm(media, decisions).apply { decide(Decision.Keep); decide(Decision.Delete) }

        val second = vm(media, decisions)
        assertEquals(listOf(3L), second.state.value.deck.queue.map { it.id })
    }

    @Test fun pagesPastDecidedFiles_andHandlesThousandsOfItems() = runTest {
        // 2,000 files; the 120 largest were already decided, so the first pages are skipped.
        val media = FakeMediaRepository(*LongArray(2_000) { 10_000L - it })
        val decisions = FakeDecisionRepository()
        val first = vm(media, decisions)
        repeat(120) { first.decide(Decision.Keep) }

        val second = vm(media, decisions)
        val queue = second.state.value.deck.queue
        assertEquals(121L, queue.first().id)
        assertTrue(queue.size < 200) // only a small buffer is held in memory
    }

    @Test fun swipingThroughEverything_finishes() = runTest {
        val vm = vm(FakeMediaRepository(*LongArray(75) { 1000L - it }))
        repeat(75) { vm.decide(Decision.Delete) }
        val s = vm.state.value
        assertNull(s.deck.current)
        assertTrue(s.finished)
        assertEquals(75, s.deck.totals.markedCount)
    }

    @Test fun emptyGallery_finishesImmediately() = runTest {
        val s = vm(FakeMediaRepository()).state.value
        assertTrue(s.finished)
        assertEquals(0, s.deck.totals.markedCount)
    }

    @Test fun resetKept_bringsKeptFilesBack_butNotMarkedOnes() = runTest {
        val media = FakeMediaRepository(300, 200, 100)
        val decisions = FakeDecisionRepository()
        val vm = vm(media, decisions)
        vm.decide(Decision.Keep) // 1
        vm.decide(Decision.Delete) // 2
        vm.decide(Decision.Keep) // 3
        assertTrue(vm.state.value.finished)

        vm.resetKept()
        assertEquals(listOf(1L, 3L), vm.state.value.deck.queue.map { it.id })
    }

    @Test fun fileDeletedByAnotherApp_disappearsOnResume() = runTest {
        val media = FakeMediaRepository(300, 200, 100)
        val vm = vm(media)
        vm.onResume(forceReload = false) // first resume is ignored (screen just opened)
        media.deleteExternally(1)
        vm.onResume(forceReload = false)
        assertEquals(listOf(2L, 3L), vm.state.value.deck.queue.map { it.id })
    }
}
