package com.example.myapplication.model

import android.net.Uri
import androidx.compose.runtime.Immutable

@Immutable
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val duration: Long,        // milidetik
    val contentUri: Uri,
    val albumArtUri: Uri?,
    val dateAdded: Long,       // untuk sort "Terbaru"
    val folderName: String = "Lainnya",
    val folderPath: String = ""
)

@Immutable
data class Playlist(
    val id: Long,
    val name: String,
    val songs: List<Song>
)

@Immutable
data class AudioFolder(
    val name: String,
    val path: String,
    val songCount: Int,
    val songs: List<Song>
)
