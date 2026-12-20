package com.aurora.music.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

/** Favoritos, histórico e playlists (Room). Os IDs são os do MediaStore. */
class MusicRepository(context: Context) {
    private val db = AppDatabase.get(context)

    val favoriteIds: Flow<List<Long>> = db.favorites().observeIds()
    val historyIds: Flow<List<Long>> = db.history().observeRecent()
    val plays: Flow<List<PlayRow>> = db.history().observeAll()
    val playlists: Flow<List<PlaylistEntity>> = db.playlists().observePlaylists()
    val playlistEntries: Flow<List<PlaylistTrackEntity>> = db.playlists().observeEntries()

    suspend fun toggleFavorite(trackId: Long, currentlyFavorite: Boolean) {
        if (currentlyFavorite) db.favorites().remove(trackId)
        else db.favorites().add(FavoriteEntity(trackId, System.currentTimeMillis()))
    }

    suspend fun createPlaylist(name: String): Long =
        db.playlists().insertPlaylist(PlaylistEntity(name = name.trim(), createdAt = System.currentTimeMillis()))

    suspend fun deletePlaylist(id: Long) = db.playlists().deletePlaylist(id)

    suspend fun addToPlaylist(playlistId: Long, trackId: Long) {
        val next = db.playlists().nextIndex(playlistId)
        db.playlists().addTrack(PlaylistTrackEntity(playlistId, trackId, next))
    }

    suspend fun removeFromPlaylist(playlistId: Long, trackId: Long) =
        db.playlists().removeTrack(playlistId, trackId)
}
