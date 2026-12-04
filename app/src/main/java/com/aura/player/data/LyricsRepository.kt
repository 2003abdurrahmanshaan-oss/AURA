package com.aura.player.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.aura.player.data.db.AuraDatabase
import com.aura.player.data.db.LyricsEntity
import com.aura.player.domain.model.ParsedLyrics
import com.aura.player.domain.model.parseLyrics
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

enum class LyricsSource { None, Embedded, Saved }

data class LyricsData(
    val source: LyricsSource,
    val raw: String,
    val offsetMs: Long,
    val parsed: ParsedLyrics,
)

/** Lyrics priority: lyrics the user imported/edited (saved in the database) > lyrics embedded in the file. */
@Singleton
class LyricsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    db: AuraDatabase,
) {
    private val dao = db.userDao()

    private fun songUri(id: Long): Uri =
        ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)

    fun observe(songId: Long): Flow<LyricsData> = dao.lyricsFlow(songId).map { saved ->
        if (saved != null) {
            LyricsData(LyricsSource.Saved, saved.text, saved.offsetMs, parseLyrics(saved.text))
        } else {
            val embedded = EmbeddedLyricsReader.read(context, songUri(songId))
            if (embedded != null) LyricsData(LyricsSource.Embedded, embedded, 0L, parseLyrics(embedded))
            else LyricsData(LyricsSource.None, "", 0L, ParsedLyrics(emptyList(), "", false))
        }
    }.flowOn(Dispatchers.IO)

    suspend fun save(songId: Long, text: String, offsetMs: Long) {
        if (text.isBlank()) dao.deleteLyrics(songId) else dao.saveLyrics(LyricsEntity(songId, text, offsetMs))
    }

    /** Changes the sync offset. If the lyrics are still embedded, they are first copied into saved lyrics. */
    suspend fun setOffset(songId: Long, current: LyricsData, newOffsetMs: Long) {
        if (current.source == LyricsSource.None) return
        dao.saveLyrics(LyricsEntity(songId, current.raw, newOffsetMs))
    }

    suspend fun delete(songId: Long) = dao.deleteLyrics(songId)

    /** Reads a text/.lrc document the user picked (Storage Access Framework). */
    suspend fun importFrom(songId: Long, source: Uri, offsetMs: Long): Boolean = withContext(Dispatchers.IO) {
        val text = runCatching {
            context.contentResolver.openInputStream(source)?.use { it.readBytes().take(2_000_000).toByteArray().toString(Charsets.UTF_8) }
        }.getOrNull() ?: return@withContext false
        if (text.isBlank()) return@withContext false
        dao.saveLyrics(LyricsEntity(songId, text.removePrefix("\uFEFF"), offsetMs))
        true
    }

    suspend fun exportTo(destination: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(destination)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
        }.getOrDefault(false)
    }

    suspend fun currentSaved(songId: Long): LyricsEntity? = dao.lyricsFlow(songId).first()
}
