package com.example.myapplication.data

import java.io.File
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.documentfile.provider.DocumentFile
import com.example.myapplication.model.AudioFolder
import com.example.myapplication.model.Song
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val Context.folderDataStore: DataStore<Preferences>
    by preferencesDataStore(name = "selected_folders")

private val FOLDER_URIS_KEY = stringSetPreferencesKey("folder_uris")

sealed interface FolderScanState {
    data object Idle : FolderScanState
    data object Scanning : FolderScanState
    data class Done(val folder: AudioFolder) : FolderScanState
    data class Error(val message: String) : FolderScanState
}

data class AudioLibraryState(
    val songs: List<Song> = emptyList(),
    val errors: List<String> = emptyList()
)

class FolderRepository(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val scanMutex = Mutex()
    private val cacheMutex = Mutex()
    private val scanCacheFile = File(context.filesDir, CACHE_FILE_NAME)
    private val _scannedFolders = MutableStateFlow<Map<String, FolderScanState>>(emptyMap())

    val scannedFolders = _scannedFolders.asStateFlow()

    val savedFolderUris: Flow<Set<String>> =
        context.folderDataStore.data.map { prefs ->
            prefs[FOLDER_URIS_KEY] ?: emptySet()
        }

    val libraryState = combine(savedFolderUris, scannedFolders) { uris, states ->
        val selectedFolders = uris.mapNotNull { uri ->
            (states[uri] as? FolderScanState.Done)?.folder
        }
        AudioLibraryState(
            songs = selectedFolders
                .flatMap { it.songs }
                .distinctBy { it.contentUri.toString() },
            errors = uris.mapNotNull { uri ->
                (states[uri] as? FolderScanState.Error)?.message
            }
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = AudioLibraryState()
    )

    init {
        scope.launch {
            // Muat hasil scan terakhir dari disk supaya tidak memindai ulang saat app dibuka.
            _scannedFolders.value = loadScanCache()
            savedFolderUris.collect { uris ->
                _scannedFolders.value = _scannedFolders.value.filterKeys { it in uris }
                uris.forEach { uriString ->
                    if (_scannedFolders.value[uriString] == null) {
                        scanFolder(Uri.parse(uriString))
                    }
                }
            }
        }
    }

    suspend fun addFolder(uri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
        context.folderDataStore.edit { prefs ->
            val existing = prefs[FOLDER_URIS_KEY] ?: emptySet()
            prefs[FOLDER_URIS_KEY] = existing + uri.toString()
        }
    }

    suspend fun removeFolder(uriString: String) {
        val uri = Uri.parse(uriString)
        context.folderDataStore.edit { prefs ->
            val existing = prefs[FOLDER_URIS_KEY] ?: emptySet()
            prefs[FOLDER_URIS_KEY] = existing - uriString
        }
        _scannedFolders.value = _scannedFolders.value - uriString
        persistScanCache(_scannedFolders.value)
        val persistedPermission = context.contentResolver.persistedUriPermissions
            .firstOrNull { it.uri == uri && it.isReadPermission }
        if (persistedPermission != null) {
            context.contentResolver.releasePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    fun scanFolder(uri: Uri, force: Boolean = false) {
        val uriString = uri.toString()
        scope.launch {
            scanMutex.withLock {
                val current = _scannedFolders.value[uriString]
                if (current is FolderScanState.Scanning ||
                    (!force && current is FolderScanState.Done)
                ) {
                    return@launch
                }
                _scannedFolders.value += (uriString to FolderScanState.Scanning)
            }

            try {
                val folder = scanFolderContents(uri)
                if (uriString in savedFolderUris.first()) {
                    _scannedFolders.value =
                        _scannedFolders.value + (uriString to FolderScanState.Done(folder))
                    persistScanCache(_scannedFolders.value)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (uriString in savedFolderUris.first()) {
                    _scannedFolders.value = _scannedFolders.value +
                            (uriString to FolderScanState.Error(e.message ?: "Gagal memindai folder"))
                }
            }
        }
    }

    private suspend fun scanFolderContents(treeUri: Uri): AudioFolder = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IllegalStateException("Folder tidak dapat dibuka")
        val songs = mutableListOf<Song>()
        scanDocumentFile(root, songs)

        AudioFolder(
            name = root.name ?: treeUri.lastPathSegment ?: "Folder",
            path = treeUri.toString(),
            songCount = songs.size,
            songs = songs.sortedBy { it.title.lowercase() }
        )
    }

    private fun scanDocumentFile(dir: DocumentFile, result: MutableList<Song>) {
        dir.listFiles().forEach { file ->
            when {
                file.isDirectory -> scanDocumentFile(file, result)
                file.isFile && isAudioFile(file.name) -> buildSong(file)?.let(result::add)
            }
        }
    }

    private fun isAudioFile(name: String?): Boolean {
        if (name == null) return false
        val lower = name.lowercase()
        return lower.endsWith(".mp3") || lower.endsWith(".flac") ||
                lower.endsWith(".aac") || lower.endsWith(".ogg") ||
                lower.endsWith(".m4a") || lower.endsWith(".wav") ||
                lower.endsWith(".opus") || lower.endsWith(".wma")
    }

    private fun buildSong(file: DocumentFile): Song? {
        val uri = file.uri
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?: file.name?.substringBeforeLast('.') ?: "Tanpa judul"
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it != "<unknown>" } ?: "Artis tidak diketahui"
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L

            if (duration < 30_000L) return null

            val albumArtUri = retriever.embeddedPicture?.let { picture ->
                val artDirectory = File(context.cacheDir, "album_art")
                if (!artDirectory.exists()) {
                    artDirectory.mkdirs()
                }
                val artFile = File(
                    artDirectory,
                    "${uri.toString().hashCode()}.jpg"
                )
                if (!artFile.exists()) {
                    artFile.writeBytes(picture)
                }
                Uri.fromFile(artFile)
            }

            Song(
                id = uri.toString().hashCode().toLong(),
                title = title,
                artist = artist,
                duration = duration,
                contentUri = uri,
                albumArtUri = albumArtUri,
                dateAdded = file.lastModified(),
                folderName = file.parentFile?.name ?: "Folder",
                folderPath = file.parentFile?.uri?.toString() ?: ""
            )
        } catch (_: Exception) {
            null
        } finally {
            retriever.release()
        }
    }

    /* ---------- Cache hasil scan ---------- */

    private suspend fun loadScanCache(): Map<String, FolderScanState> = withContext(Dispatchers.IO) {
        if (!scanCacheFile.exists()) return@withContext emptyMap()
        try {
            val root = JSONObject(scanCacheFile.readText())
            if (root.optInt("version", 0) != CACHE_VERSION) return@withContext emptyMap()
            val folders = root.optJSONArray("folders") ?: return@withContext emptyMap()
            buildMap {
                for (i in 0 until folders.length()) {
                    val obj = folders.optJSONObject(i) ?: continue
                    val uri = obj.optString("uri").takeIf { it.isNotEmpty() } ?: continue
                    val songsArray = obj.optJSONArray("songs") ?: JSONArray()
                    val songs = buildList {
                        for (j in 0 until songsArray.length()) {
                            val song = songsArray.optJSONObject(j) ?: continue
                            songFromJson(song)?.let(::add)
                        }
                    }
                    put(
                        uri,
                        FolderScanState.Done(
                            AudioFolder(
                                name = obj.optString("name", "Folder"),
                                path = obj.optString("path", uri),
                                songCount = songs.size,
                                songs = songs
                            )
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private suspend fun persistScanCache(states: Map<String, FolderScanState>) {
        cacheMutex.withLock {
            withContext(Dispatchers.IO) {
                try {
                    val folders = JSONArray()
                    states.forEach { (uri, state) ->
                        val folder = (state as? FolderScanState.Done)?.folder ?: return@forEach
                        val songs = JSONArray()
                        folder.songs.forEach { song ->
                            songs.put(JSONObject().apply {
                                put("id", song.id)
                                put("title", song.title)
                                put("artist", song.artist)
                                put("duration", song.duration)
                                put("contentUri", song.contentUri.toString())
                                put("albumArtUri", song.albumArtUri?.toString() ?: "")
                                put("dateAdded", song.dateAdded)
                                put("folderName", song.folderName)
                                put("folderPath", song.folderPath)
                            })
                        }
                        folders.put(JSONObject().apply {
                            put("uri", uri)
                            put("name", folder.name)
                            put("path", folder.path)
                            put("songs", songs)
                        })
                    }
                    val root = JSONObject().apply {
                        put("version", CACHE_VERSION)
                        put("folders", folders)
                    }
                    val tmp = File(scanCacheFile.parentFile, scanCacheFile.name + ".tmp")
                    tmp.writeText(root.toString())
                    if (scanCacheFile.exists()) scanCacheFile.delete()
                    tmp.renameTo(scanCacheFile)
                } catch (_: Exception) {
                    // Cache bersifat opsional; kegagalan menulis tidak boleh mengganggu pemutaran.
                }
            }
        }
    }

    private fun songFromJson(json: JSONObject): Song? {
        val contentUri = json.optString("contentUri").takeIf { it.isNotEmpty() } ?: return null
        val albumArtUri = json.optString("albumArtUri")
            .takeIf { it.isNotEmpty() }
            ?.let { Uri.parse(it) }
            ?.takeIf { uri ->
                uri.scheme != "file" || uri.path?.let { File(it).exists() } == true
            }
        return Song(
            id = json.optLong("id"),
            title = json.optString("title", "Tanpa judul"),
            artist = json.optString("artist", "Artis tidak diketahui"),
            duration = json.optLong("duration"),
            contentUri = Uri.parse(contentUri),
            albumArtUri = albumArtUri,
            dateAdded = json.optLong("dateAdded"),
            folderName = json.optString("folderName", "Lainnya"),
            folderPath = json.optString("folderPath", "")
        )
    }

    private companion object {
        const val CACHE_VERSION = 1
        const val CACHE_FILE_NAME = "folder_scan_cache.json"
    }
}
