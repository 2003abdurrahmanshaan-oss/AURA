package com.aura.player.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.aura.player.data.db.ArtworkOverrideEntity
import com.aura.player.data.db.AuraDatabase
import com.aura.player.data.db.MetadataOverrideEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Title / artist / album and cover edits. They are saved inside AURA and applied everywhere in the app;
 * the audio files themselves are not modified (that would need write access to each file).
 */
@Singleton
class MetadataRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    db: AuraDatabase,
) {
    private val dao = db.userDao()

    suspend fun saveInfo(songId: Long, title: String, artist: String, album: String) =
        dao.saveMetadataOverride(MetadataOverrideEntity(songId, title.trim(), artist.trim(), album.trim()))

    suspend fun resetInfo(songId: Long) = dao.deleteMetadataOverride(songId)

    suspend fun setArtwork(albumId: Long, source: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
            val bitmap = context.contentResolver.openInputStream(source)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching false
            val dir = File(context.filesDir, "artwork").apply { mkdirs() }
            val file = File(dir, "${albumId}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            val old = dao.artworkOverride(albumId)
            dao.saveArtworkOverride(ArtworkOverrideEntity(albumId, file.absolutePath))
            old?.let { File(it.path).delete() }
            true
        }.getOrDefault(false)
    }

    suspend fun clearArtwork(albumId: Long) = withContext(Dispatchers.IO) {
        dao.artworkOverride(albumId)?.let { File(it.path).delete() }
        dao.deleteArtworkOverride(albumId)
    }
}
