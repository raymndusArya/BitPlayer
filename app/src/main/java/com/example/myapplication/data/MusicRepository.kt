package com.example.myapplication.data

import com.example.myapplication.model.Playlist
import com.example.myapplication.model.Song
import kotlinx.coroutines.flow.*

class MusicRepository(
    private val folderRepository: FolderRepository,
    private val dao: MusicDao
) {
    private val libraryState = folderRepository.libraryState
    private val songsFlow: Flow<List<Song>> =
        libraryState.map { it.songs }.distinctUntilChanged()

    fun getSongs(): Flow<List<Song>> = songsFlow
    fun getLibraryState(): Flow<AudioLibraryState> = libraryState
    fun getFolderScanStates(): Flow<Map<String, FolderScanState>> = folderRepository.scannedFolders

    fun getFavorites(): Flow<List<Song>> =
        combine(libraryState, dao.favoriteIds()) { library, ids ->
            library.songs.filter { it.id in ids }
        }

    fun getPlaylists(): Flow<List<Playlist>> =
        combine(libraryState, dao.playlists(), dao.playlistSongs()) { library, lists, refs ->
            val byId = library.songs.associateBy { it.id }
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