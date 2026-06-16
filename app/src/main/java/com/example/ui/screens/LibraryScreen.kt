package com.example.ui.screens

import android.graphics.Bitmap
import kotlinx.coroutines.launch
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.EditingProject
import com.example.viewmodel.PhotoViewModel
import com.example.ui.theme.AmberGold
import com.example.ui.theme.NeonSkyBlue
import com.example.ui.theme.SlateGreyDark
import com.example.ui.theme.SlateGreyLight
import com.example.ui.theme.VibrantAqua
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.SoftPink

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
    viewModel: PhotoViewModel,
    onProjectClicked: (EditingProject) -> Unit,
    onNavigateToEditor: () -> Unit
) {
    val context = LocalContext.current
    val projects by viewModel.filteredProjects.collectAsState(initial = emptyList())
    val albums by viewModel.allAlbums.collectAsState(initial = emptyList())
    val selectedAlbum by viewModel.selectedAlbum.collectAsState(initial = "All")
    val presets by viewModel.allPresets.collectAsState(initial = emptyList())
    val allProjects by viewModel.allProjects.collectAsState(initial = emptyList())
    
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    
    var showCreateAlbumDialog by remember { mutableStateOf(false) }
    var newAlbumName by remember { mutableStateOf("") }
    var showDeleteConfirmationDialog by remember { mutableStateOf(false) }
    var albumToDelete by remember { mutableStateOf("") }
    
    var searchQuery by remember { mutableStateOf("") }
    var inBatchMode by remember { mutableStateOf(false) }
    val batchSelectedIds by viewModel.batchSelectedProjectIds.collectAsState(initial = emptySet())
    
    // Media select launcher
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.startEditingWithUri(context, uri)
                onNavigateToEditor()
            }
        }
    )

    // Filter projects locally by search query
    val searchedProjects = remember(projects, searchQuery) {
        if (searchQuery.isBlank()) {
            projects
        } else {
            projects.filter { it.title.contains(searchQuery, ignoreCase = true) }
        }
    }

    if (showCreateAlbumDialog) {
        AlertDialog(
            onDismissRequest = { showCreateAlbumDialog = false },
            title = { Text("Create New Album", color = Color.White) },
            text = {
                Column {
                    Text("Enter a unique name for the new folder/album:", color = MutedAsh, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    TextField(
                        value = newAlbumName,
                        onValueChange = { newAlbumName = it },
                        placeholder = { Text("Album Name", color = Color.Gray) },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = SlateGreyDark,
                            unfocusedContainerColor = SlateGreyDark,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_album_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newAlbumName.isNotBlank()) {
                            viewModel.createNewAlbum(newAlbumName.trim())
                            newAlbumName = ""
                            showCreateAlbumDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonSkyBlue),
                    modifier = Modifier.testTag("confirm_create_album_btn")
                ) {
                    Text("Create", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateAlbumDialog = false }) {
                    Text("Cancel", color = Color.White)
                }
            },
            containerColor = SlateGreyDark
        )
    }

    if (showDeleteConfirmationDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmationDialog = false },
            title = { Text("Delete Album", color = Color.White) },
            text = {
                Text("Are you sure you want to delete the album \"$albumToDelete\"? Photo projects inside this album will be reverted back to \"All\".", color = MutedAsh, fontSize = 13.sp)
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (albumToDelete.isNotBlank()) {
                            viewModel.deleteAlbum(albumToDelete)
                            albumToDelete = ""
                            showDeleteConfirmationDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                    modifier = Modifier.testTag("confirm_delete_album_btn")
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmationDialog = false }) {
                    Text("Cancel", color = Color.White)
                }
            },
            containerColor = SlateGreyDark
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = SlateGreyDark,
                modifier = Modifier
                    .width(300.dp)
                    .fillMaxHeight(),
                drawerShape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    // Sidebar Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ALBUM MANAGER",
                                color = AmberGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                letterSpacing = 1.sp
                            )
                        }
                        IconButton(onClick = { scope.launch { drawerState.close() } }) {
                            Icon(Icons.Default.Close, contentDescription = "Close Sidebar", tint = Color.White)
                        }
                    }
                    
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                            .height(1.dp)
                            .background(SlateGreyLight.copy(alpha = 0.5f))
                    )
                    
                    // Add Folder/Album Action Row
                    Button(
                        onClick = { showCreateAlbumDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonSkyBlue),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .testTag("create_album_sidebar_btn")
                    ) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = "Create Album", tint = Color.Black, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("CREATE NEW ALBUM", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, letterSpacing = 0.5.sp)
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Album list
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(albums) { album ->
                            val isSelected = album.name == selectedAlbum
                            val count = when (album.name) {
                                "All" -> allProjects.size
                                "Favorites" -> allProjects.count { it.isFavorite }
                                else -> allProjects.count { it.albumName == album.name }
                            }
                            
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) SlateGreyLight else Color.Transparent)
                                    .clickable {
                                        viewModel.selectAlbum(album.name)
                                        scope.launch { drawerState.close() }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when (album.name) {
                                        "All" -> Icons.Default.AllInclusive
                                        "Favorites" -> Icons.Default.Favorite
                                        else -> Icons.Default.Folder
                                    },
                                    contentDescription = null,
                                    tint = if (isSelected) NeonSkyBlue else if (album.name == "Favorites") SoftPink else Color.Gray,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = album.name,
                                        color = if (isSelected) Color.White else Color.LightGray,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$count photos",
                                        color = MutedAsh,
                                        fontSize = 11.sp
                                    )
                                }
                                
                                // Delete button (exclude "All" and "Favorites")
                                if (album.name != "All" && album.name != "Favorites") {
                                    IconButton(
                                        onClick = {
                                            albumToDelete = album.name
                                            showDeleteConfirmationDialog = true
                                        },
                                        modifier = Modifier.size(28.dp).testTag("delete_album_${album.name}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete Album",
                                            tint = MutedAsh.copy(alpha = 0.8f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp)
                .statusBarsPadding()
        ) {
            // App Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { scope.launch { drawerState.open() } },
                    modifier = Modifier.testTag("open_sidebar_btn")
                ) {
                    Icon(Icons.Default.Menu, contentDescription = "Open Sidebar", tint = NeonSkyBlue)
                }
                
                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LUMINA STUDIO",
                        style = MaterialTheme.typography.titleMedium,
                        color = NeonSkyBlue,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = "Creative Master Assets",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedAsh
                    )
                }

                // Quick Import Floating Core Button
                Button(
                    onClick = {
                        photoPickerLauncher.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonSkyBlue),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("import_media_btn")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Import", tint = Color.Black)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("IMPORT", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                }
            }

        // Search Bar with Batch mode switch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search photos, locations, tags...", color = MutedAsh) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = MutedAsh) },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = SlateGreyDark,
                    unfocusedContainerColor = SlateGreyDark,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            // Batch Edit Toggle
            IconButton(
                onClick = {
                    inBatchMode = !inBatchMode
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (inBatchMode) AmberGold else SlateGreyDark)
            ) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = "Batch Edit Mode",
                    tint = if (inBatchMode) Color.Black else Color.White
                )
            }
        }

        // Horizontal Albums list
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            albums.forEach { album ->
                val isSelected = album.name == selectedAlbum
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) NeonSkyBlue else SlateGreyDark)
                        .clickable { viewModel.selectAlbum(album.name) }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = album.name.uppercase(),
                        color = if (isSelected) Color.Black else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        // Batch Action Panel
        AnimatedVisibility(
            visible = inBatchMode,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Surface(
                color = SlateGreyLight,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Batch Selected: ${batchSelectedIds.size}",
                        color = AmberGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                // Apply first available preset to selected projects
                                val firstPreset = presets.firstOrNull()
                                if (firstPreset != null) {
                                    viewModel.applyPresetToBatchSelected(firstPreset)
                                    inBatchMode = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VibrantAqua),
                            enabled = batchSelectedIds.isNotEmpty()
                        ) {
                            Text("Apply Preset", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }

                        TextButton(
                            onClick = { inBatchMode = false }
                        ) {
                            Text("Cancel", color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Body: Projects grid or Fallback Sample Showcase
        if (searchedProjects.isEmpty()) {
            EmptyLibraryShowcase(
                onSelectLocalFile = {
                    photoPickerLauncher.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                },
                onLoadSample = { url, title ->
                    viewModel.startEditingWithSample(url, title)
                    onNavigateToEditor()
                }
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 12.dp)
            ) {
                items(searchedProjects, key = { it.id }) { proj ->
                    ProjectCard(
                        project = proj,
                        inBatchMode = inBatchMode,
                        isSelected = batchSelectedIds.contains(proj.id),
                        onToggleSelect = { viewModel.toggleBatchProjectSelect(proj.id) },
                        onClicked = {
                            if (inBatchMode) {
                                viewModel.toggleBatchProjectSelect(proj.id)
                            } else {
                                viewModel.loadSelectedProject(proj)
                                onNavigateToEditor()
                            }
                        },
                        onToggleFavorite = { viewModel.toggleFavorite(proj) },
                        onDelete = { viewModel.deleteProject(proj) },
                        albums = albums,
                        onMoveToAlbum = { albumName -> viewModel.moveProjectToAlbum(proj, albumName) }
                    )
                }
            }
        }
    }
}
}

