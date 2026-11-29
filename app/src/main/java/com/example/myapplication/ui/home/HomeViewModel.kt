package com.example.myapplication.ui.home

import com.example.myapplication.playback.PlayerController
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.myapplication.MusicApp
import com.example.myapplication.data.MusicRepository
import com.example.myapplication.model.Playlist
import com.example.myapplication.model.Song
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class SortOption(val label: String) {
    TITLE("Judul"), ARTIST("Artis"), DURATION("Durasi"), NEWEST("Terbaru")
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

    val playerState = player.state

    fun setQuery(q: String) { _query.value = q }
    fun setSort(option: SortOption) { _sort.value = option }

    fun play(songs: List<Song>, index: Int) = player.play(songs, index)
    fun togglePlayPause() = player.togglePlayPause()
    fun next() = player.next()

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.createPlaylist(name.trim()) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MusicApp
                HomeViewModel(app.container.repository, app.container.playerController)
            }
        }
    }
}