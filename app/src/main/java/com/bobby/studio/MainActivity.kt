package com.bobby.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.bobby.studio.ui.BobbyApp
import com.bobby.studio.ui.StudioViewModel

class MainActivity : ComponentActivity() {
    private val studioViewModel: StudioViewModel by viewModels {
        StudioViewModel.Factory((application as BobbyApplication).sceneRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BobbyApp(studioViewModel)
        }
    }
}
