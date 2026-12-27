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

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `wallpaper_edit_configs` (
                `wallpaperId` TEXT NOT NULL,
                `scale` REAL NOT NULL,
                `offsetXFraction` REAL NOT NULL,
                `offsetYFraction` REAL NOT NULL,
                `cropAlignment` TEXT NOT NULL,
                `rotationDegrees` INTEGER NOT NULL,
                `flipHorizontal` INTEGER NOT NULL,
                `dimAlpha` REAL NOT NULL,
                `blurRadius` INTEGER NOT NULL,
                `brightness` REAL NOT NULL,
                `contrast` REAL NOT NULL,
                `saturation` REAL NOT NULL,
                `warmth` REAL NOT NULL,
                `vignette` REAL NOT NULL,
                `grain` REAL NOT NULL,
                `topScrimAlpha` REAL NOT NULL,
                `bottomScrimAlpha` REAL NOT NULL,
                `oledBlackBoost` REAL NOT NULL,
                `presetName` TEXT NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`wallpaperId`)
            )
            """.trimIndent(),
        )
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `prompt_recipes` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `promptMode` TEXT NOT NULL,
                `promptText` TEXT NOT NULL,
                `styleName` TEXT NOT NULL,
                `negativePresetsCsv` TEXT NOT NULL,
                `customNegative` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `wallpaper_edit_configs` ADD COLUMN `sharpness` REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE `wallpaper_edit_configs` ADD COLUMN `deband` REAL NOT NULL DEFAULT 0.0")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `custom_editor_looks` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `dimAlpha` REAL NOT NULL,
                `blurRadius` INTEGER NOT NULL,
                `brightness` REAL NOT NULL,
                `contrast` REAL NOT NULL,
                `saturation` REAL NOT NULL,
                `warmth` REAL NOT NULL,
                `vignette` REAL NOT NULL,
                `grain` REAL NOT NULL,
                `topScrimAlpha` REAL NOT NULL,
                `bottomScrimAlpha` REAL NOT NULL,
                `oledBlackBoost` REAL NOT NULL,
                `sharpness` REAL NOT NULL,
                `deband` REAL NOT NULL,
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `wallpapers` ADD COLUMN `isDailyFresh` INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            "UPDATE `wallpapers` SET `isDailyFresh` = 1 WHERE `isUserGenerated` = 1 AND `title` LIKE 'Daily Fresh · %'",
        )
    }
}

@Database(
    entities = [
        WallpaperEntity::class,
        AppliedWallpaperEntity::class,
        CollectionEntity::class,
        WallpaperCollectionCrossRef::class,
        WallpaperEditConfigEntity::class,
        PromptRecipeEntity::class,
        CustomEditorLookEntity::class,
    ],
    version = 7,
    exportSchema = false,
)
abstract class PrismWallDatabase : RoomDatabase() {
    abstract fun wallpaperDao(): WallpaperDao
    abstract fun appliedWallpaperDao(): AppliedWallpaperDao
    abstract fun collectionDao(): CollectionDao
    abstract fun editConfigDao(): WallpaperEditConfigDao
    abstract fun promptRecipeDao(): PromptRecipeDao
    abstract fun customEditorLookDao(): CustomEditorLookDao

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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
