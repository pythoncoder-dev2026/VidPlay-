package com.python.vidplay.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class PlaylistWithCount(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val itemCount: Int
)

@Dao
interface VidPlayDao {

    @Query("SELECT * FROM playback_progress WHERE mediaKey = :mediaKey LIMIT 1")
    suspend fun getProgress(mediaKey: String): PlaybackProgressEntity?

    @Query("SELECT * FROM playback_progress ORDER BY lastPlayedAtMs DESC")
    fun observeAllProgress(): Flow<List<PlaybackProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: PlaybackProgressEntity)

    @Query("DELETE FROM playback_progress WHERE mediaKey = :mediaKey")
    suspend fun deleteProgress(mediaKey: String)

    @Query("DELETE FROM playback_progress")
    suspend fun deleteAllProgress()

    @Query("UPDATE playback_progress SET title = :newTitle WHERE mediaKey = :mediaKey")
    suspend fun updateProgressTitle(mediaKey: String, newTitle: String)

    @Query("SELECT * FROM stream_history ORDER BY lastPlayedAtMs DESC LIMIT 30")
    fun observeStreamHistory(): Flow<List<StreamHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStreamHistory(entity: StreamHistoryEntity)

    @Query("DELETE FROM stream_history WHERE url = :url")
    suspend fun deleteStreamHistory(url: String)

    @Query("DELETE FROM stream_history")
    suspend fun clearStreamHistory()

    // Favorites
    @Query("SELECT * FROM favorites ORDER BY addedAtMs DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT mediaKey FROM favorites")
    fun observeFavoriteKeys(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE mediaKey = :mediaKey)")
    suspend fun isFavorite(mediaKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaKey = :mediaKey")
    suspend fun deleteFavorite(mediaKey: String)

    // Playlists
    @Query(
        """
        SELECT p.id, p.name, p.createdAtMs, p.updatedAtMs, COUNT(pi.id) AS itemCount
        FROM playlists p
        LEFT JOIN playlist_items pi ON p.id = pi.playlistId
        GROUP BY p.id
        ORDER BY p.updatedAtMs DESC
        """
    )
    fun observePlaylistsWithCount(): Flow<List<PlaylistWithCount>>

    @Insert
    suspend fun insertPlaylist(entity: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String, updatedAtMs: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY positionOrder ASC, id ASC")
    fun observePlaylistItems(playlistId: Long): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY positionOrder ASC, id ASC")
    suspend fun getPlaylistItemsOnce(playlistId: Long): List<PlaylistItemEntity>

    @Query("SELECT COALESCE(MAX(positionOrder), -1) FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun getMaxPlaylistOrder(playlistId: Long): Int

    @Insert
    suspend fun insertPlaylistItem(item: PlaylistItemEntity): Long

    @Query("DELETE FROM playlist_items WHERE id = :itemId")
    suspend fun deletePlaylistItem(itemId: Long)

    @Query("DELETE FROM playlist_items WHERE mediaKey = :mediaKey")
    suspend fun deletePlaylistItemsByMediaKey(mediaKey: String)

    @Query("UPDATE playlist_items SET positionOrder = :order WHERE id = :itemId")
    suspend fun updatePlaylistItemOrder(itemId: Long, order: Int)

    @Query("UPDATE playlists SET updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun touchPlaylist(playlistId: Long, updatedAtMs: Long)

    @Transaction
    suspend fun swapPlaylistItems(firstId: Long, firstOrder: Int, secondId: Long, secondOrder: Int, playlistId: Long) {
        updatePlaylistItemOrder(firstId, secondOrder)
        updatePlaylistItemOrder(secondId, firstOrder)
        touchPlaylist(playlistId, System.currentTimeMillis())
    }

    // Private Vault
    @Query("SELECT * FROM private_files ORDER BY addedAtMs DESC")
    fun observePrivateFiles(): Flow<List<PrivateFileEntity>>

    @Insert
    suspend fun insertPrivateFile(entity: PrivateFileEntity): Long

    @Query("DELETE FROM private_files WHERE id = :id")
    suspend fun deletePrivateFile(id: Long)

    @Query("UPDATE private_files SET title = :newTitle, originalName = :newName, privatePath = :newPath WHERE id = :id")
    suspend fun updatePrivateFileMeta(id: Long, newTitle: String, newName: String, newPath: String)
}
