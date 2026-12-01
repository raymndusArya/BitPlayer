package com.example.myapplication.ui.home

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.myapplication.data.FolderScanState
import com.example.myapplication.model.AudioFolder
import com.example.myapplication.model.Playlist
import com.example.myapplication.model.Song
import com.example.myapplication.ui.components.MiniPlayer
import com.example.myapplication.ui.components.SongRow

private enum class HomeTab(val label: String, val icon: ImageVector) {
    Songs("", Icons.Default.MusicNote),
    Playlists("Playlist", Icons.AutoMirrored.Filled.QueueMusic)
}

@Composable
fun HomeScreen(
    onOpenPlayer: () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
) {
    HomeContent(viewModel, onOpenPlayer)
}

@Composable
private fun HomeBottomBar(
    viewModel: HomeViewModel,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onOpenPlayer: () -> Unit
) {
    val player by viewModel.playerState.collectAsState()
    Column {
        MiniPlayer(
            state = player,
            onToggle = viewModel::togglePlayPause,
            onNext = viewModel::next,
            onClick = onOpenPlayer
        )
        NavigationBar {
            HomeTab.entries.forEachIndexed { index, item ->
                NavigationBarItem(
                    selected = selectedTab == index,
                    onClick = { onTabSelected(index) },
                    icon = { Icon(item.icon, contentDescription = null) },
                    label = { Text(item.label) }
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun HomeContent(viewModel: HomeViewModel, onOpenPlayer: () -> Unit) {
    val songs by viewModel.songs.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val query by viewModel.query.collectAsState()
    val sort by viewModel.sort.collectAsState()
    val currentSongId by viewModel.currentSongId.collectAsState()
    val scanState by viewModel.scanState.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showTopMenu by remember { mutableStateOf(false) }

    val folderViewModel: FolderViewModel = viewModel(factory = FolderViewModel.Factory)
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let(folderViewModel::onFolderPicked)
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "BitPlayer",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = HomeTab.entries[tab].label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showTopMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu")
                        }
                        DropdownMenu(
                            expanded = showTopMenu,
                            onDismissRequest = { showTopMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Change folder") },
                                leadingIcon = { Icon(Icons.Default.FolderOpen, null) },
                                onClick = {
                                    showTopMenu = false
                                    folderPickerLauncher.launch(null)
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            HomeBottomBar(
                viewModel = viewModel,
                selectedTab = tab,
                onTabSelected = { tab = it },
                onOpenPlayer = onOpenPlayer
            )
        }
    ) { padding ->
        Crossfade(
            targetState = tab,
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            label = "home-tab"
        ) { current ->
            when (current) {
                0 -> SongsTab(
                    songs = songs,
                    query = query,
                    sort = sort,
                    currentId = currentSongId,
                    onQuery = viewModel::setQuery,
                    onSort = viewModel::setSort,
                    onPlay = remember(viewModel) { { index -> viewModel.play(index) } },
                    scanState = scanState,
                    folderViewModel = folderViewModel,
                    onPickFolder = { folderPickerLauncher.launch(null) }
                )
                1 -> PlaylistsTab(playlists, viewModel::createPlaylist)
            }
        }
    }
}

/* ---------- Komponen umum ---------- */

@Composable
private fun EmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            if (message != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            content()
        }
    }
}

@Composable
private fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    tint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    content: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(container),
        contentAlignment = Alignment.Center
    ) {
        if (content != null) {
            content()
        } else {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
        }
    }
}

/* ---------- Tab Lagu ---------- */

@Composable
private fun SongsTab(
    songs: List<Song>,
    query: String,
    sort: SortOption,
    currentId: Long?,
    onQuery: (String) -> Unit,
    onSort: (SortOption) -> Unit,
    onPlay: (Int) -> Unit,
    scanState: ScanState,
    folderViewModel: FolderViewModel,
    onPickFolder: () -> Unit
) {
    val savedUris by folderViewModel.savedUris.collectAsState()
    val scanned by folderViewModel.scannedFolders.collectAsState()
    var activeFolder by remember { mutableStateOf<AudioFolder?>(null) }

    BackHandler(enabled = activeFolder != null) {
        activeFolder = null
    }

    val selectedFolder = activeFolder
    if (selectedFolder != null) {
        FolderDetails(
            folder = selectedFolder,
            currentId = currentId,
            onBack = { activeFolder = null },
            onPlay = { index -> folderViewModel.playFolder(selectedFolder.songs, index) }
        )
    } else {
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = scanState is ScanState.Scanning || scanState is ScanState.Failed,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                ScanStatusIndicator(scanState)
            }

            Row(
                modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextField(
                    value = query,
                    onValueChange = onQuery,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Cari lagu") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQuery("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Hapus pencarian")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        errorIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                )
                SortButton(sort, onSort)
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                items(savedUris.toList(), key = { "folder:$it" }) { uriStr ->
                    val state = scanned[uriStr] ?: FolderScanState.Idle
                    val folder = (state as? FolderScanState.Done)?.folder
                    FolderRow(
                        uriStr = uriStr,
                        folder = folder,
                        scanState = state,
                        onClick = { if (folder != null) activeFolder = folder },
                        onRemove = { folderViewModel.removeFolder(uriStr) },
                        onRescan = {
                            folderViewModel.scanFolder(android.net.Uri.parse(uriStr))
                        }
                    )
                }

                if (songs.isNotEmpty()) {
                    item(key = "song-count") {
                        Text(
                            text = "${songs.size} lagu · ${sort.label}",
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    itemsIndexed(
                        items = songs,
                        key = { _, song -> "song:${song.id}" },
                        contentType = { _, _ -> "song" }
                    ) { index, song ->
                        val onClick = remember(index) { { onPlay(index) } }
                        SongRow(
                            song = song,
                            isCurrent = song.id == currentId,
                            onClick = onClick
                        )
                    }
                } else if (query.isNotBlank()) {
                    item(key = "empty-search") {
                        EmptyState(
                            icon = Icons.Default.SearchOff,
                            title = "Lagu tidak ditemukan",
                            modifier = Modifier.fillParentMaxSize(),
                            message = "Coba kata kunci lain."
                        )
                    }
                } else if (scanState !is ScanState.Scanning) {
                    item(key = "empty-library") {
                        val failure = scanState as? ScanState.Failed
                        EmptyState(
                            icon = Icons.Default.MusicNote,
                            title = when {
                                failure != null -> "Folder tidak dapat dibaca"
                                scanState is ScanState.Done -> "Tidak ada lagu di folder ini"
                                else -> "Belum ada lagu"
                            },
                            modifier = Modifier.fillParentMaxSize(),
                            message = when {
                                failure != null -> failure.message
                                scanState is ScanState.Done ->
                                    "Folder yang dipilih tidak berisi file audio."
                                else -> "Pilih folder audio untuk mulai."
                            }
                        ) {
                            Spacer(Modifier.height(16.dp))
                            FilledTonalButton(onClick = onPickFolder) {
                                Icon(
                                    Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Choose folder")
                            }
                        }
                    }
                }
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
                    leadingIcon = {
                        if (option == current) Icon(Icons.Default.Check, null)
                    },
                    onClick = { onSelect(option); expanded = false }
                )
            }
        }
    }
}

/* ---------- Tab Playlist ---------- */

@Composable
private fun PlaylistsTab(playlists: List<Playlist>, onCreate: (String) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${playlists.size} playlist",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FilledTonalButton(
                onClick = { showDialog = true },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Buat playlist")
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

        if (playlists.isEmpty()) {
            EmptyState(
                icon = Icons.AutoMirrored.Filled.QueueMusic,
                title = "Belum ada playlist",
                message = "Buat playlist pertamamu untuk mengelompokkan lagu."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(playlists, key = { it.id }) { playlist ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(
                                icon = Icons.AutoMirrored.Filled.QueueMusic,
                                container = MaterialTheme.colorScheme.secondaryContainer,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${playlist.songs.size} lagu",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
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
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = { onCreate(name.trim()); showDialog = false }
                ) { Text("Buat") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun ScanStatusIndicator(scanState: ScanState, modifier: Modifier = Modifier) {
    when (scanState) {
        is ScanState.Scanning -> Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Scanning ${scanState.folderName}…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        is ScanState.Failed -> Text(
            text = scanState.message,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        else -> Unit
    }
}

@Composable
private fun FolderDetails(
    folder: AudioFolder,
    currentId: Long?,
    onBack: () -> Unit,
    onPlay: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${folder.songCount} lagu",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { onPlay(0) },
                enabled = folder.songs.isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Putar Semua")
            }
            Spacer(Modifier.width(8.dp))
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            itemsIndexed(
                items = folder.songs,

                 key = { _, song -> "folder-song:${song.id}" },
                contentType = { _, _ -> "song" }
            ) { index, song ->
                val onClick = remember(index) { { onPlay(index) } }
                SongRow(
                    song = song,
                    isCurrent = song.id == currentId,
                    onClick = onClick
                )
            }
        }
    }
}

/* ---------- Folder scan rows ---------- */

@Composable
private fun FoldersTab(
    viewModel: FolderViewModel,
    currentId: Long?
) {
    val folders by viewModel.folders.collectAsState()
    val savedUris by viewModel.savedUris.collectAsState()
    val scanned by viewModel.scannedFolders.collectAsState()
    val operationError by viewModel.operationError.collectAsState()
    var activeFolder by remember { mutableStateOf<AudioFolder?>(null) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let { viewModel.onFolderPicked(it) }
    }

    BackHandler(enabled = activeFolder != null) {
        activeFolder = null
    }

    val currentFolder = activeFolder
    if (currentFolder == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${folders.size} folder dipilih",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (savedUris.isNotEmpty()) {
                        IconButton(onClick = { viewModel.rescanAll() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Scan ulang semua")
                        }
                    }
                    FilledTonalButton(
                        onClick = { folderPickerLauncher.launch(null) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah Folder")
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            operationError?.let { error ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = error,
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (savedUris.isEmpty()) {
                EmptyState(
                    icon = Icons.Default.FolderOpen,
                    title = "Belum ada folder dipilih",
                    message = "Tap \"Tambah Folder\" untuk memilih folder\naudio dari penyimpananmu"
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(
                        items = savedUris.toList(),
                        key = { it }
                    ) { uriStr ->
                        val state = scanned[uriStr] ?: FolderScanState.Idle
                        val folder = (state as? FolderScanState.Done)?.folder
                        FolderRow(
                            uriStr = uriStr,
                            folder = folder,
                            scanState = state,
                            onClick = { if (folder != null) activeFolder = folder },
                            onRemove = { viewModel.removeFolder(uriStr) },
                            onRescan = { viewModel.scanFolder(android.net.Uri.parse(uriStr)) }
                        )
                    }
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { activeFolder = null }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentFolder.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${currentFolder.songCount} lagu",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { viewModel.playFolder(currentFolder.songs, 0) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Putar Semua")
                }
                Spacer(Modifier.width(8.dp))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                itemsIndexed(
                    items = currentFolder.songs,
                    key = { _, song -> song.id },
                    contentType = { _, _ -> "song" }
                ) { index, song ->
                    val onClick = remember(index) {
                        { viewModel.playFolder(currentFolder.songs, index) }
                    }
                    SongRow(
                        song = song,
                        isCurrent = song.id == currentId,
                        onClick = onClick
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderRow(
    uriStr: String,
    folder: AudioFolder?,
    scanState: FolderScanState,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val isError = scanState is FolderScanState.Error

    Card(
        onClick = onClick,
        enabled = folder != null,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                icon = if (isError) Icons.Default.FolderOff else Icons.Default.Folder,
                container = if (isError) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.primaryContainer,
                tint = if (isError) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onPrimaryContainer,
                content = if (scanState is FolderScanState.Scanning) {
                    {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp
                        )
                    }
                } else null
            )

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder?.name
                        ?: android.net.Uri.decode(uriStr)
                            .substringAfterLast(':')
                            .substringAfterLast('/')
                            .ifBlank { "Memuat..." },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when (scanState) {
                        is FolderScanState.Scanning -> "Sedang scan audio..."
                        is FolderScanState.Done -> "${scanState.folder.songCount} lagu ditemukan"
                        is FolderScanState.Error -> "Gagal: ${scanState.message}"
                        else -> "Belum di-scan"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Opsi")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Scan ulang") },
                        leadingIcon = { Icon(Icons.Default.Refresh, null) },
                        onClick = { onRescan(); showMenu = false }
                    )
                    DropdownMenuItem(
                        text = { Text("Hapus folder ini") },
                        leadingIcon = { Icon(Icons.Default.Delete, null) },
                        onClick = { onRemove(); showMenu = false }
                    )
                }
            }
        }
    }
}