package com.example.linkpad.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [LinkNoteEntity::class, CollectionEntity::class],
    version = 6,
    exportSchema = true
)
abstract class LinkPadDatabase : RoomDatabase() {

    abstract fun linkNoteDao(): LinkNoteDao
    abstract fun collectionDao(): CollectionDao

    companion object {
        private const val TAG = "LinkPadStartup"
        private const val DB_NAME = "linkpad.db"

        @Volatile
        private var INSTANCE: LinkPadDatabase? = null

        val MIGRATION_1_2_STATEMENTS = listOf(
            """
            CREATE TABLE IF NOT EXISTS `collections` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL,
                `iconName` TEXT NOT NULL
            )
            """.trimIndent(),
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
            """.trimIndent(),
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
            """.trimIndent(),
            "DROP TABLE `link_notes`",
            "ALTER TABLE `link_notes_new` RENAME TO `link_notes`",
            "CREATE INDEX IF NOT EXISTS `index_link_notes_collectionId` ON `link_notes` (`collectionId`)",
            "CREATE INDEX IF NOT EXISTS `index_link_notes_isHidden` ON `link_notes` (`isHidden`)"
        )

        val MIGRATION_2_3_STATEMENTS = listOf(
            """
            CREATE TABLE IF NOT EXISTS `link_notes_v3` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `entryType` TEXT NOT NULL,
                `url` TEXT,
                `title` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `thumbnailUrl` TEXT,
                `localThumbnailPath` TEXT,
                `platform` TEXT NOT NULL,
                `collectionId` INTEGER,
                `checklistJson` TEXT,
                `colorTagHex` TEXT,
                `attachmentPathsJson` TEXT,
                `isPinned` INTEGER NOT NULL,
                `isHidden` INTEGER NOT NULL,
                `isTrashed` INTEGER NOT NULL,
                `trashedAt` INTEGER,
                `reminderAt` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                FOREIGN KEY(`collectionId`) REFERENCES `collections`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent(),
            """
            INSERT INTO `link_notes_v3` (
                `id`, `entryType`, `url`, `title`, `note`, `thumbnailUrl`, `localThumbnailPath`,
                `platform`, `collectionId`, `checklistJson`, `colorTagHex`, `attachmentPathsJson`,
                `isPinned`, `isHidden`, `isTrashed`, `trashedAt`, `reminderAt`, `createdAt`, `updatedAt`
            )
            SELECT
                `id`, 'LINK', `url`, `title`, `note`, `thumbnailUrl`, `localThumbnailPath`,
                `platform`, `collectionId`, NULL, NULL, NULL,
                `isPinned`, `isHidden`, 0, NULL, `reminderAt`, `createdAt`, `updatedAt`
            FROM `link_notes`
            """.trimIndent(),
            "DROP TABLE `link_notes`",
            "ALTER TABLE `link_notes_v3` RENAME TO `link_notes`",
            "CREATE INDEX IF NOT EXISTS `index_link_notes_collectionId` ON `link_notes` (`collectionId`)",
            "CREATE INDEX IF NOT EXISTS `index_link_notes_isHidden` ON `link_notes` (`isHidden`)",
            "CREATE INDEX IF NOT EXISTS `index_link_notes_isTrashed` ON `link_notes` (`isTrashed`)",
            "CREATE INDEX IF NOT EXISTS `index_link_notes_entryType` ON `link_notes` (`entryType`)"
        )

        val MIGRATION_3_4_STATEMENTS = listOf(
            "ALTER TABLE `link_notes` ADD COLUMN `openCount` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE `link_notes` ADD COLUMN `lastOpenedAt` INTEGER"
        )

        val MIGRATION_4_5_STATEMENTS = listOf(
            "ALTER TABLE `link_notes` ADD COLUMN `aiNotes` TEXT",
            "ALTER TABLE `link_notes` ADD COLUMN `aiSourceMode` TEXT",
            "ALTER TABLE `link_notes` ADD COLUMN `aiUpdatedAt` INTEGER"
        )

        val MIGRATION_5_6_STATEMENTS = listOf(
            "ALTER TABLE `link_notes` ADD COLUMN `hasAiContext` INTEGER NOT NULL DEFAULT 0",
            "UPDATE `link_notes` SET `hasAiContext` = 1 WHERE `aiNotes` IS NOT NULL AND TRIM(`aiNotes`) != ''"
        )

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(MIGRATION_1_2_STATEMENTS[0])
                seedDefaultCollections(db)
                MIGRATION_1_2_STATEMENTS.drop(1).forEach { db.execSQL(it) }
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_2_3_STATEMENTS.forEach { db.execSQL(it) }
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_3_4_STATEMENTS.forEach { db.execSQL(it) }
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_4_5_STATEMENTS.forEach { db.execSQL(it) }
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_5_6_STATEMENTS.forEach { db.execSQL(it) }
            }
        }

        private fun seedDefaultCollections(db: SupportSQLiteDatabase) {
            try {
                CollectionEntity.DEFAULT_COLLECTIONS.forEach { collection ->
                    val values = ContentValues().apply {
                        put("name", collection.name)
                        put("colorHex", collection.colorHex)
                        put("iconName", collection.iconName)
                    }
                    db.insert("collections", SQLiteDatabase.CONFLICT_IGNORE, values)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to seed default collections", t)
            }
        }

        fun getInstance(context: Context): LinkPadDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LinkPadDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration(dropAllTables = true)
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
