package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `applied_history` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `wallpaperId` TEXT NOT NULL,
                `target` TEXT NOT NULL,
                `appliedAt` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `prompt` TEXT NOT NULL,
                `style` TEXT NOT NULL,
                `aspectRatio` TEXT NOT NULL,
                `resolution` TEXT NOT NULL,
                `localPath` TEXT,
                `width` INTEGER NOT NULL,
                `height` INTEGER NOT NULL,
                `isUserGenerated` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `collections` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `wallpaper_collection_cross_ref` (
                `collectionId` TEXT NOT NULL,
                `wallpaperId` TEXT NOT NULL,
                `addedAt` INTEGER NOT NULL,
                PRIMARY KEY(`collectionId`, `wallpaperId`),
                FOREIGN KEY(`collectionId`) REFERENCES `collections`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_wallpaper_collection_cross_ref_wallpaperId` ON `wallpaper_collection_cross_ref` (`wallpaperId`)",
        )
    }
}

@Database(
    entities = [
        WallpaperEntity::class,
        AppliedWallpaperEntity::class,
        CollectionEntity::class,
        WallpaperCollectionCrossRef::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class PrismWallDatabase : RoomDatabase() {
    abstract fun wallpaperDao(): WallpaperDao
    abstract fun appliedWallpaperDao(): AppliedWallpaperDao
    abstract fun collectionDao(): CollectionDao

    companion object {
        @Volatile
        private var instance: PrismWallDatabase? = null

        fun getInstance(context: Context): PrismWallDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PrismWallDatabase::class.java,
                    "prismwall.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
