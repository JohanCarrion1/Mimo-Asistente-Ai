package com.kai.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ConversationEntity::class, ChatMessageEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class KaiDatabase : RoomDatabase() {

    abstract fun chatDao(): ChatDao

    companion object {
        @Volatile
        private var instance: KaiDatabase? = null

        private val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Keep legacy rows, whose account cannot be determined, outside every signed-in history.
                db.execSQL("ALTER TABLE conversations ADD COLUMN ownerUid TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX index_conversations_ownerUid ON conversations(ownerUid)")
            }
        }

        fun get(context: Context): KaiDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    KaiDatabase::class.java,
                    "kai.db",
                ).addMigrations(migration1To2).build().also { instance = it }
            }
    }
}
