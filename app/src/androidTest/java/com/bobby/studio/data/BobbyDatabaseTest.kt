package com.bobby.studio.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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

    private fun openDatabase(context: Context, name: String) =
        Room.databaseBuilder(context, BobbyDatabase::class.java, name)
            .allowMainThreadQueries()
            .build()
}
