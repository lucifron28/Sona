package com.example.sona.playback

fun <T> List<T>.moveItem(fromIndex: Int, toIndex: Int): List<T> {
    if (fromIndex !in indices || toIndex !in indices || fromIndex == toIndex) return this

    return toMutableList().apply {
        val item = removeAt(fromIndex)
        add(toIndex, item)
    }
}

fun <T> List<T>.removeIndex(index: Int): List<T> {
    if (index !in indices) return this

    return toMutableList().apply {
        removeAt(index)
    }
}

internal fun <T> List<T>.insertItem(index: Int, item: T): List<T> =
    toMutableList().apply {
        add(index.coerceIn(0, size), item)
    }

internal sealed interface QueueInsertionPlan {
    data class Insert(val index: Int) : QueueInsertionPlan
    data class Move(val fromIndex: Int, val toIndex: Int) : QueueInsertionPlan
    data object NoOp : QueueInsertionPlan
}

internal fun <T> List<T>.planPlayNext(
    item: T,
    currentIndex: Int,
    sameItem: (T, T) -> Boolean = { a, b -> a == b },
): QueueInsertionPlan {
    if (isEmpty()) return QueueInsertionPlan.Insert(0)

    val safeCurrent = currentIndex.coerceIn(0, lastIndex)
    val existingIndex = indexOfFirst { sameItem(it, item) }
    if (existingIndex < 0) return QueueInsertionPlan.Insert(safeCurrent + 1)
    if (existingIndex == safeCurrent || existingIndex == safeCurrent + 1) {
        return QueueInsertionPlan.NoOp
    }

    val targetIndex = if (existingIndex < safeCurrent) safeCurrent else safeCurrent + 1
    return QueueInsertionPlan.Move(fromIndex = existingIndex, toIndex = targetIndex)
}

internal fun <T> List<T>.planAddToQueue(
    item: T,
    currentIndex: Int,
    sameItem: (T, T) -> Boolean = { a, b -> a == b },
): QueueInsertionPlan {
    if (isEmpty()) return QueueInsertionPlan.Insert(0)

    val safeCurrent = currentIndex.coerceIn(0, lastIndex)
    val existingIndex = indexOfFirst { sameItem(it, item) }
    if (existingIndex < 0) return QueueInsertionPlan.Insert(size)
    if (existingIndex == safeCurrent || existingIndex == lastIndex) {
        return QueueInsertionPlan.NoOp
    }

    return QueueInsertionPlan.Move(fromIndex = existingIndex, toIndex = lastIndex)
}
