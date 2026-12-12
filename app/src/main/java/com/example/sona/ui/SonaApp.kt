package com.example.sona.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.sona.R
import com.example.sona.storage.deviceAudioPermission
import com.example.sona.storage.hasDeviceAudioPermission
import com.example.sona.ui.onboarding.OnboardingDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.sona.di.AppContainer
import com.example.sona.ui.downloads.DownloadsScreen
import com.example.sona.ui.downloads.DownloadsViewModel
import com.example.sona.ui.downloads.DownloadsViewModelFactory
import com.example.sona.ui.library.LibraryScreen
import com.example.sona.ui.library.LibraryViewModel
import com.example.sona.ui.library.LibraryViewModelFactory
import com.example.sona.ui.navigation.SonaDestination
import com.example.sona.ui.nowplaying.MiniPlayer
import com.example.sona.ui.nowplaying.NowPlayingScreen
import com.example.sona.ui.playlists.PlaylistsScreen
import com.example.sona.ui.playlists.PlaylistsViewModel
import com.example.sona.ui.playlists.PlaylistsViewModelFactory
import com.example.sona.ui.settings.SettingsScreen
import com.example.sona.ui.settings.SettingsViewModel
import com.example.sona.ui.settings.SettingsViewModelFactory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SonaApp(
    appContainer: AppContainer,
    sharedUrl: String? = null,
    onSharedUrlConsumed: () -> Unit = {},
    openedAudioUri: Uri? = null,
    onOpenedAudioConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val playbackState by appContainer.playerController.playbackState.collectAsStateWithLifecycle()
    val allSongs by appContainer.songRepository.songs
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val isCurrentSongFavorite = playbackState.currentSong?.let { current ->
        allSongs.firstOrNull { it.id == current.id }?.isFavorite ?: current.isFavorite
    } ?: false
    val onboardingCompleted by appContainer.settingsRepository.onboardingCompleted
        .collectAsStateWithLifecycle(initialValue = null)
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    var showNowPlayingSheet by remember { mutableStateOf(false) }
    var pendingOnboardingScan by remember { mutableStateOf(false) }
    val nowPlayingSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val onboardingPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            pendingOnboardingScan = true
        }
    }
    LaunchedEffect(sharedUrl) {
        if (sharedUrl != null) {
            navController.navigate(SonaDestination.Downloads.route) {
                launchSingleTop = true
            }
        }
    }
    LaunchedEffect(openedAudioUri) {
        val uri = openedAudioUri ?: return@LaunchedEffect
        try {
            val song = appContainer.appMusicStorage.importAudio(uri)
            val id = appContainer.songRepository.addSong(song)
            val saved = appContainer.songRepository.getSong(id)
                ?: appContainer.songRepository.getSongByUri(song.uri)
            if (saved != null) {
                appContainer.playerController.play(saved, listOf(saved))
                showNowPlayingSheet = true
            }
            onOpenedAudioConsumed()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            onOpenedAudioConsumed()
        }
    }
    val libraryViewModelFactory = remember(appContainer) {
        LibraryViewModelFactory(
            songRepository = appContainer.songRepository,
            playlistRepository = appContainer.playlistRepository,
            appMusicStorage = appContainer.appMusicStorage,
            mediaStoreScanner = appContainer.mediaStoreScanner,
            lyricsRepository = appContainer.lyricsRepository,
        )
    }
    val settingsViewModelFactory = remember(appContainer) {
        SettingsViewModelFactory(
            settingsRepository = appContainer.settingsRepository,
            urlImportManager = appContainer.urlImportManager,
            libraryBackupManager = appContainer.libraryBackupManager,
            songRepository = appContainer.songRepository,
            playlistRepository = appContainer.playlistRepository,
        )
    }
    val playlistsViewModelFactory = remember(appContainer) {
        PlaylistsViewModelFactory(
            playlistRepository = appContainer.playlistRepository,
            songRepository = appContainer.songRepository,
        )
    }
    val downloadsViewModelFactory = remember(appContainer) {
        DownloadsViewModelFactory(
            downloadRepository = appContainer.downloadRepository,
            urlImportManager = appContainer.urlImportManager,
            songRepository = appContainer.songRepository,
            playerController = appContainer.playerController,
        )
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Image(
                        painter = painterResource(id = R.drawable.sona_logo),
                        contentDescription = "Sona",
                        modifier = Modifier.height(36.dp),
                    )
                },
            )
        },
        bottomBar = {
            androidx.compose.foundation.layout.Column {
                MiniPlayer(
                    playbackState = playbackState,
                    onExpand = { showNowPlayingSheet = true },
                    onPlayPause = appContainer.playerController::playPause,
                    onSkipNext = appContainer.playerController::skipNext,
                )
                NavigationBar {
                    sonaDestinations.forEach { destination ->
                        val selected = currentDestination
                            ?.hierarchy
                            ?.any { it.route == destination.route } == true

                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.startDestinationId) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = destination.label,
                                )
                            },
                            label = { Text(text = destination.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = SonaDestination.Library.route,
            modifier = Modifier,
        ) {
            composable(SonaDestination.Library.route) {
                val libraryViewModel: LibraryViewModel = viewModel(
                    factory = libraryViewModelFactory,
                )
                val uiState by libraryViewModel.uiState.collectAsStateWithLifecycle()
                LaunchedEffect(pendingOnboardingScan) {
                    if (pendingOnboardingScan) {
                        pendingOnboardingScan = false
                        libraryViewModel.scanDeviceMusic()
                    }
                }

                LibraryScreen(
                    contentPadding = innerPadding,
                    uiState = uiState,
                    onImportAudio = libraryViewModel::importAudio,
                    onScanDeviceMusic = libraryViewModel::scanDeviceMusic,
                    onScanPermissionDenied = libraryViewModel::reportScanPermissionDenied,
                    onSongClick = { song, queue ->
                        appContainer.playerController.play(song, queue)
                    },
                    onShuffleSongs = appContainer.playerController::playShuffled,
                    onViewSelected = libraryViewModel::setView,
                    onFilterSelected = libraryViewModel::setFilter,
                    onSortOrderSelected = libraryViewModel::setSortOrder,
                    onSearchQueryChange = libraryViewModel::setSearchQuery,
                    onGroupClick = libraryViewModel::selectGroup,
                    onBackFromGroup = libraryViewModel::clearSelectedGroup,
                    onFavoriteClick = libraryViewModel::toggleFavorite,
                    onSongLongClick = libraryViewModel::showTrackActions,
                    onPlayNext = appContainer.playerController::playNext,
                    onAddToQueue = appContainer.playerController::addToQueue,
                    onRenameFromActions = libraryViewModel::renameFromTrackActions,
                    onDeleteFromActions = libraryViewModel::requestDeleteFromTrackActions,
                    onAddToPlaylist = libraryViewModel::addTrackActionSongToPlaylist,
                    onDismissTrackActions = libraryViewModel::dismissTrackActions,
                    onConfirmDelete = libraryViewModel::confirmDeleteTrack,
                    onDismissDelete = libraryViewModel::dismissDeleteConfirmation,
                    onEditTitleChange = libraryViewModel::updateEditTitle,
                    onEditArtistChange = libraryViewModel::updateEditArtist,
                    onEditAlbumChange = libraryViewModel::updateEditAlbum,
                    onSaveEdit = libraryViewModel::saveEditedTrack,
                    onDismissEdit = libraryViewModel::dismissEditor,
                    onClearStatusMessage = libraryViewModel::clearStatusMessage,
                    onClearError = libraryViewModel::clearError,
                )
            }
            composable(SonaDestination.Downloads.route) {
                val downloadsViewModel: DownloadsViewModel = viewModel(
                    factory = downloadsViewModelFactory,
                )
                val uiState by downloadsViewModel.uiState.collectAsStateWithLifecycle()
                LaunchedEffect(sharedUrl) {
                    sharedUrl?.let { url ->
                        downloadsViewModel.setUrl(url)
                        onSharedUrlConsumed()
                    }
                }

                DownloadsScreen(
                    contentPadding = innerPadding,
                    uiState = uiState,
                    onUrlChange = downloadsViewModel::setUrl,
                    onImportClick = downloadsViewModel::enqueueImport,
                    onCancelDownload = downloadsViewModel::cancelDownload,
                    onRetryDownload = downloadsViewModel::retryDownload,
                    onPlayDownload = downloadsViewModel::playDownload,
                    onRemoveHistory = downloadsViewModel::removeHistory,
                    onClearFinishedHistory = downloadsViewModel::clearFinishedHistory,
                    onSnackbarShown = downloadsViewModel::consumeSnackbar,
                )
            }
            composable(SonaDestination.Playlists.route) {
                val playlistsViewModel: PlaylistsViewModel = viewModel(
                    factory = playlistsViewModelFactory,
                )
                val uiState by playlistsViewModel.uiState.collectAsStateWithLifecycle()

                PlaylistsScreen(
                    contentPadding = innerPadding,
                    uiState = uiState,
                    onNameChange = playlistsViewModel::setNewPlaylistName,
                    onCreatePlaylist = playlistsViewModel::createPlaylist,
                    onSelectPlaylist = playlistsViewModel::selectPlaylist,
                    onSelectSmartPlaylist = playlistsViewModel::selectSmartPlaylist,
                    onBackToPlaylists = playlistsViewModel::clearSelectedPlaylist,
                    onRenamePlaylist = playlistsViewModel::startRenamingPlaylist,
                    onRenameDraftChange = playlistsViewModel::updateRenameDraft,
                    onConfirmRenamePlaylist = playlistsViewModel::confirmRenamePlaylist,
                    onDismissRenamePlaylist = playlistsViewModel::dismissRenamePlaylist,
                    onRequestDeletePlaylist = playlistsViewModel::requestDeletePlaylist,
                    onConfirmDeletePlaylist = playlistsViewModel::confirmDeletePlaylist,
                    onDismissDeletePlaylist = playlistsViewModel::dismissDeletePlaylist,
                    onAddSong = playlistsViewModel::addSong,
                    onRemoveSong = playlistsViewModel::removeSong,
                    onMoveSong = playlistsViewModel::moveSong,
                    onPlaySongs = { songs ->
                        songs.firstOrNull()?.let { firstSong ->
                            appContainer.playerController.play(firstSong, songs)
                        }
                    },
                    onPlaySongInList = { song, queue ->
                        appContainer.playerController.play(song, queue)
                    },
                )
            }
            composable(SonaDestination.Settings.route) {
                val settingsViewModel: SettingsViewModel = viewModel(
                    factory = settingsViewModelFactory,
                )
                val uiState by settingsViewModel.uiState.collectAsStateWithLifecycle()

                SettingsScreen(
                    contentPadding = innerPadding,
                    uiState = uiState,
                    onThemeSelected = settingsViewModel::setThemePreference,
                    onCrossfadeSelected = settingsViewModel::setCrossfadeSeconds,
                    onEqualizerEnabledChange = settingsViewModel::setEqualizerEnabled,
                    onEqualizerPresetSelected = settingsViewModel::selectEqualizerPreset,
                    onEqualizerBandChange = settingsViewModel::setEqualizerBandLevel,
                    onBassBoostChange = settingsViewModel::setBassBoostStrength,
                    onUpdateDownloader = settingsViewModel::updateDownloader,
                    onExportBackup = settingsViewModel::exportBackup,
                    onImportBackup = settingsViewModel::importBackup,
                    onShowOnboarding = settingsViewModel::showOnboarding,
                )
            }
        }
    }

    if (showNowPlayingSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNowPlayingSheet = false },
            sheetState = nowPlayingSheetState,
        ) {
            NowPlayingScreen(
                contentPadding = PaddingValues(bottom = 24.dp),
                playbackState = playbackState,
                onPlayPause = appContainer.playerController::playPause,
                onSeek = appContainer.playerController::seekTo,
                onSkipNext = appContainer.playerController::skipNext,
                onSkipPrevious = appContainer.playerController::skipPrevious,
                onToggleShuffle = appContainer.playerController::toggleShuffle,
                onCycleRepeatMode = appContainer.playerController::cycleRepeatMode,
                onSetPlaybackSpeed = appContainer.playerController::setPlaybackSpeed,
                onSetSleepTimerMinutes = appContainer.playerController::setSleepTimerMinutes,
                onSetSleepAfterCurrentTrack = appContainer.playerController::setSleepAfterCurrentTrack,
                onCancelSleepTimer = appContainer.playerController::cancelSleepTimer,
                onQueueSongClick = appContainer.playerController::playQueueSong,
                onMoveQueueItem = appContainer.playerController::moveQueueItem,
                onRemoveQueueSong = appContainer.playerController::removeQueueItem,
                onUndoQueueRemoval = appContainer.playerController::restoreQueueItem,
                onClearQueue = appContainer.playerController::clearQueue,
                onSaveQueueAsPlaylist = { playlistName, songs ->
                    coroutineScope.launch {
                        val playlistId = appContainer.playlistRepository.createPlaylist(playlistName)
                        songs.forEach { song ->
                            appContainer.playlistRepository.addSongToPlaylist(playlistId, song.id)
                        }
                    }
                },
                isFavorite = isCurrentSongFavorite,
                onToggleFavorite = { song ->
                    coroutineScope.launch {
                        appContainer.songRepository.setFavorite(song.id, !isCurrentSongFavorite)
                    }
                },
                lyricsRepository = appContainer.lyricsRepository,
            )
        }
    }

    if (onboardingCompleted == false) {
        OnboardingDialog(
            onScanDeviceMusic = {
                coroutineScope.launch {
                    appContainer.settingsRepository.setOnboardingCompleted(true)
                }
                navController.navigate(SonaDestination.Library.route) {
                    launchSingleTop = true
                }
                if (context.hasDeviceAudioPermission()) {
                    pendingOnboardingScan = true
                } else {
                    onboardingPermissionLauncher.launch(deviceAudioPermission())
                }
            },
            onGetStarted = {
                coroutineScope.launch {
                    appContainer.settingsRepository.setOnboardingCompleted(true)
                }
            },
        )
    }
}

private val SonaDestination.icon: ImageVector
    get() = when (this) {
        SonaDestination.Library -> Icons.Filled.LibraryMusic
        SonaDestination.Downloads -> Icons.Filled.Download
        SonaDestination.Playlists -> Icons.AutoMirrored.Filled.QueueMusic
        SonaDestination.Settings -> Icons.Filled.Settings
    }

private val NavDestinationLabel = mapOf(
    SonaDestination.Library.route to SonaDestination.Library.label,
    SonaDestination.Downloads.route to SonaDestination.Downloads.label,
    SonaDestination.Playlists.route to SonaDestination.Playlists.label,
    SonaDestination.Settings.route to SonaDestination.Settings.label,
)

private val sonaDestinations = listOf(
    SonaDestination.Library,
    SonaDestination.Downloads,
    SonaDestination.Playlists,
    SonaDestination.Settings,
)
