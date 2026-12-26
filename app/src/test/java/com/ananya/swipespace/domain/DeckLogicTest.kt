package com.ananya.swipespace.domain

import com.ananya.swipespace.testutil.item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DeckLogicTest {
    private val a = item(1, 300)
    private val b = item(2, 200)
    private val c = item(3, 100)
    private val start = DeckState(queue = listOf(a, b, c))

    // --- deciding ---

    @Test fun delete_movesCardToHistory_andCountsItsSize() {
        val s = DeckLogic.decide(start, Decision.Delete)
        assertEquals(listOf(b, c), s.queue)
        assertEquals(listOf(Swipe(a, Decision.Delete)), s.history)
        assertEquals(Totals(markedCount = 1, markedBytes = 300, keptCount = 0), s.totals)
    }

    @Test fun keep_countsAsKept_notAsMarkedBytes() {
        val s = DeckLogic.decide(start, Decision.Keep)
        assertEquals(Totals(markedCount = 0, markedBytes = 0, keptCount = 1), s.totals)
    }

    @Test fun decide_onEmptyDeck_changesNothing() {
        val empty = DeckState()
        assertSame(empty, DeckLogic.decide(empty, Decision.Delete))
    }

    // --- size totals ---

    @Test fun totals_addUpOnlyMarkedFiles() {
        var s = start
        s = DeckLogic.decide(s, Decision.Delete) // 300
        s = DeckLogic.decide(s, Decision.Keep) // 200 kept
        s = DeckLogic.decide(s, Decision.Delete) // 100
        assertEquals(Totals(markedCount = 2, markedBytes = 400, keptCount = 1), s.totals)
        assertTrue(s.queue.isEmpty())
    }

    @Test fun totals_handleFilesLargerThan2GB() {
        val big = item(9, 5_000_000_000)
        val s = DeckLogic.decide(DeckState(queue = listOf(big, big.copy(id = 10))), Decision.Delete)
            .let { DeckLogic.decide(it, Decision.Delete) }
        assertEquals(10_000_000_000, s.totals.markedBytes)
    }

    // --- undo ---

    @Test fun undo_putsLastCardBackOnTop_andReversesTotals() {
        val swiped = DeckLogic.decide(DeckLogic.decide(start, Decision.Delete), Decision.Keep)
        val (undone, swipe) = DeckLogic.undo(swiped)
        assertEquals(Swipe(b, Decision.Keep), swipe)
        assertEquals(listOf(b, c), undone.queue)
        assertEquals(Totals(markedCount = 1, markedBytes = 300, keptCount = 0), undone.totals)
    }

    @Test fun undo_everything_returnsToStart() {
        var s = start
        repeat(3) { s = DeckLogic.decide(s, Decision.Delete) }
        repeat(3) { s = DeckLogic.undo(s).first }
        assertEquals(start, s)
    }

    @Test fun undo_withNoHistory_returnsNull() {
        val (s, swipe) = DeckLogic.undo(start)
        assertNull(swipe)
        assertSame(start, s)
        assertFalse(s.canUndo)
    }

    @Test fun undo_isLimitedToMaxUndo() {
        val many = DeckState(queue = (1L..150L).map { item(it, it) })
        var s = many
        repeat(150) { s = DeckLogic.decide(s, Decision.Keep) }
        assertEquals(DeckLogic.MAX_UNDO, s.history.size)
        assertEquals(150, s.totals.keptCount) // totals still count every swipe
        repeat(DeckLogic.MAX_UNDO) { s = DeckLogic.undo(s).first }
        assertFalse(s.canUndo)
    }

    // --- loading pages ---

    @Test fun append_skipsAlreadyDecidedAndDuplicates() {
        val s = DeckLogic.decide(start, Decision.Delete) // a in history
        val d = item(4, 50)
        val result = DeckLogic.append(s, listOf(a, b, d, item(5, 40)), alreadyDecided = setOf(5L))
        // a: in history; b: already queued; 5: decided earlier. Only d is new.
        assertEquals(listOf(b, c, d), result.queue)
    }

    // --- files deleted by other apps ---

    @Test fun removeMissing_dropsGoneFiles_fromQueueHistoryAndTotals() {
        val s = DeckLogic.decide(start, Decision.Delete) // a marked (300)
        val result = DeckLogic.removeMissing(s, existingIds = setOf(3L)) // a and b gone
        assertEquals(listOf(c), result.queue)
        assertTrue(result.history.isEmpty())
        assertEquals(Totals(), result.totals)
    }
}
