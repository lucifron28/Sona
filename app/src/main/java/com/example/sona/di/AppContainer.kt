package com.example.sona.di

import android.content.Context
import com.example.sona.data.backup.LibraryBackupManager
import com.example.sona.data.database.SonaDatabase
import com.example.sona.data.repository.DownloadRepository
import com.example.sona.data.repository.PlaylistRepository
import com.example.sona.data.repository.SongRepository
import com.example.sona.data.settings.SettingsRepository
import com.example.sona.downloader.UrlImportManager
import com.example.sona.lyrics.LyricsRepository
import com.example.sona.playback.PlayerController
import com.example.sona.storage.AppMusicStorage
import com.example.sona.storage.MediaStoreScanner

class AppContainer(context: Context) {
    val applicationContext: Context = context.applicationContext

    private val database: SonaDatabase by lazy {
        SonaDatabase.create(applicationContext)
    }

    val songRepository: SongRepository by lazy {
        SongRepository(database.songDao())
    }

    val playlistRepository: PlaylistRepository by lazy {
        PlaylistRepository(database.playlistDao())
    }

    val downloadRepository: DownloadRepository by lazy {
        DownloadRepository(database.downloadDao())
    }

    val urlImportManager: UrlImportManager by lazy {
        UrlImportManager(
            context = applicationContext,
            downloadRepository = downloadRepository,
            songRepository = songRepository,
            appMusicStorage = appMusicStorage,
        )
    }

    val appMusicStorage: AppMusicStorage by lazy {
        AppMusicStorage(applicationContext)
    }

    val mediaStoreScanner: MediaStoreScanner by lazy {
        MediaStoreScanner(applicationContext)
    }

    val playerController: PlayerController by lazy {
        PlayerController(applicationContext)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(applicationContext)
    }

    val lyricsRepository: LyricsRepository by lazy {
        LyricsRepository(applicationContext)
    }

    val libraryBackupManager: LibraryBackupManager by lazy {
        LibraryBackupManager(
            context = applicationContext,
            songRepository = songRepository,
            playlistRepository = playlistRepository,
        )
    }
}
