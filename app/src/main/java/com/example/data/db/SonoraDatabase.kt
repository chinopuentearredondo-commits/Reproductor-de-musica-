package com.example.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "track_meta")
data class TrackMetaEntity(
    @PrimaryKey val trackId: String,
    val rating: Int = 0,
    val lastPlayedMs: Long = 0L,
    val playCount: Int = 0,
    val totalListenedMs: Long = 0L,
)

@Entity(tableName = "daily_listening")
data class DailyListeningEntity(
    @PrimaryKey val dayKey: String, // yyyy-MM-dd
    val durationMs: Long = 0L,
)

@Entity(tableName = "custom_folders")
data class CustomFolderEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val addedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "imported_tracks")
data class ImportedTrackEntity(
    @PrimaryKey val id: String,
    val contentUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val format: String,
    val mimeType: String,
    val folderPath: String,
    val folderName: String,
    val year: Int = 0,
    val dateAddedSec: Long = System.currentTimeMillis() / 1000L,
    val dateModifiedSec: Long = System.currentTimeMillis() / 1000L,
    val fileSizeBytes: Long = 0L,
    val isLocalDemo: Boolean = false,
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: String,
    val orderIndex: Int = 0,
)

@Dao
interface TrackMetaDao {
    @Query("SELECT * FROM track_meta")
    fun observeAll(): Flow<List<TrackMetaEntity>>

    @Query("SELECT * FROM track_meta WHERE trackId = :trackId")
    suspend fun getById(trackId: String): TrackMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TrackMetaEntity)

    @Query("UPDATE track_meta SET rating = :rating WHERE trackId = :trackId")
    suspend fun updateRating(trackId: String, rating: Int)

    @Query("DELETE FROM track_meta")
    suspend fun resetAllStats()
}

@Dao
interface ListeningStatsDao {
    @Query("SELECT * FROM daily_listening ORDER BY dayKey DESC")
    fun observeAllDays(): Flow<List<DailyListeningEntity>>

    @Query("SELECT * FROM daily_listening WHERE dayKey = :dayKey")
    suspend fun getDay(dayKey: String): DailyListeningEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDay(entity: DailyListeningEntity)

    @Query("DELETE FROM daily_listening")
    suspend fun clearAll()
}

@Dao
interface CustomFolderDao {
    @Query("SELECT * FROM custom_folders ORDER BY addedAtMs DESC")
    fun observeFolders(): Flow<List<CustomFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: CustomFolderEntity)

    @Query("DELETE FROM custom_folders WHERE treeUri = :uri")
    suspend fun deleteFolder(uri: String)
}

@Dao
interface ImportedTrackDao {
    @Query("SELECT * FROM imported_tracks")
    fun observeAll(): Flow<List<ImportedTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tracks: List<ImportedTrackEntity>)

    @Query("DELETE FROM imported_tracks WHERE folderPath = :folderPath")
    suspend fun deleteByFolder(folderPath: String)

    @Query("DELETE FROM imported_tracks WHERE isLocalDemo = 1")
    suspend fun deleteLocalDemos()
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_tracks ORDER BY orderIndex ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun updatePlaylistName(playlistId: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTracks(items: List<PlaylistTrackEntity>)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)
}

@Database(
    entities = [
        TrackMetaEntity::class,
        DailyListeningEntity::class,
        CustomFolderEntity::class,
        ImportedTrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SonoraDatabase : RoomDatabase() {
    abstract fun trackMetaDao(): TrackMetaDao
    abstract fun listeningStatsDao(): ListeningStatsDao
    abstract fun customFolderDao(): CustomFolderDao
    abstract fun importedTrackDao(): ImportedTrackDao
    abstract fun playlistDao(): PlaylistDao

    companion object {
        @Volatile
        private var INSTANCE: SonoraDatabase? = null

        fun getInstance(context: Context): SonoraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SonoraDatabase::class.java,
                    "sonora_music.db",
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
