package com.ghostmode.launcher.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** A home-screen environment. [accent] is an ARGB color that tints the whole screen. */
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val accent: Long,
    val sortOrder: Int
)

/** One app on one profile's home screen. A package can appear once per profile. */
@Entity(
    tableName = "profile_apps",
    primaryKeys = ["profileId", "packageName"],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class ProfileApp(
    val profileId: Long,
    val packageName: String,
    val position: Int
)

/** Key-value settings, such as which profile is active. */
@Entity(tableName = "app_prefs")
data class Pref(
    @PrimaryKey val key: String,
    val value: String
)

data class ProfileWithApps(
    @Embedded val profile: ProfileEntity,
    @Relation(parentColumn = "id", entityColumn = "profileId")
    val apps: List<ProfileApp>
)

@Dao
interface GhostDao {

    @Transaction
    @Query("SELECT * FROM profiles ORDER BY sortOrder, id")
    fun observeProfiles(): Flow<List<ProfileWithApps>>

    @Query("SELECT value FROM app_prefs WHERE key = :key")
    fun observePref(key: String): Flow<String?>

    @Upsert
    suspend fun setPref(pref: Pref)

    @Query("SELECT COUNT(*) FROM profiles")
    suspend fun profileCount(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM profiles")
    suspend fun nextSortOrder(): Int

    @Insert
    suspend fun insertProfile(profile: ProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: ProfileEntity)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun deleteProfile(id: Long)

    @Query("DELETE FROM profile_apps WHERE profileId = :id")
    suspend fun clearApps(id: Long)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM profile_apps WHERE profileId = :profileId")
    suspend fun nextPosition(profileId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addApp(app: ProfileApp)

    @Query("DELETE FROM profile_apps WHERE profileId = :profileId AND packageName = :packageName")
    suspend fun removeApp(profileId: Long, packageName: String)
}

@Database(
    entities = [ProfileEntity::class, ProfileApp::class, Pref::class],
    version = 1,
    exportSchema = false
)
abstract class GhostDatabase : RoomDatabase() {

    abstract fun dao(): GhostDao

    companion object {
        @Volatile
        private var instance: GhostDatabase? = null

        fun get(context: Context): GhostDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GhostDatabase::class.java,
                    "ghost_mode.db"
                ).build().also { instance = it }
            }
    }
}
