package com.python.vidplay

import android.app.Application
import com.python.vidplay.data.local.PlayerPreferencesRepository
import com.python.vidplay.data.local.VidPlayDatabase
import com.python.vidplay.data.repository.MediaFileOpsRepository
import com.python.vidplay.data.repository.MediaLibraryRepository
import com.python.vidplay.data.repository.PlaybackHistoryRepository
import com.python.vidplay.data.repository.PlaylistRepository
import com.python.vidplay.data.repository.PrivateVaultRepository
import com.python.vidplay.data.repository.ThumbnailManager

class VidPlayApplication : Application() {

    lateinit var database: VidPlayDatabase
        private set
    lateinit var mediaLibraryRepository: MediaLibraryRepository
        private set
    lateinit var playbackHistoryRepository: PlaybackHistoryRepository
        private set
    lateinit var preferencesRepository: PlayerPreferencesRepository
        private set
    lateinit var thumbnailManager: ThumbnailManager
        private set
    lateinit var playlistRepository: PlaylistRepository
        private set
    lateinit var mediaFileOpsRepository: MediaFileOpsRepository
        private set
    lateinit var privateVaultRepository: PrivateVaultRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = VidPlayDatabase.getInstance(this)
        val dao = database.vidPlayDao()
        mediaLibraryRepository = MediaLibraryRepository(this)
        playbackHistoryRepository = PlaybackHistoryRepository(dao)
        preferencesRepository = PlayerPreferencesRepository(this)
        thumbnailManager = ThumbnailManager(this)
        playlistRepository = PlaylistRepository(dao)
        mediaFileOpsRepository = MediaFileOpsRepository(this, dao)
        privateVaultRepository = PrivateVaultRepository(this, dao, mediaFileOpsRepository)
    }
}
