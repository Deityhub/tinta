package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [WallpaperEntity::class], version = 1, exportSchema = false)
abstract class PrismWallDatabase : RoomDatabase() {
    abstract fun wallpaperDao(): WallpaperDao

    companion object {
        @Volatile
        private var instance: PrismWallDatabase? = null

        fun getInstance(context: Context): PrismWallDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PrismWallDatabase::class.java,
                    "prismwall.db",
                ).build().also { instance = it }
            }
        }
    }
}
