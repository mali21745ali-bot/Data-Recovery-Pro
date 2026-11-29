package com.example.data.local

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

@Entity(tableName = "scan_sessions")
data class ScanSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scanType: String,
    val categoryFilter: String,
    val startedAt: Long,
    val completedAt: Long,
    val filesExamined: Int,
    val photosFound: Int,
    val videosFound: Int,
    val documentsFound: Int,
    val audioFound: Int,
    val totalBytesFound: Long,
    val wasCancelled: Boolean
) {
    val totalFound: Int get() = photosFound + videosFound + documentsFound + audioFound
}

@Entity(tableName = "recovery_records")
data class RecoveryRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val category: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sourceUri: String,
    val destinationUri: String,
    val destinationDisplayPath: String,
    val recoveredAt: Long,
    val status: String,
    val errorMessage: String? = null
)

@Dao
interface RecoveryDao {
    @Query("SELECT * FROM scan_sessions ORDER BY completedAt DESC")
    fun getAllScanSessions(): Flow<List<ScanSessionEntity>>

    @Query("SELECT * FROM scan_sessions ORDER BY completedAt DESC LIMIT 5")
    fun getRecentScanSessions(): Flow<List<ScanSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScanSession(session: ScanSessionEntity): Long

    @Query("DELETE FROM scan_sessions WHERE id = :id")
    suspend fun deleteScanSession(id: Long)

    @Query("DELETE FROM scan_sessions")
    suspend fun clearScanSessions()

    @Query("SELECT * FROM recovery_records ORDER BY recoveredAt DESC")
    fun getAllRecoveryRecords(): Flow<List<RecoveryRecordEntity>>

    @Query("SELECT * FROM recovery_records ORDER BY recoveredAt DESC LIMIT 5")
    fun getRecentRecoveryRecords(): Flow<List<RecoveryRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecoveryRecord(record: RecoveryRecordEntity): Long

    @Query("DELETE FROM recovery_records WHERE id = :id")
    suspend fun deleteRecoveryRecord(id: Long)

    @Query("DELETE FROM recovery_records")
    suspend fun clearRecoveryRecords()
}

@Database(
    entities = [ScanSessionEntity::class, RecoveryRecordEntity::class],
    version = 1,
    exportSchema = false
)
abstract class RecoveryDatabase : RoomDatabase() {
    abstract fun recoveryDao(): RecoveryDao

    companion object {
        @Volatile
        private var INSTANCE: RecoveryDatabase? = null

        fun getInstance(context: Context): RecoveryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RecoveryDatabase::class.java,
                    "data_recovery_pro.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class RecoveryRepository(private val dao: RecoveryDao) {
    val allScanSessions: Flow<List<ScanSessionEntity>> = dao.getAllScanSessions()
    val recentScanSessions: Flow<List<ScanSessionEntity>> = dao.getRecentScanSessions()
    val allRecoveryRecords: Flow<List<RecoveryRecordEntity>> = dao.getAllRecoveryRecords()
    val recentRecoveryRecords: Flow<List<RecoveryRecordEntity>> = dao.getRecentRecoveryRecords()

    suspend fun recordScanSession(session: ScanSessionEntity): Long = dao.insertScanSession(session)

    suspend fun deleteScanSession(id: Long) = dao.deleteScanSession(id)

    suspend fun recordRecovery(record: RecoveryRecordEntity): Long = dao.insertRecoveryRecord(record)

    suspend fun deleteRecoveryRecord(id: Long) = dao.deleteRecoveryRecord(id)

    suspend fun clearAllHistory() {
        dao.clearScanSessions()
        dao.clearRecoveryRecords()
    }
}
