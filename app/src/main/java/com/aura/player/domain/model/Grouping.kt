package com.aura.player.domain.model

fun List<Song>.toAlbums(): List<Album> =
    groupBy { it.albumId }.map { (id, songs) ->
        val first = songs.first()
        Album(
            id = id,
            title = first.album,
            artist = songs.groupingBy { it.artist }.eachCount().maxByOrNull { it.value }?.key ?: first.artist,
            artworkUri = first.artworkUri,
            songCount = songs.size,
            latestAddedSec = songs.maxOf { it.dateAddedSec },
        )
    }

fun List<Song>.toArtists(): List<Artist> =
    groupBy { it.artist }.map { (name, songs) ->
        Artist(name = name, songCount = songs.size, artworkUri = songs.first().artworkUri)
    }

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val m = totalSec / 60
    val s = totalSec % 60
    return "%d:%02d".format(m, s)
}
