package com.example.sona.playback

import android.content.Intent
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.example.sona.data.database.SonaDatabase
import com.example.sona.data.repository.PlaylistRepository
import com.example.sona.data.repository.SongRepository
import com.example.sona.data.settings.SettingsRepository
import com.example.sona.domain.model.Song
import com.example.sona.widget.SonaPlaybackWidgetProvider
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
class SonaPlaybackService : MediaLibraryService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val preferences by lazy {
        getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE)
    }
    private val database by lazy {
        SonaDatabase.create(applicationContext)
    }
    private val songRepository by lazy {
        SongRepository(database.songDao())
    }
    private val playlistRepository by lazy {
        PlaylistRepository(database.playlistDao())
    }
    private val settingsRepository by lazy {
        SettingsRepository(applicationContext)
    }
    private val audioEffectsController = AudioEffectsSessionController()

    private var player: ExoPlayer? = null
    private var mediaSession: MediaLibrarySession? = null
    private var restorePending = true
    private var pendingWidgetPlayToggle = false
    private var restoreTimelineChangePending = false
    private var positionPersistenceJob: Job? = null
    private var crossfadeJob: Job? = null
    private var crossfadeSeconds = 0
    private var fadeInStartedAtElapsedMs = 0L
    private var restoringMediaId: String? = null
    private var lastPersistedSnapshot: PersistedPlaybackSnapshot? = null

    private val librarySessionCallback = object : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.immediateFuture(
                LibraryResult.ofItem(SonaMediaLibraryTree.rootNode().toMediaItem(), params),
            )

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = launchLibraryFuture {
            val songs = songRepository.songs.first()
            val playlists = playlistRepository.playlists.first()
            val playlistSongs = if (parentId.startsWith("sona:playlist:")) {
                val id = parentId.removePrefix("sona:playlist:").toLongOrNull()
                if (id != null) playlistRepository.observePlaylistSongs(id).first() else emptyList()
            } else {
                emptyList()
            }
            val nodes = SonaMediaLibraryTree.childrenFor(
                parentId = parentId,
                songs = songs,
                playlists = playlists,
                playlistSongsProvider = { playlistSongs },
            )
            val pagedItems = SonaMediaLibraryTree.paginate(nodes, page, pageSize)
                .map { it.toMediaItem() }
            LibraryResult.ofItemList(pagedItems, params)
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> = launchLibraryFuture {
            val songs = songRepository.songs.first()
            val playlists = playlistRepository.playlists.first()
            val node = SonaMediaLibraryTree.findNode(mediaId, songs, playlists)
            if (node == null) {
                LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
            } else {
                LibraryResult.ofItem(node.toMediaItem(), null)
            }
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> = launchLibraryFuture {
            val songs = songRepository.songs.first()
            val count = SonaMediaLibraryTree.searchSongs(songs, query).size
            withContext(Dispatchers.Main.immediate) {
                session.notifySearchResultChanged(browser, query, count, params)
            }
            LibraryResult.ofVoid()
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = launchLibraryFuture {
            val songs = songRepository.songs.first()
            val matches = SonaMediaLibraryTree.searchSongs(songs, query)
            val pagedItems = SonaMediaLibraryTree.paginate(matches, page, pageSize)
                .map { it.toMediaItem() }
            LibraryResult.ofItemList(pagedItems, params)
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> = launchLibraryFuture {
            val ids = mediaItems.mapNotNull { it.mediaId.toLongOrNull() }
            val songsById = songRepository.getSongs(ids).associateBy(Song::id)
            mediaItems.map { item ->
                if (item.localConfiguration != null) {
                    item
                } else {
                    val song = item.mediaId.toLongOrNull()?.let(songsById::get)
                    song?.toBrowseablePlayableMediaItem() ?: item
                }
            }.toMutableList()
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val mediaId = mediaItem?.mediaId
            if (mediaId != null && mediaId == restoringMediaId) {
                restoringMediaId = null
                return
            }

            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && crossfadeSeconds > 0) {
                fadeInStartedAtElapsedMs = SystemClock.elapsedRealtime()
            } else {
                fadeInStartedAtElapsedMs = 0L
                player?.volume = 1.0f
            }

            if (mediaId != restoringMediaId) restoringMediaId = null
            mediaId?.toLongOrNull()?.let { songId ->
                serviceScope.launch(Dispatchers.IO) {
                    songRepository.recordPlayed(songId, System.currentTimeMillis())
                }
            }
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            audioEffectsController.attachToSession(audioSessionId)
        }

        override fun onEvents(player: Player, events: Player.Events) {
            persistPlaybackState()
            updateWidgetFromPlayer(player)
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            if (restoreTimelineChangePending) {
                restoreTimelineChangePending = false
            } else if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
                restorePending = false
                startPositionPersistence()
            }
            persistPlaybackState()
        }

    }

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val createdPlayer = ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(audioAttributes, true)
            setHandleAudioBecomingNoisy(true)
            addListener(playerListener)
        }
        player = createdPlayer
        audioEffectsController.attachToSession(createdPlayer.audioSessionId)
        mediaSession = MediaLibrarySession.Builder(this, createdPlayer, librarySessionCallback).build()
        observeAudioSettings(createdPlayer)
        restorePlaybackState(createdPlayer)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val result = super.onStartCommand(intent, flags, startId)
        handleWidgetAction(intent?.action)
        return result
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaSession

    override fun onDestroy() {
        if ((player?.mediaItemCount ?: 0) > 0) restorePending = false
        persistPlaybackState()
        positionPersistenceJob?.cancel()
        crossfadeJob?.cancel()
        audioEffectsController.release()
        serviceScope.cancel()
        mediaSession?.run {
            player.removeListener(playerListener)
            player.release()
            release()
        }
        player = null
        mediaSession = null
        super.onDestroy()
    }

    private fun restorePlaybackState(player: ExoPlayer) {
        serviceScope.launch {
            val savedIds = preferences.getString(KEY_QUEUE_IDS, null)
                .orEmpty()
                .split(',')
                .mapNotNull { it.toLongOrNull() }
            val savedIndex = preferences.getInt(KEY_CURRENT_INDEX, -1)
            val savedPosition = preferences.getLong(KEY_POSITION_MS, 0L).coerceAtLeast(0L)
            val savedShuffle = preferences.getBoolean(KEY_SHUFFLE_ENABLED, false)
            val savedRepeatMode = preferences.getInt(KEY_REPEAT_MODE, Player.REPEAT_MODE_OFF)
                .takeIf {
                    it == Player.REPEAT_MODE_ONE ||
                        it == Player.REPEAT_MODE_ALL ||
                        it == Player.REPEAT_MODE_OFF
                } ?: Player.REPEAT_MODE_OFF
            val savedSpeed = normalizePlaybackSpeed(preferences.getFloat(KEY_PLAYBACK_SPEED, 1.0f))
            val shouldResume = preferences.getBoolean(KEY_PLAY_WHEN_READY, false)

            val songs = try {
                withContext(Dispatchers.IO) { songRepository.getSongs(savedIds) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                return@launch
            }

            if (restorePending && player.mediaItemCount == 0 && songs.isNotEmpty()) {
                val songsById = songs.associateBy(Song::id)
                val restoredIds = savedIds.filter(songsById::containsKey)
                val targetOriginalIndex = when {
                    savedIndex in savedIds.indices &&
                        savedIds[savedIndex] in songsById -> savedIndex
                    else -> savedIds.indices.firstOrNull {
                        it >= savedIndex.coerceAtLeast(0) && savedIds[it] in songsById
                    } ?: savedIds.indices.lastOrNull {
                        it < savedIndex && savedIds[it] in songsById
                    } ?: 0
                }
                val restoredIndex = savedIds.take(targetOriginalIndex)
                    .count(songsById::containsKey)
                val restoredQueue = restoredIds.mapNotNull(songsById::get)
                val restoredPosition = if (
                    savedIndex in savedIds.indices &&
                    savedIds[savedIndex] in songsById
                ) {
                    savedPosition
                } else {
                    0L
                }

                player.shuffleModeEnabled = savedShuffle
                player.repeatMode = savedRepeatMode
                player.setPlaybackSpeed(savedSpeed)
                restoringMediaId = restoredQueue[restoredIndex].id.toString()
                restoreTimelineChangePending = true
                player.setMediaItems(
                    restoredQueue.map { it.toMediaItem() },
                    restoredIndex,
                    restoredPosition,
                )
                player.prepare()
                if (shouldResume || pendingWidgetPlayToggle) {
                    pendingWidgetPlayToggle = false
                    player.play()
                }
            }

            restorePending = false
            persistPlaybackState()
            updateWidgetFromPlayer(player)
            startPositionPersistence()
        }
    }

    private fun handleWidgetAction(action: String?) {
        val currentPlayer = player ?: return
        when (action) {
            SonaPlaybackWidgetProvider.ACTION_WIDGET_PLAY_PAUSE -> {
                if (restorePending && currentPlayer.mediaItemCount == 0) {
                    pendingWidgetPlayToggle = true
                    return
                }
                if (currentPlayer.mediaItemCount == 0) return
                if (currentPlayer.isPlaying) currentPlayer.pause() else currentPlayer.play()
            }
            SonaPlaybackWidgetProvider.ACTION_WIDGET_NEXT -> {
                if (currentPlayer.hasNextMediaItem()) {
                    currentPlayer.seekToNextMediaItem()
                    currentPlayer.play()
                }
            }
            SonaPlaybackWidgetProvider.ACTION_WIDGET_PREVIOUS -> {
                if (currentPlayer.hasPreviousMediaItem()) {
                    currentPlayer.seekToPreviousMediaItem()
                    currentPlayer.play()
                } else if (currentPlayer.mediaItemCount > 0) {
                    currentPlayer.seekTo(0L)
                }
            }
        }
        updateWidgetFromPlayer(currentPlayer)
    }

    private fun updateWidgetFromPlayer(player: Player) {
        val metadata = player.currentMediaItem?.mediaMetadata
        SonaPlaybackWidgetProvider.updateAllWidgets(
            context = applicationContext,
            title = metadata?.title?.toString(),
            artist = metadata?.artist?.toString(),
            isPlaying = player.isPlaying,
        )
    }

    private fun <T> launchLibraryFuture(block: suspend () -> T): ListenableFuture<T> {
        val future = SettableFuture.create<T>()
        serviceScope.launch {
            try {
                future.set(withContext(Dispatchers.IO) { block() })
            } catch (error: CancellationException) {
                future.cancel(false)
                throw error
            } catch (error: Throwable) {
                future.setException(error)
            }
        }
        return future
    }

    private fun startPositionPersistence() {
        if (positionPersistenceJob?.isActive == true) return
        positionPersistenceJob = serviceScope.launch {
            while (isActive) {
                persistPlaybackState()
                delay(POSITION_PERSISTENCE_INTERVAL_MS)
            }
        }
    }

    private fun observeAudioSettings(exoPlayer: ExoPlayer) {
        serviceScope.launch {
            settingsRepository.equalizerConfig.collect { config ->
                audioEffectsController.applyConfig(config)
            }
        }
        serviceScope.launch {
            settingsRepository.crossfadeSeconds.collect { seconds ->
                crossfadeSeconds = seconds
                if (seconds <= 0) {
                    crossfadeJob?.cancel()
                    crossfadeJob = null
                    exoPlayer.volume = 1.0f
                } else {
                    startCrossfadeLoop(exoPlayer)
                }
            }
        }
    }

    private fun startCrossfadeLoop(exoPlayer: ExoPlayer) {
        if (crossfadeJob?.isActive == true) return
        crossfadeJob = serviceScope.launch {
            while (isActive) {
                val seconds = crossfadeSeconds
                if (seconds <= 0 || !exoPlayer.isPlaying) {
                    if (exoPlayer.volume != 1.0f) exoPlayer.volume = 1.0f
                } else {
                    val fadeInDurationMs = (seconds * 500L).coerceAtLeast(1L)
                    val fadeInProgress = if (fadeInStartedAtElapsedMs > 0L) {
                        val elapsed = (SystemClock.elapsedRealtime() - fadeInStartedAtElapsedMs)
                            .coerceAtLeast(0L)
                        if (elapsed >= fadeInDurationMs) {
                            fadeInStartedAtElapsedMs = 0L
                            1.0f
                        } else {
                            elapsed.toFloat() / fadeInDurationMs.toFloat()
                        }
                    } else {
                        1.0f
                    }
                    val durationMs = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
                    exoPlayer.volume = computeCrossfadeVolume(
                        positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                        durationMs = durationMs,
                        crossfadeSeconds = seconds,
                        fadeInProgress = fadeInProgress,
                        hasNextItem = exoPlayer.hasNextMediaItem() &&
                            exoPlayer.repeatMode != Player.REPEAT_MODE_ONE,
                    )
                }
                delay(CROSSFADE_TICK_MS)
            }
        }
    }

    private fun persistPlaybackState() {
        if (restorePending) return
        val player = player ?: return
        val queueIds = (0 until player.mediaItemCount).joinToString(",") {
            player.getMediaItemAt(it).mediaId
        }
        val currentIndex = player.currentMediaItemIndex
            .takeIf { it in 0 until player.mediaItemCount } ?: -1
        val position = if (currentIndex >= 0) player.currentPosition.coerceAtLeast(0L) else 0L
        val speed = normalizePlaybackSpeed(player.playbackParameters.speed)
        val snapshot = PersistedPlaybackSnapshot(
            queueIds = queueIds,
            currentIndex = currentIndex,
            positionMs = position,
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            playbackSpeed = speed,
            playWhenReady = player.playWhenReady,
        )
        if (snapshot == lastPersistedSnapshot) return
        lastPersistedSnapshot = snapshot

        preferences.edit()
            .putString(KEY_QUEUE_IDS, snapshot.queueIds)
            .putInt(KEY_CURRENT_INDEX, snapshot.currentIndex)
            .putLong(KEY_POSITION_MS, snapshot.positionMs)
            .putBoolean(KEY_SHUFFLE_ENABLED, snapshot.shuffleEnabled)
            .putInt(KEY_REPEAT_MODE, snapshot.repeatMode)
            .putFloat(KEY_PLAYBACK_SPEED, snapshot.playbackSpeed)
            .putBoolean(KEY_PLAY_WHEN_READY, snapshot.playWhenReady)
            .apply()
    }

    private data class PersistedPlaybackSnapshot(
        val queueIds: String,
        val currentIndex: Int,
        val positionMs: Long,
        val shuffleEnabled: Boolean,
        val repeatMode: Int,
        val playbackSpeed: Float,
        val playWhenReady: Boolean,
    )

    private companion object {
        const val PREFERENCES_NAME = "sona_playback_state"
        const val KEY_QUEUE_IDS = "queue_ids"
        const val KEY_CURRENT_INDEX = "current_index"
        const val KEY_POSITION_MS = "position_ms"
        const val KEY_SHUFFLE_ENABLED = "shuffle_enabled"
        const val KEY_REPEAT_MODE = "repeat_mode"
        const val KEY_PLAYBACK_SPEED = "playback_speed"
        const val KEY_PLAY_WHEN_READY = "play_when_ready"
        const val POSITION_PERSISTENCE_INTERVAL_MS = 1_000L
        const val CROSSFADE_TICK_MS = 100L
    }
}
