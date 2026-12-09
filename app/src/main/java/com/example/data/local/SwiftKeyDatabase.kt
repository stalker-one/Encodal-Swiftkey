package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LearnedWordEntity::class,
        BigramEntity::class,
        EmojiAffinityEntity::class,
        ClipboardItemEntity::class,
        SavedAiCreationEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SwiftKeyDatabase : RoomDatabase() {
    abstract fun swiftKeyDao(): SwiftKeyDao

    companion object {
        @Volatile
        private var INSTANCE: SwiftKeyDatabase? = null

        fun getInstance(context: Context): SwiftKeyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SwiftKeyDatabase::class.java,
                    "encodal_swiftkey.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
