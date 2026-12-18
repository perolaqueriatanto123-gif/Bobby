package com.bobby.studio

import android.app.Application
import com.bobby.studio.data.BobbyDatabase
import com.bobby.studio.data.RoomSceneRepository
import com.bobby.studio.twitch.TwitchService

class BobbyApplication : Application() {
    val sceneRepository by lazy {
        RoomSceneRepository(BobbyDatabase.getInstance(this).sceneDao())
    }

    val twitchService by lazy { TwitchService(this) }
}
