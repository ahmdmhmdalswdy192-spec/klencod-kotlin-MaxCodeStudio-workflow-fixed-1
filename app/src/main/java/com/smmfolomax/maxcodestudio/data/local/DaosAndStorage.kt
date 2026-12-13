package com.smmfolomax.maxcodestudio.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.smmfolomax.maxcodestudio.domain.model.BuildEntity
import com.smmfolomax.maxcodestudio.domain.model.ChatMessageEntity
import com.smmfolomax.maxcodestudio.domain.model.ProjectEntity
import kotlinx.coroutines.flow.Flow

class MaxCodeTypeConverters {
    @TypeConverter
    fun projectTemplateToString(value: com.smmfolomax.maxcodestudio.domain.model.ProjectTemplate): String = value.name

    @TypeConverter
    fun stringToProjectTemplate(value: String): com.smmfolomax.maxcodestudio.domain.model.ProjectTemplate =
        com.smmfolomax.maxcodestudio.domain.model.ProjectTemplate.valueOf(value)

    @TypeConverter
    fun buildStatusToString(value: com.smmfolomax.maxcodestudio.domain.model.BuildStatus): String = value.name

    @TypeConverter
    fun stringToBuildStatus(value: String): com.smmfolomax.maxcodestudio.domain.model.BuildStatus =
        com.smmfolomax.maxcodestudio.domain.model.BuildStatus.valueOf(value)
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    suspend fun getProject(projectId: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity)

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProject(projectId: String)
}

@Dao
interface BuildDao {
    @Query("SELECT * FROM builds WHERE projectId = :projectId ORDER BY startedAt DESC")
    fun observeBuilds(projectId: String): Flow<List<BuildEntity>>

    @Query("SELECT * FROM builds ORDER BY startedAt DESC")
    fun observeAllBuilds(): Flow<List<BuildEntity>>

    @Query("SELECT * FROM builds WHERE id = :buildId LIMIT 1")
    suspend fun getBuild(buildId: String): BuildEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuild(build: BuildEntity)

    @Update
    suspend fun updateBuild(build: BuildEntity)

    @Query("DELETE FROM builds WHERE id = :buildId")
    suspend fun deleteBuild(buildId: String)
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY createdAt ASC")
    fun observeMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages")
    suspend fun clearMessages()
}

@Database(
    entities = [ProjectEntity::class, BuildEntity::class, ChatMessageEntity::class],
    version = 1,
    exportSchema = true
)
@TypeConverters(MaxCodeTypeConverters::class)
abstract class MaxCodeDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun buildDao(): BuildDao
    abstract fun chatMessageDao(): ChatMessageDao

    companion object {
        @Volatile
        private var INSTANCE: MaxCodeDatabase? = null

        fun getInstance(context: Context): MaxCodeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MaxCodeDatabase::class.java,
                    "maxcode_studio.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class SecurePreferences(context: Context) {
    private val preferences = EncryptedSharedPreferences.create(
        context.applicationContext,
        "maxcode_secure_preferences",
        MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun putString(key: String, value: String) {
        preferences.edit().putString(key, value).apply()
    }

    fun getString(key: String, defaultValue: String? = null): String? {
        return preferences.getString(key, defaultValue)
    }

    fun putBoolean(key: String, value: Boolean) {
        preferences.edit().putBoolean(key, value).apply()
    }

    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean {
        return preferences.getBoolean(key, defaultValue)
    }

    fun remove(key: String) {
        preferences.edit().remove(key).apply()
    }

    fun clear() {
        preferences.edit().clear().apply()
    }
}
