package com.example.myapplication.ui.home

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.myapplication.core.Permissions
import com.example.myapplication.model.Playlist
import com.example.myapplication.model.Song
import com.example.myapplication.ui.components.MiniPlayer
import com.example.myapplication.ui.components.SongRow

@Composable
fun HomeScreen(
    onOpenPlayer: () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Permissions.audio) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result -> granted = result[Permissions.audio] == true }

    if (granted) {
        HomeContent(viewModel, onOpenPlayer)
    } else {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Izinkan akses ke file musik di HP-mu", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { launcher.launch(Permissions.required) }) { Text("Beri izin") }
        }
    }
}

@Composable
private fun HomeContent(viewModel: HomeViewModel, onOpenPlayer: () -> Unit) {
    val songs by viewModel.songs.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val query by viewModel.query.collectAsState()
    val sort by viewModel.sort.collectAsState()
    val player by viewModel.playerState.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        bottomBar = {
            MiniPlayer(
                state = player,
                onToggle = viewModel::togglePlayPause,
                onNext = viewModel::next,
                onClick = onOpenPlayer
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Lagu") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Playlist") })
            }
            if (tab == 0) {
                SongsTab(
                    songs = songs,
                    query = query,
                    sort = sort,
                    currentId = player.currentSong?.id,
                    onQuery = viewModel::setQuery,
                    onSort = viewModel::setSort,
                    onPlay = { index -> viewModel.play(songs, index) }
                )
            } else {
                PlaylistsTab(playlists, viewModel::createPlaylist)
            }
        }
    }
}

@Composable
private fun SongsTab(
    songs: List<Song>,
    query: String,
    sort: SortOption,
    currentId: Long?,
    onQuery: (String) -> Unit,
    onSort: (SortOption) -> Unit,
    onPlay: (Int) -> Unit
) {
    Column {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Cari lagu") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(28.dp)
            )
            SortButton(sort, onSort)
        }
        if (songs.isEmpty()) {
            Text(
                "Tidak ada lagu",
                modifier = Modifier.padding(24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyColumn {
            itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                SongRow(song = song, isCurrent = song.id == currentId, onClick = { onPlay(index) })
            }
        }
    }
}

@Composable
private fun SortButton(current: SortOption, onSelect: (SortOption) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Urutkan")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            SortOption.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    leadingIcon = { if (option == current) Icon(Icons.Default.Check, null) },
                    onClick = { onSelect(option); expanded = false }
                )
            }
        }
    }
}

@Composable
private fun PlaylistsTab(playlists: List<Playlist>, onCreate: (String) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }

    Column {
        ListItem(
            modifier = Modifier.clickable { showDialog = true },
            leadingContent = { Icon(Icons.Default.Add, null) },
            headlineContent = { Text("Buat playlist") }
        )
        LazyColumn {
            items(playlists, key = { it.id }) { playlist ->
                ListItem(
                    headlineContent = { Text(playlist.name) },
                    supportingContent = { Text("${playlist.songs.size} lagu") }
                )
            }
        }
    }

    if (showDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Playlist baru") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Nama playlist") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = { onCreate(name); showDialog = false }) { Text("Buat") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Batal") }
            }
        )
    }
}

private fun LazyItemScope.Text(name: Long) {}
