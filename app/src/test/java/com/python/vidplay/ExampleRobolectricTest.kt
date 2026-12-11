package com.python.vidplay

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.python.vidplay.data.local.FavoriteEntity
import com.python.vidplay.data.local.PlaylistEntity
import com.python.vidplay.data.local.PlaylistItemEntity
import com.python.vidplay.data.local.VidPlayDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun readAppNameFromContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("vidPlay", appName)
    }

    @Test
    fun roomMigration1To2_andPlaylistFavoriteDaoWork() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Verify MIGRATION_1_2 executes cleanly against a v1 schema SQLite database
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS playback_progress (mediaKey TEXT PRIMARY KEY NOT NULL, uriString TEXT NOT NULL, title TEXT NOT NULL, positionMs INTEGER NOT NULL, durationMs INTEGER NOT NULL, subtitleUri TEXT, subtitleDelayUs INTEGER NOT NULL, subtitleSizeOrdinal INTEGER NOT NULL, playbackSpeed REAL NOT NULL, lastPlayedAtMs INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS stream_history (url TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL, lastPlayedAtMs INTEGER NOT NULL)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val rawDb = helper.writableDatabase
        VidPlayDatabase.MIGRATION_1_2.migrate(rawDb)
        rawDb.close()
        helper.close()

        // Verify Room DAO favorites, playlists, and reordering
        val db = Room.inMemoryDatabaseBuilder(context, VidPlayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.vidPlayDao()
            dao.insertFavorite(
                FavoriteEntity(
                    mediaKey = "k1",
                    uriString = "content://media/1",
                    filePath = null,
                    title = "Clip 1",
                    displayName = "clip1.mp4",
                    durationMs = 12000L,
                    sizeBytes = 1024L,
                    mimeType = "video/mp4",
                    folderName = "Movies",
                    isAudio = false,
                    artist = null
                )
            )
            assertTrue(dao.isFavorite("k1"))

            val pid = dao.insertPlaylist(PlaylistEntity(name = "Watch Later"))
            val item1Id = dao.insertPlaylistItem(
                PlaylistItemEntity(
                    playlistId = pid,
                    mediaKey = "k1",
                    uriString = "content://media/1",
                    filePath = null,
                    title = "Clip 1",
                    displayName = "clip1.mp4",
                    durationMs = 12000L,
                    sizeBytes = 1024L,
                    mimeType = "video/mp4",
                    folderName = "Movies",
                    isAudio = false,
                    artist = null,
                    positionOrder = 1
                )
            )
            val item2Id = dao.insertPlaylistItem(
                PlaylistItemEntity(
                    playlistId = pid,
                    mediaKey = "k2",
                    uriString = "content://media/2",
                    filePath = null,
                    title = "Clip 2",
                    displayName = "clip2.mp4",
                    durationMs = 15000L,
                    sizeBytes = 2048L,
                    mimeType = "video/mp4",
                    folderName = "Movies",
                    isAudio = false,
                    artist = null,
                    positionOrder = 2
                )
            )
            dao.swapPlaylistItems(item1Id, 1, item2Id, 2, pid)
            val reordered = dao.observePlaylistItems(pid).first()
            assertEquals("k2", reordered[0].mediaKey)
            assertEquals("k1", reordered[1].mediaKey)
        } finally {
            db.close()
        }
    }
}
