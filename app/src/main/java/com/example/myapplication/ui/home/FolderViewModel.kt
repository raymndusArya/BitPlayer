package com.example.myapplication.ui.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.myapplication.MusicApp
import com.example.myapplication.data.FolderRepository
import com.example.myapplication.data.FolderScanState
import com.example.myapplication.model.AudioFolder
import com.example.myapplication.model.Song
import com.example.myapplication.playback.PlayerController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class FolderViewModel(
    private val folderRepo: FolderRepository,
    private val player: PlayerController
) : ViewModel() {

    val scannedFolders: StateFlow<Map<String, FolderScanState>> = folderRepo.scannedFolders

    val savedUris: StateFlow<Set<String>> = folderRepo.savedFolderUris
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val folders: StateFlow<List<AudioFolder>> = combine(savedUris, scannedFolders) { uris, states ->
        uris.mapNotNull { uri ->
            (states[uri] as? FolderScanState.Done)?.folder
        }.sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _operationError = MutableStateFlow<String?>(null)
    val operationError = _operationError.asStateFlow()

    fun onFolderPicked(uri: Uri) {
        viewModelScope.launch {
            _operationError.value = null
            try {
                folderRepo.addFolder(uri)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _operationError.value = e.message ?: "Folder tidak dapat ditambahkan"
            }
        }
    }

    fun rescanAll() {
        savedUris.value.forEach { uriString ->
            folderRepo.scanFolder(Uri.parse(uriString), force = true)
        }
    }

    fun removeFolder(uriString: String) {
        viewModelScope.launch {
            _operationError.value = null
            try {
                folderRepo.removeFolder(uriString)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _operationError.value = e.message ?: "Folder tidak dapat dihapus"
            }
        }
    }

    fun scanFolder(uri: Uri) {
        folderRepo.scanFolder(uri, force = true)
    }

    fun playFolder(songs: List<Song>, index: Int) {
        if (index in songs.indices) player.play(songs, index)
    }

    fun scanStateOf(uriStr: String): FolderScanState =
        scannedFolders.value[uriStr] ?: FolderScanState.Idle

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MusicApp
                FolderViewModel(app.container.folderRepository, app.container.playerController)
            }
        }
    }
}
