package com.bobby.studio.data

import android.content.Context
import androidx.room.Database
import androidx.room.migration.Migration
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SceneEntity::class, LayerEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class BobbyDatabase : RoomDatabase() {
    abstract fun sceneDao(): SceneDao

    companion object {
        @Volatile
        private var instance: BobbyDatabase? = null

        fun getInstance(context: Context): BobbyDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BobbyDatabase::class.java,
                    "bobby.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build().also { instance = it }
            }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE scene_layers ADD COLUMN textSizeSp REAL NOT NULL DEFAULT 24.0",
                )
                database.execSQL(
                    "ALTER TABLE scene_layers ADD COLUMN textColorHex TEXT NOT NULL DEFAULT '#FFFFFFFF'",
                )
                database.execSQL(
                    "ALTER TABLE scene_layers ADD COLUMN textBackgroundHex TEXT NOT NULL DEFAULT '#00000000'",
                )
                database.execSQL(
                    "ALTER TABLE scene_layers ADD COLUMN textAlignment TEXT NOT NULL DEFAULT 'start'",
                )
            }
        }
    }
}
