package com.example.myapplication

import android.app.Application
import android.content.Context
import androidx.room.Room
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.myapplication.data.FolderRepository
import com.example.myapplication.data.MusicDatabase
import com.example.myapplication.data.MusicRepository
import com.example.myapplication.playback.PlayerController

class AppContainer(context: Context) {
    private val db = Room.databaseBuilder(context, MusicDatabase::class.java, "music.db").build()
    val folderRepository = FolderRepository(context)
    val repository = MusicRepository(folderRepository, db.dao())
    val playerController = PlayerController(context)
}

class MusicApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.playerController.connect()
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(50L * 1024 * 1024)
                    .build()
            }
            .crossfade(false)
            .build()
    }
}
