package com.example.myapplication

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.myapplication.ui.AppNavGraph
import com.example.myapplication.ui.theme.MusicTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enableHighRefreshRate() // <--- Minta 120 Hz / refresh rate tertinggi

        setContent {
            MusicTheme {
                AppNavGraph()
            }
        }
    }

    private fun enableHighRefreshRate() {
        val params = window.attributes
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val highestMode = display?.supportedModes?.maxByOrNull { it.refreshRate }
            if (highestMode != null && highestMode.refreshRate >= 120f) {
                params.preferredDisplayModeId = highestMode.modeId
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            params.preferredRefreshRate = 120f
        }
        window.attributes = params
    }
}