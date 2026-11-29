package com.example.myapplication.model

import android.net.Uri

data class Song (
    val id: Long,
    val title: String,
    val artist: String,
    val duration: Long,        // milidetik
    val contentUri: Uri,
    val albumArtUri: Uri?,
    val dateAdded: Long        // untuk sort "Terbaru"
)

data class Playlist(
    val id: Long,
    val name: String,
    val songs: List<Song>
)