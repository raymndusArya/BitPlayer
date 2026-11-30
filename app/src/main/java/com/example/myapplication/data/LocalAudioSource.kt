package com.example.myapplication.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.myapplication.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LocalAudioSource(private val context: Context) {
    suspend fun getSongs(): List<Song> = withContext(Dispatchers.IO) {
        val song = mutableListOf<Song>()

        val collection = if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATA
        )
        if (Build.VERSION.SDK_INT >= 29) {
            projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
        val projection = projectionList.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 " +
                "AND ${MediaStore.Audio.Media.DURATION} >= 30000"

        context.contentResolver.query(
            collection, projection, selection, null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val relPathCol = if (Build.VERSION.SDK_INT >= 29) {
                cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else -1

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val artist = cursor.getString(artistCol)
                    ?.takeIf { it != "<unknown>" } ?: "Artis tidak diketahui"

                val filePath = if (dataCol != -1) cursor.getString(dataCol) ?: "" else ""
                val relPath = if (relPathCol != -1) cursor.getString(relPathCol) ?: "" else ""

                val (folderName, folderPath) = when {
                    relPath.isNotBlank() -> {
                        val cleanRel = relPath.trimEnd('/')
                        val fName = cleanRel.substringAfterLast('/', cleanRel)
                        Pair(fName, cleanRel)
                    }
                    filePath.isNotBlank() -> {
                        val parentFile = File(filePath).parentFile
                        Pair(parentFile?.name ?: "Penyimpanan Internal", parentFile?.absolutePath ?: "")
                    }
                    else -> Pair("Lainnya", "")
                }

                song += Song(
                    id = id,
                    title = cursor.getString(titleCol) ?: "Tanpa judul",
                    artist = artist,
                    duration = cursor.getLong(durCol),
                    contentUri = ContentUris.withAppendedId(collection, id),
                    albumArtUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        cursor.getLong(albumCol)
                    ),
                    dateAdded = cursor.getLong(dateCol) * 1000,  // detik → ms
                    folderName = folderName,
                    folderPath = folderPath
                )
            }
        }
        song
    }
}
