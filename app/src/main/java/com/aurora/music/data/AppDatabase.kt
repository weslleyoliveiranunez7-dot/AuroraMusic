package com.aurora.music.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        HistoryEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        QueueItemEntity::class,
        PlaybackStateEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favorites(): FavoriteDao
    abstract fun history(): HistoryDao
    abstract fun playlists(): PlaylistDao
    abstract fun queue(): QueueDao

    companion object {
        private val instances = HashMap<String, AppDatabase>()

        /** Um banco por perfil; o "main" continua no arquivo antigo, então nada se perde. */
        fun fileName(profileId: String) = if (profileId == "main") "aurora.db" else "aurora_$profileId.db"

        fun get(context: Context): AppDatabase = synchronized(this) {
            com.aurora.music.ui.addons.Profiles.init(context.applicationContext)
            val name = fileName(com.aurora.music.ui.addons.Profiles.current)
            instances.getOrPut(name) { Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name).build() }
        }
    }
}
