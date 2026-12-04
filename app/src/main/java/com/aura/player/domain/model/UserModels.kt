package com.aura.player.domain.model

data class PlaylistTrack(val trackId: Long, val songId: Long)

data class PlaylistInfo(val id: Long, val name: String, val tracks: List<PlaylistTrack>)
