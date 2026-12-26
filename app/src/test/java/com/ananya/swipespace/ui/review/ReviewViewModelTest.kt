package com.ananya.swipespace.ui.review

import com.ananya.swipespace.data.db.CountAndSize
import com.ananya.swipespace.data.db.DecisionStatus
import com.ananya.swipespace.domain.Decision
import com.ananya.swipespace.testutil.FakeDecisionRepository
import com.ananya.swipespace.testutil.FakeMediaRepository
import com.ananya.swipespace.testutil.item
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val a = item(1, 3_000)
    private val b = item(2, 2_000)
    private val c = item(3, 1_000)

    private suspend fun markedRepo() = FakeDecisionRepository().apply {
        record(a, Decision.Delete)
        record(b, Decision.Delete)
        record(c, Decision.Keep)
    }

    @Test fun totals_countOnlyMarkedFiles() = runTest {
        val decisions = markedRepo()
        ReviewViewModel(decisions, FakeMediaRepository(listOf(a, b, c)))
        assertEquals(CountAndSize(2, 5_000), decisions.markedTotals().first())
    }

    @Test fun rescue_makesFileKept_andUndoMarksItAgain() = runTest {
        val decisions = markedRepo()
        val vm = ReviewViewModel(decisions, FakeMediaRepository(listOf(a, b, c)))

        vm.rescue(a)
        assertEquals(DecisionStatus.KEPT, decisions.statusOf(1))
        assertEquals(CountAndSize(1, 2_000), decisions.markedTotals().first())
        assertEquals(a, vm.lastRescued.value)

        vm.undoRescue()
        assertEquals(DecisionStatus.MARKED, decisions.statusOf(1))
        assertNull(vm.lastRescued.value)
    }

    @Test fun rescuedFile_isStillDecided_soTheDeckWontShowItAgain() = runTest {
        val decisions = markedRepo()
        ReviewViewModel(decisions, FakeMediaRepository(listOf(a, b, c))).rescue(a)
        assertEquals(true, 1L in decisions.decidedIds())
    }

    @Test fun markedFilesDeletedElsewhere_areForgotten() = runTest {
        val decisions = markedRepo()
        // b was deleted by another app: it's no longer in the gallery.
        ReviewViewModel(decisions, FakeMediaRepository(listOf(a, c)))
        assertEquals(listOf(1L), decisions.markedIds())
        assertEquals(CountAndSize(1, 3_000), decisions.markedTotals().first())
        assertEquals(DecisionStatus.KEPT, decisions.statusOf(3)) // kept files are left alone
    }
}
