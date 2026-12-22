package com.maditrade.replay.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CandleEntity::class,
        SessionEntity::class,
        DecisionEntity::class,
        ScoreComponentEntity::class,
        StatEntity::class,
        SettingEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ReplayDatabase : RoomDatabase() {
    abstract fun replayDao(): ReplayDao

    companion object {
        @Volatile
        private var INSTANCE: ReplayDatabase? = null

        fun getInstance(context: Context): ReplayDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ReplayDatabase::class.java,
                    "replay_trainer.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
