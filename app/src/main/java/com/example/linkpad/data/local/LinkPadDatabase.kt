package com.example.linkpad.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [LinkNoteEntity::class, CollectionEntity::class],
    version = 2,
    exportSchema = true
)
abstract class LinkPadDatabase : RoomDatabase() {

    abstract fun linkNoteDao(): LinkNoteDao
    abstract fun collectionDao(): CollectionDao

    companion object {
        private const val DB_NAME = "linkpad.db"

        @Volatile
        private var INSTANCE: LinkPadDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `collections` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `iconName` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                seedDefaultCollections(db)

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `link_notes_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `url` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `thumbnailUrl` TEXT,
                        `localThumbnailPath` TEXT,
                        `platform` TEXT NOT NULL,
                        `collectionId` INTEGER,
                        `isPinned` INTEGER NOT NULL,
                        `isHidden` INTEGER NOT NULL,
                        `reminderAt` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`collectionId`) REFERENCES `collections`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `link_notes_new` (
                        `id`, `url`, `title`, `note`, `thumbnailUrl`, `localThumbnailPath`,
                        `platform`, `collectionId`, `isPinned`, `isHidden`, `reminderAt`,
                        `createdAt`, `updatedAt`
                    )
                    SELECT
                        `id`, `url`, `title`, `note`, `thumbnailUrl`, NULL,
                        `platform`, NULL, `isPinned`, 0, NULL,
                        `createdAt`, `createdAt`
                    FROM `link_notes`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `link_notes`")
                db.execSQL("ALTER TABLE `link_notes_new` RENAME TO `link_notes`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_link_notes_collectionId` ON `link_notes` (`collectionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_link_notes_isHidden` ON `link_notes` (`isHidden`)")
            }
        }

        private fun seedDefaultCollections(db: SupportSQLiteDatabase) {
            CollectionEntity.DEFAULT_COLLECTIONS.forEach { collection ->
                val values = ContentValues().apply {
                    put("name", collection.name)
                    put("colorHex", collection.colorHex)
                    put("iconName", collection.iconName)
                }
                db.insert("collections", SQLiteDatabase.CONFLICT_IGNORE, values)
            }
        }

        fun getInstance(context: Context): LinkPadDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LinkPadDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            seedDefaultCollections(db)
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