@Composable
fun EmptyLibraryShowcase(
    onSelectLocalFile: () -> Unit,
    onLoadSample: (String, String) -> Unit
) {
    ScrollableColumnWithSamples(
        onSelectLocalFile = onSelectLocalFile,
        onLoadSample = onLoadSample
    )
}

@Composable
fun ScrollableColumnWithSamples(
    onSelectLocalFile: () -> Unit,
    onLoadSample: (String, String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        Icon(
            imageVector = Icons.Outlined.PhotoLibrary,
            contentDescription = "Empty Studio",
            tint = MutedAsh,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Your Studio is Empty",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Imports and camera takes appear here.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedAsh,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Large Premium File Input Component for Local Machine Image Selection
        FileInputZone(
            onSelectFile = onSelectLocalFile,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(28.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            )
            Text(
                text = "OR CHOOSE MASTER SAMPLES",
                color = MutedAsh,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Large high-res sample photo playground cards
        SampleCardItem(
            title = "Tokyo Neon Runner",
            sub = "Perfect for urban color grading, cinematic presets & temperature controls",
            url = PhotoViewModel.SAMPLE_1,
            onClick = { onLoadSample(PhotoViewModel.SAMPLE_1, "Tokyo Neon Runner") }
        )

        Spacer(modifier = Modifier.height(12.dp))

        SampleCardItem(
            title = "Studio Portrait Glow",
            sub = "Optimized for skin smoothing, teeth whitening, and HSL highlights",
            url = PhotoViewModel.SAMPLE_2,
            onClick = { onLoadSample(PhotoViewModel.SAMPLE_2, "Studio Portrait Glow") }
        )

        Spacer(modifier = Modifier.height(12.dp))

        SampleCardItem(
            title = "Yosemite Valley Dawn",
            sub = "Magnificent highlights, deep shadows, clarity, and detail enhancements",
            url = PhotoViewModel.SAMPLE_3,
            onClick = { onLoadSample(PhotoViewModel.SAMPLE_3, "Yosemite Valley Dawn") }
        )

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun SampleCardItem(
    title: String,
    sub: String,
    url: String,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateGreyDark),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                            )
                        )
                )
                Text(
                    text = "MASTER SAMPLE",
                    fontSize = 10.sp,
                    color = Color.Black,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(AmberGold)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedAsh
                )
            }
        }
    }
}

