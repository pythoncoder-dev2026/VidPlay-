package com.python.vidplay.data.repository

import com.python.vidplay.data.local.FavoriteEntity
import com.python.vidplay.data.local.PlaylistEntity
import com.python.vidplay.data.local.PlaylistItemEntity
import com.python.vidplay.data.local.PlaylistWithCount
import com.python.vidplay.data.local.VidPlayDao
import com.python.vidplay.data.model.MediaItem
import kotlinx.coroutines.flow.Flow

class PlaylistRepository(private val dao: VidPlayDao) {

    val favorites: Flow<List<FavoriteEntity>> = dao.observeFavorites()
    val favoriteKeys: Flow<List<String>> = dao.observeFavoriteKeys()
    val playlists: Flow<List<PlaylistWithCount>> = dao.observePlaylistsWithCount()

    fun observePlaylistItems(playlistId: Long): Flow<List<PlaylistItemEntity>> =
        dao.observePlaylistItems(playlistId)

    suspend fun getPlaylistItemsOnce(playlistId: Long): List<PlaylistItemEntity> =
        dao.getPlaylistItemsOnce(playlistId)

    suspend fun toggleFavorite(item: MediaItem): Boolean {
        val currentlyFav = dao.isFavorite(item.mediaKey)
        if (currentlyFav) {
            dao.deleteFavorite(item.mediaKey)
            return false
        } else {
            dao.insertFavorite(
                FavoriteEntity(
                    mediaKey = item.mediaKey,
                    uriString = item.uriString,
                    filePath = item.filePath,
                    title = item.title,
                    displayName = item.displayName,
                    durationMs = item.durationMs,
                    sizeBytes = item.sizeBytes,
                    mimeType = item.mimeType,
                    folderName = item.folderName,
                    isAudio = item.isAudio,
                    artist = item.artist
                )
            )
            return true
        }
    }

    suspend fun createPlaylist(name: String): Long {
        val now = System.currentTimeMillis()
        return dao.insertPlaylist(PlaylistEntity(name = name.trim(), createdAtMs = now, updatedAtMs = now))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            dao.renamePlaylist(playlistId, trimmed, System.currentTimeMillis())
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun addItemToPlaylist(playlistId: Long, item: MediaItem) {
        val nextOrder = dao.getMaxPlaylistOrder(playlistId) + 1
        dao.insertPlaylistItem(
            PlaylistItemEntity(
                playlistId = playlistId,
                mediaKey = item.mediaKey,
                uriString = item.uriString,
                filePath = item.filePath,
                title = item.title,
                displayName = item.displayName,
                durationMs = item.durationMs,
                sizeBytes = item.sizeBytes,
                mimeType = item.mimeType,
                folderName = item.folderName,
                isAudio = item.isAudio,
                artist = item.artist,
                positionOrder = nextOrder
            )
        )
        dao.touchPlaylist(playlistId, System.currentTimeMillis())
    }

    suspend fun removeItemFromPlaylist(itemId: Long, playlistId: Long) {
        dao.deletePlaylistItem(itemId)
        dao.touchPlaylist(playlistId, System.currentTimeMillis())
    }

    suspend fun moveItem(items: List<PlaylistItemEntity>, fromIndex: Int, toIndex: Int, playlistId: Long) {
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) return
        val a = items[fromIndex]
        val b = items[toIndex]
        dao.swapPlaylistItems(a.id, a.positionOrder, b.id, b.positionOrder, playlistId)
    }
}
