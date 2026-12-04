package com.aura.player.data

import android.content.Context
import android.net.Uri
import com.aura.player.data.db.AuraDatabase
import com.aura.player.data.db.FavoriteEntity
import com.aura.player.data.db.LyricsEntity
import com.aura.player.data.db.MetadataOverrideEntity
import com.aura.player.data.db.PlayEntity
import com.aura.player.data.settings.SettingsRepository
import com.aura.player.domain.model.Song
import com.aura.player.domain.repository.MusicRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Backup / restore of everything the user created: favorites, playlists, history, lyrics, info edits and settings.
 * Songs are saved with title/artist too, so restoring still works if the device's media IDs changed.
 */
@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    db: AuraDatabase,
    private val music: MusicRepository,
    private val userData: UserDataRepository,
    private val settings: SettingsRepository,
) {
    private val dao = db.userDao()

    suspend fun export(destination: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val songs = music.observeLibrary().first().associateBy { it.id }
            fun ref(id: Long): JSONObject = songs[id]?.let {
                JSONObject().put("id", id).put("title", it.title).put("artist", it.artist)
            } ?: JSONObject().put("id", id)

            val tracks = dao.tracksOnce().groupBy { it.playlistId }
            val root = JSONObject()
                .put("app", "AURA").put("version", 1)
                .put("favorites", JSONArray(dao.favoritesOnce().map { ref(it.songId).put("addedAt", it.addedAt) }))
                .put("playlists", JSONArray(dao.playlistsOnce().map { p ->
                    JSONObject().put("name", p.name).put("createdAt", p.createdAt).put(
                        "tracks", JSONArray((tracks[p.id] ?: emptyList()).sortedBy { it.position }.map { ref(it.songId) }),
                    )
                }))
                .put("history", JSONArray(dao.playsOnce().map { ref(it.songId).put("playedAt", it.playedAt) }))
                .put("lyrics", JSONArray(dao.lyricsOnce().map { ref(it.songId).put("text", it.text).put("offsetMs", it.offsetMs) }))
                .put("edits", JSONArray(dao.overridesOnce().map {
                    ref(it.songId).put("newTitle", it.title).put("newArtist", it.artist).put("newAlbum", it.album)
                }))
                .put("settings", settings.toJson(settings.settings.value))
            context.contentResolver.openOutputStream(destination)?.use { it.write(root.toString(2).toByteArray(Charsets.UTF_8)) } != null
        }.getOrDefault(false)
    }

    /** Merges a backup into the current data. Returns a short human summary, or null if the file isn't a valid backup. */
    suspend fun restore(source: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(source)?.use { String(it.readBytes(), Charsets.UTF_8) } ?: return@runCatching null
            val root = JSONObject(text)
            if (root.optString("app") != "AURA") return@runCatching null

            val library = music.observeLibrary().first()
            fun resolve(o: JSONObject): Long? {
                val id = o.optLong("id", -1L)
                val title = o.optString("title")
                val artist = o.optString("artist")
                val byId = library.firstOrNull { it.id == id }
                if (byId != null && (title.isEmpty() || byId.title.equals(title, true))) return byId.id
                if (title.isEmpty()) return byId?.id
                return library.firstOrNull { it.title.equals(title, true) && it.artist.equals(artist, true) }?.id
            }
            fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

            var skipped = 0
            var favs = 0
            root.optJSONArray("favorites").objects().forEach { o ->
                val id = resolve(o)
                if (id == null) skipped++ else { dao.addFavorite(FavoriteEntity(id, o.optLong("addedAt", System.currentTimeMillis()))); favs++ }
            }

            val existingNames = userData.playlists.first().map { it.name }.toSet()
            var lists = 0
            root.optJSONArray("playlists").objects().forEach { p ->
                val name = p.optString("name")
                if (name.isNotEmpty() && name !in existingNames) {
                    val ids = p.optJSONArray("tracks").objects().mapNotNull { resolve(it) }
                    userData.createPlaylist(name, ids)
                    lists++
                }
            }

            val have = dao.playsOnce().map { it.songId to it.playedAt }.toHashSet()
            val newPlays = root.optJSONArray("history").objects().mapNotNull { o ->
                val id = resolve(o) ?: return@mapNotNull null
                val at = o.optLong("playedAt", 0L)
                if ((id to at) in have) null else PlayEntity(songId = id, playedAt = at)
            }
            dao.insertPlays(newPlays)

            var lyricsRestored = 0
            root.optJSONArray("lyrics").objects().forEach { o ->
                val id = resolve(o)
                if (id != null && dao.lyricsCount(id) == 0) {
                    dao.saveLyrics(LyricsEntity(id, o.optString("text"), o.optLong("offsetMs", 0L))); lyricsRestored++
                }
            }
            root.optJSONArray("edits").objects().forEach { o ->
                val id = resolve(o)
                if (id != null) dao.saveMetadataOverride(
                    MetadataOverrideEntity(id, o.optString("newTitle"), o.optString("newArtist"), o.optString("newAlbum")),
                )
            }
            root.optJSONObject("settings")?.let { j -> settings.update { settings.fromJson(j, it) } }

            "Restored $favs favorites, $lists playlists, ${newPlays.size} plays and $lyricsRestored lyrics." +
                if (skipped > 0) " $skipped songs from the backup aren't on this device." else ""
        }.getOrNull()
    }
}
