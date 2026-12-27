package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LocalBookmarkRow::class,
        LocalHistoryRow::class,
        LocalDomainRow::class
    ],
    version = 1,
    exportSchema = false
)
abstract class Hh3dLocalDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): LocalBookmarkDao
    abstract fun historyDao(): LocalHistoryDao
    abstract fun domainDao(): LocalDomainDao

    companion object {
        @Volatile
        private var instance: Hh3dLocalDatabase? = null

        fun getInstance(context: Context): Hh3dLocalDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    Hh3dLocalDatabase::class.java,
                    "hh3d_guest_local.db"
                )
                    .build()
                    .also { instance = it }
            }
    }
}