@Composable
fun ProjectCard(
    project: EditingProject,
    inBatchMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onClicked: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    albums: List<com.example.data.Album>,
    onMoveToAlbum: (String) -> Unit
) {
    var showAlbumMenu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = SlateGreyDark),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (inBatchMode && isSelected) 2.dp else 0.dp,
                color = if (inBatchMode && isSelected) AmberGold else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClicked)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                AsyncImage(
                    model = project.originalUri,
                    contentDescription = project.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                // Select indicator for batch edit
                if (inBatchMode) {
                    Box(
                        modifier = Modifier
                            .padding(8.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) AmberGold else Color.Black.copy(alpha = 0.6f))
                            .border(1.5.dp, Color.White, CircleShape)
                            .clickable(onClick = onToggleSelect),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = "Selected", tint = Color.Black, modifier = Modifier.size(16.dp))
                        }
                    }
                } else {
                    // Favorite Toggle button
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .background(Color.Black.copy(alpha = 0.4f), CircleShape)
                            .size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (project.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (project.isFavorite) SoftPink else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = MutedAsh,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAlbumMenu = true }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = "Move Project",
                                tint = NeonSkyBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Album: ${project.albumName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonSkyBlue,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select Album",
                            tint = NeonSkyBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showAlbumMenu,
                        onDismissRequest = { showAlbumMenu = false },
                        modifier = Modifier.background(SlateGreyDark)
                    ) {
                        albums.forEach { album ->
                            DropdownMenuItem(
                                text = { Text(album.name, color = Color.White, fontSize = 12.sp) },
                                onClick = {
                                    onMoveToAlbum(album.name)
                                    showAlbumMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FileInputZone(
    onSelectFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("file_input_zone")
            .clip(RoundedCornerShape(14.dp))
            .background(SlateGreyDark)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        NeonSkyBlue.copy(alpha = 0.4f),
                        Color.Transparent,
                        NeonSkyBlue.copy(alpha = 0.15f)
                    )
                ),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onSelectFile)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(NeonSkyBlue.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AddPhotoAlternate,
                    contentDescription = "Upload Photo",
                    tint = NeonSkyBlue,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Load Local Photo Workspace",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Select high-res files from your local storage to begin adjusting instantly in the studio.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedAsh,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                color = NeonSkyBlue,
                shape = RoundedCornerShape(8.dp),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "BROWSE IMAGES",
                        color = Color.Black,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }
    }
}

