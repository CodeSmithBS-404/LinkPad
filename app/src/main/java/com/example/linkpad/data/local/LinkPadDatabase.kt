package com.example.linkpad.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [LinkNoteEntity::class],
    version = 1,
    exportSchema = true
)
abstract class LinkPadDatabase : RoomDatabase() {

    abstract fun linkNoteDao(): LinkNoteDao

    companion object {
        private const val DB_NAME = "linkpad.db"

        @Volatile
        private var INSTANCE: LinkPadDatabase? = null

        fun getInstance(context: Context): LinkPadDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LinkPadDatabase::class.java,
                    DB_NAME
                ).build().also { INSTANCE = it }
            }
        }
    }
}
