package com.bobby.studio.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SceneEntity::class, LayerEntity::class],
    version = 1,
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
                ).build().also { instance = it }
            }
    }
}
