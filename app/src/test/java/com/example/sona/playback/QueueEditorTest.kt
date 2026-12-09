package com.example.sona.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueEditorTest {
    @Test
    fun moveItem_movesItemToTargetIndex() {
        assertEquals(
            listOf("B", "C", "A", "D"),
            listOf("A", "B", "C", "D").moveItem(fromIndex = 0, toIndex = 2),
        )
    }

    @Test
    fun moveItem_ignoresInvalidIndex() {
        val queue = listOf("A", "B")

        assertEquals(queue, queue.moveItem(fromIndex = 3, toIndex = 0))
    }

    @Test
    fun removeIndex_removesItemAtIndex() {
        assertEquals(
            listOf("A", "C"),
            listOf("A", "B", "C").removeIndex(1),
        )
    }

    @Test
    fun insertItem_restoresRemovedItemAtOriginalPosition() {
        assertEquals(
            listOf("A", "B", "C"),
            listOf("A", "C").insertItem(index = 1, item = "B"),
        )
    }

    @Test
    fun planPlayNext_insertsAfterCurrentItemWhenAbsent() {
        assertEquals(
            QueueInsertionPlan.Insert(2),
            listOf("A", "B", "C").planPlayNext(item = "D", currentIndex = 1),
        )
        assertEquals(
            QueueInsertionPlan.Insert(0),
            emptyList<String>().planPlayNext(item = "A", currentIndex = -1),
        )
    }

    @Test
    fun planPlayNext_movesExistingItemAfterCurrentWithoutDuplicating() {
        assertEquals(
            QueueInsertionPlan.Move(fromIndex = 0, toIndex = 2),
            listOf("A", "B", "C", "D").planPlayNext(item = "A", currentIndex = 2),
        )
        assertEquals(
            QueueInsertionPlan.Move(fromIndex = 3, toIndex = 1),
            listOf("A", "B", "C", "D").planPlayNext(item = "D", currentIndex = 0),
        )
        assertEquals(
            QueueInsertionPlan.NoOp,
            listOf("A", "B", "C").planPlayNext(item = "B", currentIndex = 0),
        )
        assertEquals(
            QueueInsertionPlan.NoOp,
            listOf("A", "B", "C").planPlayNext(item = "A", currentIndex = 0),
        )
    }

    @Test
    fun planAddToQueue_appendsNewItemAndMovesNonCurrentExistingToEnd() {
        assertEquals(
            QueueInsertionPlan.Insert(2),
            listOf("A", "B").planAddToQueue(item = "C", currentIndex = 0),
        )
        assertEquals(
            QueueInsertionPlan.Move(fromIndex = 1, toIndex = 2),
            listOf("A", "B", "C").planAddToQueue(item = "B", currentIndex = 0),
        )
        assertEquals(
            QueueInsertionPlan.NoOp,
            listOf("A", "B", "C").planAddToQueue(item = "A", currentIndex = 0),
        )
        assertEquals(
            QueueInsertionPlan.NoOp,
            listOf("A", "B", "C").planAddToQueue(item = "C", currentIndex = 0),
        )
    }
}
