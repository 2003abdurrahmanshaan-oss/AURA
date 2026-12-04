package com.aura.player.domain.repository

import com.aura.player.domain.model.Song
import kotlinx.coroutines.flow.Flow

interface MusicRepository {
    /** Emits the current library and re-emits whenever the system media index changes or [refresh] is called. */
    fun observeSongs(): Flow<List<Song>>

    /** Every audio file on the device with edits applied, including excluded folders and hidden songs. */
    fun observeLibrary(): Flow<List<Song>>

    /** Re-reads the library (e.g. after permission is granted or the user taps "Rescan"). */
    fun refresh()
}
