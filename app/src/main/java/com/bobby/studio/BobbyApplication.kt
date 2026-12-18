package com.bobby.studio

import android.app.Application
import com.bobby.studio.data.BobbyDatabase
import com.bobby.studio.data.RoomSceneRepository

class BobbyApplication : Application() {
    val sceneRepository by lazy {
        RoomSceneRepository(BobbyDatabase.getInstance(this).sceneDao())
    }
}
