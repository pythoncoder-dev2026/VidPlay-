package com.python.vidplay.data.repository

import com.python.vidplay.data.local.PlaybackProgressEntity
import com.python.vidplay.data.local.StreamHistoryEntity
import com.python.vidplay.data.local.VidPlayDao
import kotlinx.coroutines.flow.Flow

class PlaybackHistoryRepository(private val dao: VidPlayDao) {

    val allProgress: Flow<List<PlaybackProgressEntity>> = dao.observeAllProgress()

    val streamHistory: Flow<List<StreamHistoryEntity>> = dao.observeStreamHistory()

    suspend fun getProgress(mediaKey: String): PlaybackProgressEntity? =
        dao.getProgress(mediaKey)

    suspend fun saveProgress(entity: PlaybackProgressEntity) {
        dao.upsertProgress(entity)
    }

    suspend fun clearProgress(mediaKey: String) {
        dao.deleteProgress(mediaKey)
    }

    suspend fun clearAllProgress() {
        dao.deleteAllProgress()
    }

    suspend fun recordStream(url: String, title: String) {
        dao.upsertStreamHistory(
            StreamHistoryEntity(
                url = url.trim(),
                title = title.ifBlank { url.trim() },
                lastPlayedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteStream(url: String) {
        dao.deleteStreamHistory(url)
    }

    suspend fun clearStreamHistory() {
        dao.clearStreamHistory()
    }
}
