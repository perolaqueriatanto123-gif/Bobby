package com.bobby.studio.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class BobbyDatabaseTest {
    @Test
    fun scenesAndLayersSurviveDatabaseReopen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "scene-test-${UUID.randomUUID()}.db"
        var database = openDatabase(context, databaseName)

        try {
            val sceneId = database.sceneDao().insertScene(SceneEntity(name = "Directo"))
            database.sceneDao().insertLayer(
                LayerEntity(
                    sceneId = sceneId,
                    kind = "text",
                    label = "Título",
                    content = "En vivo",
                ),
            )
            database.close()

            database = openDatabase(context, databaseName)
            val restored = database.sceneDao().observeScenes().first().single()

            assertEquals("Directo", restored.scene.name)
            assertEquals("En vivo", restored.layers.single().content)
        } finally {
            database.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun versionOneSceneDatabaseMigratesTextStyleColumnsWithoutLosingLayers() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "scene-migration-${UUID.randomUUID()}.db"
        val oldDatabase = context.openOrCreateDatabase(databaseName, Context.MODE_PRIVATE, null)
        oldDatabase.execSQL(
            "CREATE TABLE scenes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, createdAt INTEGER NOT NULL)",
        )
        oldDatabase.execSQL(
            """
            CREATE TABLE scene_layers (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                sceneId INTEGER NOT NULL,
                kind TEXT NOT NULL,
                label TEXT NOT NULL,
                content TEXT NOT NULL,
                imageUri TEXT,
                x REAL NOT NULL,
                y REAL NOT NULL,
                width REAL NOT NULL,
                height REAL NOT NULL,
                opacity REAL NOT NULL,
                zOrder INTEGER NOT NULL,
                visible INTEGER NOT NULL,
                locked INTEGER NOT NULL,
                FOREIGN KEY(sceneId) REFERENCES scenes(id) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        oldDatabase.execSQL("CREATE INDEX index_scene_layers_sceneId ON scene_layers(sceneId)")
        oldDatabase.execSQL("INSERT INTO scenes (id, name, createdAt) VALUES (1, 'Guardada', 1)")
        oldDatabase.execSQL(
            "INSERT INTO scene_layers (id, sceneId, kind, label, content, imageUri, x, y, width, height, opacity, zOrder, visible, locked) VALUES (1, 1, 'text', 'Título', 'Hola', NULL, 0.1, 0.1, 0.5, 0.2, 1.0, 0, 1, 0)",
        )
        oldDatabase.version = 1
        oldDatabase.close()

        val database = openDatabase(context, databaseName)
        try {
            val restored = database.sceneDao().observeScenes().first().single()

            assertEquals("Guardada", restored.scene.name)
            assertEquals("Hola", restored.layers.single().content)
            assertEquals(24f, restored.layers.single().textSizeSp, 0.01f)
            assertEquals("#FFFFFFFF", restored.layers.single().textColorHex)
            assertTrue(database.openHelper.readableDatabase.version == 2)
        } finally {
            database.close()
            context.deleteDatabase(databaseName)
        }
    }

    private fun openDatabase(context: Context, name: String) =
        Room.databaseBuilder(context, BobbyDatabase::class.java, name)
            .allowMainThreadQueries()
            .build()
}
