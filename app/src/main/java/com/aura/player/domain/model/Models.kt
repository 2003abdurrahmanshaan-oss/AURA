package com.aura.player.domain.model

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val dateAddedSec: Long,
    /** Content URI (not a file path) so playback survives file moves. */
    val uri: String,
    val artworkUri: String,
    /** Folder the file lives in (relative path on Android 10+). Used for folder exclusion. */
    val folder: String = "",
)

data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val artworkUri: String,
    val songCount: Int,
    val latestAddedSec: Long,
)

data class Artist(
    val name: String,
    val songCount: Int,
    val artworkUri: String,
)
