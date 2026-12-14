package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        MemoryEntity::class,
        MemoryFtsEntity::class,
        ConversationTurnEntity::class,
        RoutineEntity::class,
        StudySessionEntity::class,
        DistractionEventEntity::class,
        AuditLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ChanakyaDatabase : RoomDatabase() {
    abstract fun chanakyaDao(): ChanakyaDao

    companion object {
        @Volatile
        private var INSTANCE: ChanakyaDatabase? = null

        fun getInstance(context: Context): ChanakyaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): ChanakyaDatabase {
            return Room.databaseBuilder(
                appContext,
                ChanakyaDatabase::class.java,
                "chanakya_intelligence.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialRoutines(getInstance(appContext).chanakyaDao())
                        }
                    }
                })
                .build()
        }

        private suspend fun seedInitialRoutines(dao: ChanakyaDao) {
            if (dao.getRoutinesOnce().isNotEmpty()) return
            dao.insertRoutine(
                RoutineEntity(
                    name = "JEE Deep Study Mode",
                    triggerPhrase = "Padhai shuru kar",
                    stepsSummary = "Enable Reels/Shorts Shield -> Activate Adult Filter -> Start 45m JEE Focus Timer -> Lower Media Volume",
                    isApproved = true
                )
            )
            dao.insertRoutine(
                RoutineEntity(
                    name = "Night Revision Sprint",
                    triggerPhrase = "Revision mode lagao",
                    stepsSummary = "Start 25m Revision Timer -> Recall Saved Physics/Chem Formulas -> Mute Distractions",
                    isApproved = true
                )
            )
            dao.insertRoutine(
                RoutineEntity(
                    name = "XTRAY Dev Workspace",
                    triggerPhrase = "Coding setup kholo",
                    stepsSummary = "Preview Termux Status -> Open Termux -> Check Local Server Health",
                    isApproved = true
                )
            )
        }
    }
}
