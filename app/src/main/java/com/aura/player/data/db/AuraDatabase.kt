package com.aura.player.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** Only IDs are stored; song metadata always comes from the system media index (content URIs stay valid). */
@Entity(tableName = "favorites")
data class FavoriteEntity(@PrimaryKey val songId: Long, val addedAt: Long)

@Entity(tableName = "play_history", indices = [Index("songId"), Index("playedAt")])
data class PlayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val songId: Long,
    val playedAt: Long,
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)

@Entity(
    tableName = "playlist_tracks",
    indices = [Index("playlistId")],
    foreignKeys = [ForeignKey(PlaylistEntity::class, ["id"], ["playlistId"], onDelete = ForeignKey.CASCADE)],
)
data class PlaylistTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val songId: Long,
    val position: Int,
)

@Entity(tableName = "queue_items")
data class QueueItemEntity(@PrimaryKey val position: Int, val songId: Long)

@Entity(tableName = "queue_state")
data class QueueStateEntity(@PrimaryKey val id: Int = 0, val currentIndex: Int, val positionMs: Long)

@Entity(tableName = "search_history")
data class SearchEntity(@PrimaryKey val text: String, val searchedAt: Long)

@Entity(tableName = "lyrics")
data class LyricsEntity(@PrimaryKey val songId: Long, val text: String, val offsetMs: Long)

@Entity(tableName = "metadata_overrides")
data class MetadataOverrideEntity(@PrimaryKey val songId: Long, val title: String, val artist: String, val album: String)

@Entity(tableName = "artwork_overrides")
data class ArtworkOverrideEntity(@PrimaryKey val albumId: Long, val path: String)

data class PlayCount(val songId: Long, val plays: Int)

@Dao
interface UserDao {
    // Favorites
    @Query("SELECT songId FROM favorites ORDER BY addedAt DESC") fun favoriteIds(): Flow<List<Long>>
    @Query("SELECT COUNT(*) FROM favorites WHERE songId = :id") suspend fun isFavorite(id: Long): Int
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun addFavorite(e: FavoriteEntity)
    @Query("DELETE FROM favorites WHERE songId = :id") suspend fun removeFavorite(id: Long)

    // History
    @Insert suspend fun insertPlay(e: PlayEntity)
    @Query("SELECT songId FROM play_history GROUP BY songId ORDER BY MAX(playedAt) DESC LIMIT 100")
    fun recentlyPlayedIds(): Flow<List<Long>>
    @Query("SELECT songId, COUNT(*) AS plays FROM play_history GROUP BY songId ORDER BY plays DESC, MAX(playedAt) DESC LIMIT 200")
    fun playCounts(): Flow<List<PlayCount>>

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC") fun playlists(): Flow<List<PlaylistEntity>>
    @Query("SELECT * FROM playlist_tracks") fun allTracks(): Flow<List<PlaylistTrackEntity>>
    @Query("SELECT * FROM playlists WHERE id = :id") suspend fun playlist(id: Long): PlaylistEntity?
    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :id ORDER BY position") suspend fun tracksOf(id: Long): List<PlaylistTrackEntity>
    @Insert suspend fun insertPlaylist(e: PlaylistEntity): Long
    @Insert suspend fun insertTracks(list: List<PlaylistTrackEntity>)
    @Query("UPDATE playlists SET name = :name WHERE id = :id") suspend fun rename(id: Long, name: String)
    @Query("DELETE FROM playlists WHERE id = :id") suspend fun deletePlaylist(id: Long)
    @Query("DELETE FROM playlist_tracks WHERE id = :trackId") suspend fun removeTrack(trackId: Long)
    @Query("UPDATE playlist_tracks SET position = :position WHERE id = :trackId") suspend fun setPosition(trackId: Long, position: Int)

    // Saved queue
    @Query("DELETE FROM queue_items") suspend fun clearQueue()
    @Insert suspend fun insertQueue(list: List<QueueItemEntity>)
    @Query("SELECT songId FROM queue_items ORDER BY position") suspend fun queueIds(): List<Long>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveQueueState(e: QueueStateEntity)
    @Query("SELECT * FROM queue_state WHERE id = 0") suspend fun queueState(): QueueStateEntity?

    // Lyrics (imported or edited by the user)
    @Query("SELECT * FROM lyrics WHERE songId = :id") fun lyricsFlow(id: Long): Flow<LyricsEntity?>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveLyrics(e: LyricsEntity)
    @Query("DELETE FROM lyrics WHERE songId = :id") suspend fun deleteLyrics(id: Long)

    // Metadata + artwork overrides (stored in AURA; the audio files themselves are never modified)
    @Query("SELECT * FROM metadata_overrides") fun metadataOverrides(): Flow<List<MetadataOverrideEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveMetadataOverride(e: MetadataOverrideEntity)
    @Query("DELETE FROM metadata_overrides WHERE songId = :id") suspend fun deleteMetadataOverride(id: Long)
    @Query("SELECT * FROM artwork_overrides") fun artworkOverrides(): Flow<List<ArtworkOverrideEntity>>
    @Query("SELECT * FROM artwork_overrides WHERE albumId = :id") suspend fun artworkOverride(id: Long): ArtworkOverrideEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveArtworkOverride(e: ArtworkOverrideEntity)
    @Query("DELETE FROM artwork_overrides WHERE albumId = :id") suspend fun deleteArtworkOverride(id: Long)

    // Statistics & history
    @Query("SELECT songId, COUNT(*) AS plays FROM play_history GROUP BY songId") fun allPlayCounts(): Flow<List<PlayCount>>
    @Query("SELECT playedAt FROM play_history WHERE playedAt >= :since") fun playTimesSince(since: Long): Flow<List<Long>>
    @Query("SELECT * FROM play_history ORDER BY playedAt DESC LIMIT :limit") fun recentPlays(limit: Int): Flow<List<PlayEntity>>
    @Query("DELETE FROM play_history") suspend fun clearHistory()

    // Backup snapshots
    @Query("SELECT * FROM favorites") suspend fun favoritesOnce(): List<FavoriteEntity>
    @Query("SELECT * FROM playlists") suspend fun playlistsOnce(): List<PlaylistEntity>
    @Query("SELECT * FROM playlist_tracks") suspend fun tracksOnce(): List<PlaylistTrackEntity>
    @Query("SELECT * FROM play_history") suspend fun playsOnce(): List<PlayEntity>
    @Query("SELECT * FROM lyrics") suspend fun lyricsOnce(): List<LyricsEntity>
    @Query("SELECT * FROM metadata_overrides") suspend fun overridesOnce(): List<MetadataOverrideEntity>
    @Query("SELECT COUNT(*) FROM lyrics WHERE songId = :id") suspend fun lyricsCount(id: Long): Int
    @Insert suspend fun insertPlays(list: List<PlayEntity>)

    // Search history
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun addSearch(e: SearchEntity)
    @Query("SELECT text FROM search_history ORDER BY searchedAt DESC LIMIT 12") fun recentSearches(): Flow<List<String>>
    @Query("DELETE FROM search_history") suspend fun clearSearches()
}

@Database(
    entities = [
        FavoriteEntity::class, PlayEntity::class, PlaylistEntity::class, PlaylistTrackEntity::class,
        QueueItemEntity::class, QueueStateEntity::class, SearchEntity::class, LyricsEntity::class,
        MetadataOverrideEntity::class, ArtworkOverrideEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class AuraDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
}
