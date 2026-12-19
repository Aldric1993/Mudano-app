package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.SocialAppEntity
import com.example.data.model.WorkspacePresetEntity

@Database(
    entities = [SocialAppEntity::class, WorkspacePresetEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class UnifyDatabase : RoomDatabase() {
    abstract fun unifyDao(): UnifyDao

    companion object {
        @Volatile
        private var INSTANCE: UnifyDatabase? = null

        fun getInstance(context: Context): UnifyDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    UnifyDatabase::class.java,
                    "unify_hub.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
