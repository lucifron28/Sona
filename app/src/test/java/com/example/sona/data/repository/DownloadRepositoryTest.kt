package com.example.sona.data.repository

import com.example.sona.data.dao.DownloadDao
import com.example.sona.data.entities.DownloadItemEntity
import com.example.sona.domain.model.DownloadStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadRepositoryTest {
    @Test
    fun clearFinishedHistory_removesOnlyTerminalDownloadsAndPreservesActiveOnes() = runBlocking {
        val dao = FakeDownloadDao()
        val repository = DownloadRepository(dao, now = { 100L })

        val queuedId = repository.enqueue("https://example.org/queued")
        val fetchingId = repository.enqueue("https://example.org/fetching")
        val downloadingId = repository.enqueue("https://example.org/downloading")
        val extractingId = repository.enqueue("https://example.org/extracting")
        val completedId = repository.enqueue("https://example.org/completed")
        val failedId = repository.enqueue("https://example.org/failed")
        val cancelledId = repository.enqueue("https://example.org/cancelled")

        repository.updateState(fetchingId, DownloadStatus.FETCHING_METADATA)
        repository.updateState(downloadingId, DownloadStatus.DOWNLOADING, progress = 50f)
        repository.updateState(extractingId, DownloadStatus.EXTRACTING, progress = 90f)
        repository.markCompleted(completedId, title = "Done", outputUri = "file:///music/done.m4a")
        repository.markFailed(failedId, errorMessage = "Network error")
        repository.cancelDownload(cancelledId)

        val clearedCount = repository.clearFinishedHistory()

        assertEquals(3, clearedCount)
        val remainingIds = repository.downloads.first().map { it.id }.toSet()
        assertEquals(setOf(queuedId, fetchingId, downloadingId, extractingId), remainingIds)
    }

    @Test
    fun clearFinishedHistory_whenNoTerminalDownloads_returnsZero() = runBlocking {
        val dao = FakeDownloadDao()
        val repository = DownloadRepository(dao, now = { 100L })

        val queuedId = repository.enqueue("https://example.org/queued")
        val downloadingId = repository.enqueue("https://example.org/downloading")
        repository.updateState(downloadingId, DownloadStatus.DOWNLOADING, progress = 25f)

        val clearedCount = repository.clearFinishedHistory()

        assertEquals(0, clearedCount)
        val remainingIds = repository.downloads.first().map { it.id }.toSet()
        assertEquals(setOf(queuedId, downloadingId), remainingIds)
    }

    private class FakeDownloadDao : DownloadDao {
        private var nextId = 1L
        private val items = mutableListOf<DownloadItemEntity>()
        private val state = MutableStateFlow<List<DownloadItemEntity>>(emptyList())

        override fun observeDownloads(): Flow<List<DownloadItemEntity>> =
            state.map { list -> list.sortedByDescending { it.createdAt } }

        override suspend fun getDownload(id: Long): DownloadItemEntity? =
            items.firstOrNull { it.id == id }

        override suspend fun findImportCandidates(url: String): List<DownloadItemEntity> =
            items.filter { it.url == url && it.status in REUSABLE_STATUSES }
                .sortedWith(
                    compareBy<DownloadItemEntity> { if (it.status == "COMPLETED") 1 else 0 }
                        .thenByDescending { it.createdAt }
                        .thenByDescending { it.id },
                )

        override suspend fun insertDownload(downloadItem: DownloadItemEntity): Long {
            val stored = downloadItem.copy(id = nextId++)
            items += stored
            state.value = items.toList()
            return stored.id
        }

        override suspend fun updateDownloadState(
            id: Long,
            status: String,
            title: String?,
            progress: Float,
            outputUri: String?,
            errorMessage: String?,
            diagnosticMessage: String?,
            completedAt: Long?,
        ): Int {
            val index = items.indexOfFirst { it.id == id && it.status !in FINAL_LOCKED_STATUSES }
            if (index < 0) return 0
            val current = items[index]
            items[index] = current.copy(
                status = status,
                title = title ?: current.title,
                progress = progress,
                outputUri = outputUri,
                errorMessage = errorMessage,
                diagnosticMessage = diagnosticMessage,
                completedAt = completedAt,
            )
            state.value = items.toList()
            return 1
        }

        override suspend fun updateDownloadProgress(
            id: Long,
            progress: Float,
            title: String?,
            diagnosticMessage: String?,
        ): Int {
            val index = items.indexOfFirst { it.id == id && it.status == "DOWNLOADING" }
            if (index < 0) return 0
            val current = items[index]
            items[index] = current.copy(
                progress = progress,
                title = title ?: current.title,
                diagnosticMessage = diagnosticMessage ?: current.diagnosticMessage,
            )
            state.value = items.toList()
            return 1
        }

        override suspend fun markWorkEnqueued(
            id: Long,
            workId: String,
            diagnosticMessage: String,
        ) {
            val index = items.indexOfFirst { it.id == id }
            if (index < 0) return
            val current = items[index]
            items[index] = current.copy(
                workId = workId,
                diagnosticMessage = if (current.status == "QUEUED") diagnosticMessage else current.diagnosticMessage,
            )
            state.value = items.toList()
        }

        override suspend fun cancelDownload(id: Long): Int {
            val index = items.indexOfFirst { it.id == id && it.status in IN_PROGRESS_STATUSES }
            if (index < 0) return 0
            items[index] = items[index].copy(
                status = "CANCELLED",
                errorMessage = null,
                diagnosticMessage = "Cancelled by user",
                completedAt = null,
            )
            state.value = items.toList()
            return 1
        }

        override suspend fun retryDownload(id: Long): Int {
            val index = items.indexOfFirst { it.id == id && it.status in setOf("FAILED", "CANCELLED") }
            if (index < 0) return 0
            items[index] = items[index].copy(
                status = "QUEUED",
                progress = 0f,
                workId = null,
                outputUri = null,
                errorMessage = null,
                diagnosticMessage = "Retry queued. Waiting for WorkManager.",
                completedAt = null,
            )
            state.value = items.toList()
            return 1
        }

        override suspend fun markRetryScheduled(id: Long, diagnosticMessage: String): Int {
            val index = items.indexOfFirst { it.id == id && it.status !in FINAL_LOCKED_STATUSES }
            if (index < 0) return 0
            items[index] = items[index].copy(
                status = "QUEUED",
                errorMessage = null,
                diagnosticMessage = diagnosticMessage,
            )
            state.value = items.toList()
            return 1
        }

        override suspend fun deleteTerminalDownload(id: Long): Int {
            val removed = items.removeAll { it.id == id && it.status in TERMINAL_STATUSES }
            if (!removed) return 0
            state.value = items.toList()
            return 1
        }

        override suspend fun deleteAllTerminalDownloads(): Int {
            val before = items.size
            items.removeAll { it.status in TERMINAL_STATUSES }
            val removedCount = before - items.size
            if (removedCount > 0) {
                state.value = items.toList()
            }
            return removedCount
        }

        private companion object {
            val IN_PROGRESS_STATUSES = setOf("QUEUED", "FETCHING_METADATA", "DOWNLOADING", "EXTRACTING")
            val TERMINAL_STATUSES = setOf("COMPLETED", "FAILED", "CANCELLED")
            val FINAL_LOCKED_STATUSES = setOf("COMPLETED", "CANCELLED")
            val REUSABLE_STATUSES = IN_PROGRESS_STATUSES + "COMPLETED"
        }
    }
}
