package com.example.myapplication.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.myapplication.MusicApp
import com.example.myapplication.data.MusicRepository
import com.example.myapplication.playback.PlayerController
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class PlayerViewModel(
    private val repository: MusicRepository,
    private val player: PlayerController
) : ViewModel() {

    val state = player.state

    val isFavorite: StateFlow<Boolean> =
        combine(player.state, repository.getFavorites()) { state, favorites ->
            val id = state.currentSong?.id
            id != null && favorites.any { it.id == id }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun togglePlayPause() = player.togglePlayPause()
    fun next() = player.next()
    fun previous() = player.previous()
    fun seekTo(ms: Long) = player.seekTo(ms)
    fun toggleShuffle() = player.toggleShuffle()
    fun cycleRepeat() = player.cycleRepeat()

    fun toggleFavorite() {
        val id = state.value.currentSong?.id ?: return
        viewModelScope.launch { repository.toggleFavorite(id, isFavorite.value) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MusicApp
                PlayerViewModel(app.container.repository, app.container.playerController)
            }
        }
    }
}