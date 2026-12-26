package com.example.linkpad.ui.main

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.linkpad.data.metadata.Platform
import com.example.linkpad.data.model.FeedFilter
import com.example.linkpad.ui.components.AddLinkDialog
import com.example.linkpad.ui.components.PlatformBadge
import com.example.linkpad.ui.components.SortBottomSheet
import com.example.linkpad.ui.components.SpeedDialFab
import com.example.linkpad.ui.components.SwipeableLinkNoteCard
import com.example.linkpad.ui.components.collectionIcon
import com.example.linkpad.ui.components.parseHexColor
import com.example.linkpad.ui.theme.VaultAccent
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun LinkPadMainScreen(
    viewModel: MainViewModel,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onOpenDetail: (Long) -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAddDialog by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importFileFromUri(uri)
        }
    }

    val collectionsById = remember(state.collections) {
        state.collections.associateBy { it.id }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MainUiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message, duration = SnackbarDuration.Short)
                }
                is MainUiEvent.NoteTrashed -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "Moved to Recycle Bin",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.restoreFromTrash(event.entity)
                    }
                }
                is MainUiEvent.NoteMovedToVault -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "Moved to Hidden Vault",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoMoveToVault(event.entity)
                    }
                }
                is MainUiEvent.OpenCreatedNote -> {
                    onOpenDetail(event.noteId)
                }
                MainUiEvent.CloseAddDialog -> {
                    showAddDialog = false
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                if (state.inSelectionMode) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        navigationIcon = {
                            IconButton(onClick = viewModel::clearSelection) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                            }
                        },
                        title = {
                            Text("${state.selectedIds.size} selected", fontWeight = FontWeight.Bold)
                        },
                        actions = {
                            IconButton(onClick = viewModel::moveSelectedToVault) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Move selected to Hidden Vault",
                                    tint = VaultAccent
                                )
                            }
                            IconButton(onClick = viewModel::trashSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Move selected to Trash",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    )
                } else {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.combinedClickable(
                                    onClick = {},
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onOpenVault()
                                    }
                                )
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = RoundedCornerShape(10.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bookmarks,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "LinkPad",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (state.totalCount == 1) "1 saved item" else "${state.totalCount} saved items",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        actions = {
                            if (!state.stealthModeEnabled) {
                                IconButton(onClick = onOpenVault) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Open Hidden Vault",
                                        tint = VaultAccent
                                    )
                                }
                            }
                            IconButton(onClick = { showSortSheet = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = "Sort items"
                                )
                            }
                            IconButton(onClick = viewModel::toggleViewMode) {
                                Icon(
                                    imageVector = if (state.isGridMode) {
                                        Icons.AutoMirrored.Rounded.ViewList
                                    } else {
                                        Icons.Rounded.GridView
                                    },
                                    contentDescription = if (state.isGridMode) "List view" else "Staggered grid view"
                                )
                            }
                            IconButton(onClick = onOpenSettings) {
                                Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                            }
                        }
                    )
                }
            },
            floatingActionButton = {
                if (!state.inSelectionMode) {
                    SpeedDialFab(
                        expanded = fabExpanded,
                        onToggleExpanded = { fabExpanded = !fabExpanded },
                        onAddLink = { showAddDialog = true },
                        onNewNote = viewModel::createNewNote,
                        onNewChecklist = viewModel::createNewChecklist,
                        onImportFile = { filePickerLauncher.launch(arrayOf("*/*")) }
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::onSearchQueryChange,
                    placeholder = { Text("Search links, notes, checklists, files...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Unified entry-type & platform filter chips
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(FeedFilter.entries) { filter ->
                        val selected = state.selectedFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.onFilterSelect(filter) },
                            label = {
                                Text(
                                    text = filter.label,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                // Collection filter chips
                if (state.collections.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(state.collections, key = { it.id }) { col ->
                            val selected = state.selectedCollectionId == col.id
                            val accent = parseHexColor(col.colorHex)
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.onCollectionSelect(col.id) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = collectionIcon(col.iconName),
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                label = { Text(col.name, style = MaterialTheme.typography.labelMedium) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accent.copy(alpha = 0.2f),
                                    selectedLabelColor = accent,
                                    selectedLeadingIconColor = accent
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                AnimatedContent(
                    targetState = Triple(state.totalCount == 0, state.notes.isEmpty(), state.isGridMode),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "feedState",
                    modifier = Modifier.weight(1f)
                ) { (noLinksAtAll, noMatches, isGrid) ->
                    when {
                        noLinksAtAll -> EmptyNotepadState(modifier = Modifier.fillMaxSize())
                        noMatches -> NoMatchesState(modifier = Modifier.fillMaxSize())
                        isGrid -> {
                            LazyVerticalStaggeredGrid(
                                columns = StaggeredGridCells.Fixed(2),
                                contentPadding = PaddingValues(
                                    start = 14.dp,
                                    end = 14.dp,
                                    top = 4.dp,
                                    bottom = 96.dp
                                ),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalItemSpacing = 10.dp,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(items = state.notes, key = { it.id }) { item ->
                                    SwipeableLinkNoteCard(
                                        item = item,
                                        collection = item.collectionId?.let { collectionsById[it] },
                                        isRetrying = item.id in state.retryingIds,
                                        isGridMode = true,
                                        isSelected = item.id in state.selectedIds,
                                        inSelectionMode = state.inSelectionMode,
                                        isVaultMode = false,
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        onClick = {
                                            if (state.inSelectionMode) viewModel.toggleSelection(item.id)
                                            else onOpenDetail(item.id)
                                        },
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.toggleSelection(item.id)
                                        },
                                        onOpen = {
                                            item.url?.let { url ->
                                                openExternalUrl(context, url) { msg ->
                                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                                }
                                            } ?: onOpenDetail(item.id)
                                        },
                                        onCopyUrl = {
                                            item.url?.let { url ->
                                                copyUrlToClipboard(context, url)
                                                scope.launch { snackbarHostState.showSnackbar("URL copied") }
                                            }
                                        },
                                        onTogglePin = { viewModel.togglePin(item) },
                                        onMoveVault = { viewModel.moveToVault(item) },
                                        onRetryFetch = { viewModel.retryMetadataFetch(item) },
                                        onDelete = { viewModel.moveToTrash(item) },
                                        onToggleChecklistItem = { checkId ->
                                            viewModel.toggleChecklistItem(item, checkId)
                                        },
                                        modifier = Modifier.animateItem(
                                            placementSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    )
                                }
                            }
                        }
                        else -> {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 4.dp,
                                    bottom = 96.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(items = state.notes, key = { it.id }) { item ->
                                    SwipeableLinkNoteCard(
                                        item = item,
                                        collection = item.collectionId?.let { collectionsById[it] },
                                        isRetrying = item.id in state.retryingIds,
                                        isGridMode = false,
                                        isSelected = item.id in state.selectedIds,
                                        inSelectionMode = state.inSelectionMode,
                                        isVaultMode = false,
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        onClick = {
                                            if (state.inSelectionMode) viewModel.toggleSelection(item.id)
                                            else onOpenDetail(item.id)
                                        },
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.toggleSelection(item.id)
                                        },
                                        onOpen = {
                                            item.url?.let { url ->
                                                openExternalUrl(context, url) { msg ->
                                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                                }
                                            } ?: onOpenDetail(item.id)
                                        },
                                        onCopyUrl = {
                                            item.url?.let { url ->
                                                copyUrlToClipboard(context, url)
                                                scope.launch { snackbarHostState.showSnackbar("URL copied") }
                                            }
                                        },
                                        onTogglePin = { viewModel.togglePin(item) },
                                        onMoveVault = { viewModel.moveToVault(item) },
                                        onRetryFetch = { viewModel.retryMetadataFetch(item) },
                                        onDelete = { viewModel.moveToTrash(item) },
                                        onToggleChecklistItem = { checkId ->
                                            viewModel.toggleChecklistItem(item, checkId)
                                        },
                                        modifier = Modifier.animateItem(
                                            placementSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dimmed scrim when speed-dial FAB is expanded
        AnimatedVisibility(
            visible = fabExpanded,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { fabExpanded = false }
            )
        }
    }

    if (showSortSheet) {
        SortBottomSheet(
            currentMode = state.sortMode,
            onSelectMode = viewModel::setSortMode,
            onDismiss = { showSortSheet = false }
        )
    }

    if (showAddDialog) {
        AddLinkDialog(
            collections = state.collections,
            isSaving = state.isAddingLink,
            onDismiss = { showAddDialog = false },
            onAddLink = { url, note, colId, hidden ->
                viewModel.addManualLink(url, note, colId, hidden)
            }
        )
    }
}

@Composable
private fun EmptyNotepadState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.size(80.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "Your LinkPad is empty",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Share links from Instagram, YouTube, Discord, Twitch, or TikTok — or tap + to create notes, checklists, and attach private files.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlatformBadge(platform = Platform.INSTAGRAM)
            PlatformBadge(platform = Platform.YOUTUBE)
            PlatformBadge(platform = Platform.TIKTOK)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlatformBadge(platform = Platform.DISCORD)
            PlatformBadge(platform = Platform.TWITCH)
        }
    }
}

@Composable
private fun NoMatchesState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.SearchOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "No matching items",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Try a different search term, filter, or collection.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

fun openExternalUrl(context: Context, url: String, onError: (String) -> Unit) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: Exception) {
        onError("No app found to open this link")
    }
}

fun copyUrlToClipboard(context: Context, url: String) {
    val clipboard = context.getSystemService<ClipboardManager>() ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("LinkPad URL", url))
}
