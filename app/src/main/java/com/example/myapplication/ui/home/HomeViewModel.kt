package com.example.myapplication.ui.home

import com.example.myapplication.playback.PlayerController
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.myapplication.MusicApp
import com.example.myapplication.data.FolderScanState
import com.example.myapplication.data.MusicRepository
import com.example.myapplication.model.Playlist
import com.example.myapplication.model.Song
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class SortOption(val label: String) {
    TITLE("Judul"), ARTIST("Artis"), DURATION("Durasi"), NEWEST("Terbaru")
}

sealed interface ScanState {
    data object Idle : ScanState
    data class Scanning(val folderName: String) : ScanState
    data object Done : ScanState
    data class Failed(val message: String) : ScanState
}

class HomeViewModel(
    private val repository: MusicRepository,
    private val player: PlayerController
) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _sort = MutableStateFlow(SortOption.TITLE)
    val query = _query.asStateFlow()
    val sort = _sort.asStateFlow()

    val songs: StateFlow<List<Song>> =
        combine(repository.getSongs(), _query, _sort) { list, query, sort ->
            list
                .filter {
                    it.title.contains(query, ignoreCase = true) ||
                            it.artist.contains(query, ignoreCase = true)
                }
                .let { filtered ->
                    when (sort) {
                        SortOption.TITLE -> filtered.sortedBy { it.title.lowercase() }
                        SortOption.ARTIST -> filtered.sortedBy { it.artist.lowercase() }
                        SortOption.DURATION -> filtered.sortedBy { it.duration }
                        SortOption.NEWEST -> filtered.sortedByDescending { it.dateAdded }
                    }
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<Playlist>> =
        repository.getPlaylists()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val libraryErrors: StateFlow<List<String>> =
        repository.getLibraryState()
            .map { it.errors }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scanState: StateFlow<ScanState> =
        repository.getFolderScanStates()
            .map { it.toScanState() }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScanState.Idle)

    val playerState = player.state

    val currentSongId: StateFlow<Long?> = player.state
        .map { it.currentSong?.id }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun setQuery(q: String) { _query.value = q }
    fun setSort(option: SortOption) { _sort.value = option }

    fun play(index: Int) {
        val list = songs.value
        if (index in list.indices) {
            player.play(list, index)
        }
    }

    fun play(songs: List<Song>, index: Int) = player.play(songs, index)
    fun togglePlayPause() = player.togglePlayPause()
    fun next() = player.next()

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.createPlaylist(name.trim()) }
    }

    private fun Map<String, FolderScanState>.toScanState(): ScanState {
        entries.firstOrNull { it.value is FolderScanState.Scanning }?.let { (uri, _) ->
            return ScanState.Scanning(folderNameOf(uri))
        }
        entries.firstOrNull { it.value is FolderScanState.Error }?.let { (_, state) ->
            return ScanState.Failed((state as FolderScanState.Error).message)
        }
        return if (values.any { it is FolderScanState.Done }) ScanState.Done else ScanState.Idle
    }

    private fun folderNameOf(uriString: String): String =
        android.net.Uri.decode(uriString)
            .substringAfterLast(':')
            .substringAfterLast('/')
            .ifBlank { "folder" }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MusicApp
                HomeViewModel(app.container.repository, app.container.playerController)
            }
        }
    }
}
