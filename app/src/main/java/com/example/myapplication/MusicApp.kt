package com.example.myapplication

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.example.myapplication.data.LocalAudioSource
import com.example.myapplication.data.MusicDatabase
import com.example.myapplication.data.MusicRepository
import com.example.myapplication.playback.PlayerController

class AppContainer(context: Context) {
    private val db = Room.databaseBuilder(context, MusicDatabase::class.java, "music.db").build()
    val repository = MusicRepository(LocalAudioSource(context), db.dao())
    val playerController = PlayerController(context)
}

class MusicApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.playerController.connect()
    }
}