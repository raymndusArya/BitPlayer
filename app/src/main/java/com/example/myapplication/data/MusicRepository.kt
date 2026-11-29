package com.example.myapplication.data

import com.example.myapplication.model.Playlist
import com.example.myapplication.model.Song
import kotlinx.coroutines.flow.*

class MusicRepository(
    private val audioSource: LocalAudioSource,
    private val dao: MusicDao
) {
    private val songsFlow: Flow<List<Song>> = flow { emit(audioSource.getSongs()) }

    fun getSongs(): Flow<List<Song>> = songsFlow

    fun getFavorites(): Flow<List<Song>> =
        combine(songsFlow, dao.favoriteIds()) { songs, ids ->
            songs.filter { it.id in ids }
        }

    fun getPlaylists(): Flow<List<Playlist>> =
        combine(songsFlow, dao.playlists(), dao.playlistSongs()) { songs, lists, refs ->
            val byId = songs.associateBy { it.id }
            lists.map { p ->
                Playlist(
                    id = p.id,
                    name = p.name,
                    songs = refs.filter { it.playlistId == p.id }
                        .mapNotNull { byId[it.songId] }
                )
            }
        }

    suspend fun toggleFavorite(songId: Long, isFavorite: Boolean) {
        if (isFavorite) dao.removeFavorite(songId) else dao.addFavorite(FavoriteEntity(songId))
    }

    suspend fun createPlaylist(name: String) = dao.insertPlaylist(PlaylistEntity(name = name))

    suspend fun deletePlaylist(id: Long) {
        dao.clearPlaylist(id)
        dao.deletePlaylist(id)
    }

    suspend fun addToPlaylist(playlistId: Long, songId: Long) =
        dao.addSongToPlaylist(PlaylistSongEntity(playlistId, songId))

    suspend fun removeFromPlaylist(playlistId: Long, songId: Long) =
        dao.removeSongFromPlaylist(playlistId, songId)
}