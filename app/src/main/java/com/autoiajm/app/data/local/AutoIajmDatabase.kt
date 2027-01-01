package com.autoiajm.app.data.local

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY timestamp DESC")
    fun getAllMemories(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY timestamp DESC LIMIT :cuantas")
    suspend fun ultimas(cuantas: Int): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryEntity)

    @Delete
    suspend fun deleteMemory(memory: MemoryEntity)
}

@Database(entities = [MemoryEntity::class], version = 1, exportSchema = false)
abstract class AutoIajmDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao

    companion object {
        @Volatile
        private var unica: AutoIajmDatabase? = null

        fun abrir(context: Context): AutoIajmDatabase = unica ?: synchronized(this) {
            unica ?: Room.databaseBuilder(
                context.applicationContext, AutoIajmDatabase::class.java, "autoiajm.db"
            ).build().also { unica = it }
        }
    }
}
