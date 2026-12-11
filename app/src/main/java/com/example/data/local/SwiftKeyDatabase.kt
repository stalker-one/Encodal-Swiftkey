package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LearnedWordEntity::class,
        BigramEntity::class,
        EmojiAffinityEntity::class,
        ClipboardItemEntity::class,
        SavedAiCreationEntity::class,
        TextShortcutEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class SwiftKeyDatabase : RoomDatabase() {
    abstract fun swiftKeyDao(): SwiftKeyDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `text_shortcuts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `trigger` TEXT NOT NULL,
                        `triggerLower` TEXT NOT NULL,
                        `expandedText` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_text_shortcuts_triggerLower` ON `text_shortcuts` (`triggerLower`)"
                )
            }
        }

        @Volatile
        private var INSTANCE: SwiftKeyDatabase? = null

        fun getInstance(context: Context): SwiftKeyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SwiftKeyDatabase::class.java,
                    "encodal_swiftkey.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

