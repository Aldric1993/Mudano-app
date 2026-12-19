package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.EpisodeCommentEntity
import com.example.data.model.EpisodeStateEntity
import com.example.data.model.RewardTransactionEntity
import com.example.data.model.SeriesStateEntity
import com.example.data.model.WalletStateEntity

@Database(
    entities = [
        SeriesStateEntity::class,
        EpisodeStateEntity::class,
        EpisodeCommentEntity::class,
        WalletStateEntity::class,
        RewardTransactionEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class MeloDatabase : RoomDatabase() {
    abstract fun meloDao(): MeloDao

    companion object {
        @Volatile
        private var INSTANCE: MeloDatabase? = null

        fun getInstance(context: Context): MeloDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MeloDatabase::class.java,
                    "meloreels.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
