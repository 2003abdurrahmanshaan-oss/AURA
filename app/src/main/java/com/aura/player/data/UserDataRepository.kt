package com.aura.player.data

import androidx.room.withTransaction
import com.aura.player.data.db.AuraDatabase
import com.aura.player.data.db.FavoriteEntity
import com.aura.player.data.db.PlayCount
import com.aura.player.data.db.PlayEntity
import com.aura.player.data.db.PlaylistEntity
import com.aura.player.data.db.PlaylistTrackEntity
import com.aura.player.data.db.QueueItemEntity
import com.aura.player.data.db.QueueStateEntity
import com.aura.player.data.db.SearchEntity
import com.aura.player.domain.model.PlaylistInfo
import com.aura.player.domain.model.PlaylistTrack
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

/** Everything the user creates: favorites, playlists, history, saved queue, search history. */
@Singleton
class UserDataRepository @Inject constructor(private val db: AuraDatabase) {
    private val dao = db.userDao()
    private fun now() = System.currentTimeMillis()

    val favoriteIds: Flow<List<Long>> = dao.favoriteIds()
    val recentlyPlayedIds: Flow<List<Long>> = dao.recentlyPlayedIds()
    val playCounts: Flow<List<PlayCount>> = dao.playCounts()
    val recentSearches: Flow<List<String>> = dao.recentSearches()

    val playlists: Flow<List<PlaylistInfo>> = combine(dao.playlists(), dao.allTracks()) { lists, rows ->
        val byList = rows.groupBy { it.playlistId }
        lists.map { p ->
            PlaylistInfo(
                id = p.id,
                name = p.name,
                tracks = (byList[p.id] ?: emptyList()).sortedBy { it.position }.map { PlaylistTrack(it.id, it.songId) },
            )
        }
    }

    // ---- Statistics ----
    val allPlayCounts: Flow<List<PlayCount>> = dao.allPlayCounts()
    fun playTimesSince(since: Long): Flow<List<Long>> = dao.playTimesSince(since)
    fun recentPlays(limit: Int): Flow<List<PlayEntity>> = dao.recentPlays(limit)
    suspend fun clearHistory() = dao.clearHistory()

    // ---- Favorites & history ----
    suspend fun toggleFavorite(songId: Long) {
        if (dao.isFavorite(songId) > 0) dao.removeFavorite(songId) else dao.addFavorite(FavoriteEntity(songId, now()))
    }

    suspend fun recordPlay(songId: Long) = dao.insertPlay(PlayEntity(songId = songId, playedAt = now()))

    // ---- Playlists ----
    suspend fun createPlaylist(name: String, songIds: List<Long>): Long = db.withTransaction {
        val id = dao.insertPlaylist(PlaylistEntity(name = name.trim().ifEmpty { "New playlist" }, createdAt = now()))
        dao.insertTracks(songIds.distinct().mapIndexed { i, s -> PlaylistTrackEntity(playlistId = id, songId = s, position = i) })
        id
    }

    suspend fun addToPlaylist(playlistId: Long, songIds: List<Long>) = db.withTransaction {
        val existing = dao.tracksOf(playlistId)
        val have = existing.map { it.songId }.toSet()
        var pos = (existing.maxOfOrNull { it.position } ?: -1) + 1
        val fresh = songIds.distinct().filter { it !in have }
        dao.insertTracks(fresh.map { PlaylistTrackEntity(playlistId = playlistId, songId = it, position = pos++) })
    }

    suspend fun renamePlaylist(id: Long, name: String) {
        val clean = name.trim()
        if (clean.isNotEmpty()) dao.rename(id, clean)
    }

    suspend fun deletePlaylist(id: Long) = dao.deletePlaylist(id)

    suspend fun duplicatePlaylist(id: Long) = db.withTransaction {
        val src = dao.playlist(id)
        if (src != null) {
            val newId = dao.insertPlaylist(PlaylistEntity(name = "${src.name} copy", createdAt = now()))
            dao.insertTracks(dao.tracksOf(id).map { PlaylistTrackEntity(playlistId = newId, songId = it.songId, position = it.position) })
        }
    }

    suspend fun removeTrack(trackId: Long) = dao.removeTrack(trackId)

    suspend fun moveTrack(playlistId: Long, trackId: Long, delta: Int) = db.withTransaction {
        val list = dao.tracksOf(playlistId).toMutableList()
        val i = list.indexOfFirst { it.id == trackId }
        val j = i + delta
        if (i >= 0 && j in list.indices) {
            val a = list[i]
            list[i] = list[j]
            list[j] = a
            list.forEachIndexed { index, t -> dao.setPosition(t.id, index) }
        }
    }

    suspend fun moveTrackTo(playlistId: Long, trackId: Long, toIndex: Int) = db.withTransaction {
        val list = dao.tracksOf(playlistId).toMutableList()
        val from = list.indexOfFirst { it.id == trackId }
        if (from >= 0 && toIndex in list.indices && from != toIndex) {
            list.add(toIndex, list.removeAt(from))
            list.forEachIndexed { index, t -> dao.setPosition(t.id, index) }
        }
    }

    // ---- Saved queue ----
    suspend fun saveQueue(ids: List<Long>, currentIndex: Int, positionMs: Long) = db.withTransaction {
        dao.clearQueue()
        dao.insertQueue(ids.mapIndexed { i, id -> QueueItemEntity(i, id) })
        dao.saveQueueState(QueueStateEntity(0, currentIndex, positionMs))
    }

    suspend fun savedQueueIds(): List<Long> = dao.queueIds()
    suspend fun savedQueueState(): QueueStateEntity? = dao.queueState()

    // ---- Search history ----
    suspend fun addSearch(text: String) {
        val clean = text.trim()
        if (clean.length >= 2) dao.addSearch(SearchEntity(clean, now()))
    }

    suspend fun clearSearches() = dao.clearSearches()
}
