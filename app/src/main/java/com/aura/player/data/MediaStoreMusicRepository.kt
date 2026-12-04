package com.aura.player.data

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.aura.player.data.db.AuraDatabase
import com.aura.player.data.settings.SettingsRepository
import com.aura.player.domain.model.Song
import com.aura.player.domain.repository.MusicRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads audio from MediaStore. Uses content URIs only (never raw file paths).
 * Phase 2 will add Room-backed caching, metadata and duplicate detection on top of this.
 */
@Singleton
class MediaStoreMusicRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    db: AuraDatabase,
    private val settings: SettingsRepository,
) : MusicRepository {
    private val dao = db.userDao()

    private val refreshTick = MutableStateFlow(0)

    private val collection =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** One shared MediaStore query for every screen, instead of one per collector. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val library: Flow<List<Song>> = combine(
        refreshTick.flatMapLatest { songsFlow() }, dao.metadataOverrides(), dao.artworkOverrides(),
    ) { songs, infoEdits, artEdits ->
        val info = infoEdits.associateBy { it.songId }
        val art = artEdits.associate { it.albumId to it.path }
        songs.map { s ->
            val o = info[s.id]
            s.copy(
                title = o?.title ?: s.title,
                artist = o?.artist ?: s.artist,
                album = o?.album ?: s.album,
                artworkUri = art[s.albumId]?.let { "file://$it" } ?: s.artworkUri,
            )
        }
    }.flowOn(Dispatchers.Default).shareIn(appScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    /** What the app shows: the library minus excluded folders and hidden songs. */
    private val shared: Flow<List<Song>> = combine(
        library, settings.settings.map { it.excludedFolders to it.hiddenSongs }.distinctUntilChanged(),
    ) { songs, filters ->
        songs.filter { it.folder !in filters.first && it.id !in filters.second }
    }.flowOn(Dispatchers.Default).shareIn(appScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    override fun observeSongs(): Flow<List<Song>> = shared
    override fun observeLibrary(): Flow<List<Song>> = library

    override fun refresh() {
        refreshTick.value += 1
    }

    private fun songsFlow(): Flow<List<Song>> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                launch(Dispatchers.IO) { send(querySongs()) }
            }
        }
        context.contentResolver.registerContentObserver(collection, true, observer)
        launch(Dispatchers.IO) { send(querySongs()) }
        awaitClose { context.contentResolver.unregisterContentObserver(observer) }
    }

    private fun querySongs(): List<Song> {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        val sort = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        val result = ArrayList<Song>()
        try {
            context.contentResolver.query(collection, projection, selection, null, sort)?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val addedCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val folderCol = c.getColumnIndexOrThrow(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA,
                )
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val albumId = c.getLong(albumIdCol)
                    result += Song(
                        id = id,
                        title = c.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown title",
                        artist = c.getString(artistCol).cleanUnknown("Unknown artist"),
                        album = c.getString(albumCol).cleanUnknown("Unknown album"),
                        albumId = albumId,
                        durationMs = c.getLong(durCol),
                        dateAddedSec = c.getLong(addedCol),
                        uri = ContentUris.withAppendedId(collection, id).toString(),
                        artworkUri = "content://media/external/audio/albumart/$albumId",
                        folder = c.getString(folderCol).toFolder(),
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission missing or revoked: show an empty library; UI explains how to fix it.
        }
        return result
    }

    /** Android 10+ gives "Music/Rock/"; older versions give a full file path whose parent folder we use. */
    private fun String?.toFolder(): String = when {
        this.isNullOrBlank() -> ""
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> this.trimEnd('/')
        else -> java.io.File(this).parent ?: ""
    }

    private fun String?.cleanUnknown(fallback: String): String =
        if (this.isNullOrBlank() || this == "<unknown>") fallback else this
}
