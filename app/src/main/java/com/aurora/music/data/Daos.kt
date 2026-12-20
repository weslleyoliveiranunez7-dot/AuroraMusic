package com.aurora.music.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class PlayRow(val trackId: Long, val playedAt: Long)

@Dao
interface FavoriteDao {
    @Query("SELECT trackId FROM favorites ORDER BY addedAt DESC")
    fun observeIds(): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE trackId = :trackId")
    suspend fun remove(trackId: Long)
}

@Dao
interface HistoryDao {
    @Insert
    suspend fun insert(entity: HistoryEntity)

    /** Histórico completo (até o limite do trim): base das playlists inteligentes. */
    @Query("SELECT trackId, playedAt FROM history ORDER BY playedAt DESC")
    fun observeAll(): Flow<List<PlayRow>>

    @Query("SELECT trackId FROM history ORDER BY playedAt DESC LIMIT 200")
    fun observeRecent(): Flow<List<Long>>

    @Query("DELETE FROM history WHERE id NOT IN (SELECT id FROM history ORDER BY playedAt DESC LIMIT 5000)")
    suspend fun trim()
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId, orderIndex")
    fun observeEntries(): Flow<List<PlaylistTrackEntity>>

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTrack(entry: PlaylistTrackEntity)

    @Query("SELECT COALESCE(MAX(orderIndex), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun nextIndex(playlistId: Long): Int

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrack(playlistId: Long, trackId: Long)
}

@Dao
abstract class QueueDao {
    @Query("SELECT * FROM queue_items ORDER BY orderIndex")
    abstract suspend fun getQueue(): List<QueueItemEntity>

    @Query("DELETE FROM queue_items")
    abstract suspend fun clearQueue()

    @Insert
    abstract suspend fun insertQueue(items: List<QueueItemEntity>)

    @Transaction
    open suspend fun replaceQueue(items: List<QueueItemEntity>) {
        clearQueue()
        insertQueue(items)
    }

    @Query("SELECT * FROM playback_state WHERE id = 1")
    abstract suspend fun getState(): PlaybackStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun saveState(state: PlaybackStateEntity)
}
