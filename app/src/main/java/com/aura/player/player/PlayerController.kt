package com.aura.player.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.aura.player.data.UserDataRepository
import com.aura.player.domain.model.Song
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** UI-side handle to the playback service (a Media3 MediaController). Also records history and persists the queue. */
@Singleton
class PlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val holder: PlayerStateHolder,
    private val userData: UserDataRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private var connecting = false
    private val pending = ArrayDeque<(MediaController) -> Unit>()
    private var ticker: Job? = null
    private var persistJob: Job? = null

    /** Persisting is switched on only after the saved queue was restored (or the user started playing). */
    private var persistEnabled = false
    private var lastRecordedId: String? = null
    private var queue: List<NowPlaying> = emptyList()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) queue = buildQueue(player)
            sync(player)
            if (events.containsAny(
                    Player.EVENT_TIMELINE_CHANGED,
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_IS_PLAYING_CHANGED,
                )
            ) persist()
        }
    }

    private fun withController(block: (MediaController) -> Unit) {
        controller?.let { block(it); return }
        pending.addLast(block)
        if (connecting) return
        connecting = true
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            connecting = false
            val c = runCatching { future.get() }.getOrNull()
            if (c != null) {
                controller = c
                c.addListener(listener)
                queue = buildQueue(c)
                sync(c)
                while (pending.isNotEmpty()) pending.removeFirst().invoke(c)
            } else {
                pending.clear()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun MediaItem.toNowPlaying(fallbackDuration: Long = 0L): NowPlaying {
        val md = mediaMetadata
        return NowPlaying(
            mediaId = mediaId,
            title = md.title?.toString() ?: "Unknown title",
            artist = md.artist?.toString() ?: "",
            album = md.albumTitle?.toString() ?: "",
            artworkUri = md.artworkUri?.toString() ?: "",
            durationMs = md.durationMs ?: fallbackDuration,
        )
    }

    private fun buildQueue(player: Player): List<NowPlaying> =
        List(player.mediaItemCount) { i -> player.getMediaItemAt(i).toNowPlaying() }

    private fun sync(player: Player) {
        val item = player.currentMediaItem
        val now = item?.toNowPlaying(player.duration.coerceAtLeast(0L))
        holder.update {
            it.copy(
                current = now,
                isPlaying = player.isPlaying,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                shuffle = player.shuffleModeEnabled,
                repeatMode = player.repeatMode,
                queue = queue,
                currentIndex = player.currentMediaItemIndex.coerceAtLeast(0),
                speed = player.playbackParameters.speed,
            )
        }
        updateTicker(player.isPlaying)

        // Listening history: count a track once it actually starts playing.
        val id = item?.mediaId
        if (player.isPlaying && id != null && id != lastRecordedId) {
            lastRecordedId = id
            id.toLongOrNull()?.let { songId -> scope.launch { userData.recordPlay(songId) } }
        }
    }

    private fun updateTicker(playing: Boolean) {
        if (!playing) { ticker?.cancel(); ticker = null; return }
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                controller?.let { c -> holder.update { it.copy(positionMs = c.currentPosition.coerceAtLeast(0L)) } }
                delay(400)
            }
        }
    }

    private fun persist() {
        if (!persistEnabled) return
        persistJob?.cancel()
        persistJob = scope.launch {
            delay(800)
            val c = controller ?: return@launch
            val ids = List(c.mediaItemCount) { c.getMediaItemAt(it).mediaId.toLongOrNull() ?: 0L }
            userData.saveQueue(ids, c.currentMediaItemIndex.coerceAtLeast(0), c.currentPosition.coerceAtLeast(0L))
        }
    }

    private fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(Uri.parse(artworkUri))
                .setDurationMs(durationMs)
                .build(),
        )
        .build()

    // ---- Playback ----

    fun playQueue(songs: List<Song>, startIndex: Int) {
        if (songs.isEmpty()) return
        val items = songs.map { it.toMediaItem() }
        persistEnabled = true
        lastRecordedId = null
        withController { c ->
            c.setMediaItems(items, startIndex.coerceIn(0, items.lastIndex), 0L)
            c.prepare()
            c.play()
        }
    }

    fun pause() = withController { it.pause() }

    /** Exact playback position right now (the UI state only updates a few times a second). */
    fun livePosition(): Long = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L

    fun setSpeed(speed: Float) = withController { it.setPlaybackSpeed(speed.coerceIn(0.5f, 2f)) }

    fun togglePlay() = withController { if (it.isPlaying) it.pause() else it.play() }
    fun next() = withController { it.seekToNext() }
    fun previous() = withController { it.seekToPrevious() }

    fun seekToFraction(fraction: Float) = withController {
        val target = (fraction.coerceIn(0f, 1f) * holder.state.value.durationMs).toLong()
        it.seekTo(target)
        holder.update { s -> s.copy(positionMs = target) }
    }

    fun seekToMs(positionMs: Long) = withController {
        val target = positionMs.coerceAtLeast(0L)
        it.seekTo(target)
        holder.update { s -> s.copy(positionMs = target) }
    }

    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    // ---- Queue ----

    fun playNext(song: Song) {
        val item = song.toMediaItem()
        persistEnabled = true
        withController { c ->
            if (c.mediaItemCount == 0) {
                c.setMediaItems(listOf(item)); c.prepare(); c.play()
            } else {
                c.addMediaItem(c.currentMediaItemIndex + 1, item)
            }
        }
    }

    fun addToQueue(song: Song) {
        val item = song.toMediaItem()
        persistEnabled = true
        withController { c ->
            if (c.mediaItemCount == 0) {
                c.setMediaItems(listOf(item)); c.prepare(); c.play()
            } else {
                c.addMediaItem(item)
            }
        }
    }

    fun skipToQueueItem(index: Int) = withController {
        if (index in 0 until it.mediaItemCount) { it.seekTo(index, 0L); it.play() }
    }

    fun removeFromQueue(index: Int) = withController {
        if (index in 0 until it.mediaItemCount) it.removeMediaItem(index)
    }

    fun moveInQueue(from: Int, to: Int) = withController {
        if (from in 0 until it.mediaItemCount && to in 0 until it.mediaItemCount) it.moveMediaItem(from, to)
    }

    fun clearQueue() = withController { it.pause(); it.clearMediaItems() }

    /** Restores the queue saved before the app was closed. Paused, at the saved position. */
    fun restoreQueue(allSongs: List<Song>) {
        scope.launch {
            val ids = userData.savedQueueIds()
            val state = userData.savedQueueState()
            val byId = allSongs.associateBy { it.id }
            val songs = ids.mapNotNull { byId[it] }
            if (songs.isEmpty()) { persistEnabled = true; return@launch }
            val wantedId = ids.getOrNull(state?.currentIndex ?: 0)
            val index = songs.indexOfFirst { it.id == wantedId }.coerceAtLeast(0)
            val items = songs.map { it.toMediaItem() }
            val position = if (songs[index].id == wantedId) state?.positionMs ?: 0L else 0L
            withController { c ->
                if (c.mediaItemCount == 0) {
                    c.setMediaItems(items, index, position)
                    c.prepare()
                }
                persistEnabled = true
            }
        }
    }
}
