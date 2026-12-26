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
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.linkpad.R
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.metadata.UrlExtractor
import com.example.linkpad.data.model.FeedFilter
import com.example.linkpad.ui.components.AddLinkDialog
import com.example.linkpad.ui.components.InsightsBottomSheet
import com.example.linkpad.ui.components.ShareGuideBottomSheet
import com.example.linkpad.ui.components.SortBottomSheet
import com.example.linkpad.ui.components.SpeedDialFab
import com.example.linkpad.ui.components.SwipeableLinkNoteCard
import com.example.linkpad.ui.components.collectionIcon
import com.example.linkpad.ui.components.parseHexColor
import com.example.linkpad.ui.theme.CardHairlineDark
import com.example.linkpad.ui.theme.ChipSurfaceDark
import com.example.linkpad.ui.theme.VaultAccent
import com.example.linkpad.util.DateTimeFormatter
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
    var showInsightsSheet by remember { mutableStateOf(false) }
    var showShareGuideSheet by remember { mutableStateOf(false) }
    var showCollectionsRow by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importFileFromUri(uri)
    }

    val collectionsById = remember(state.collections) {
        state.collections.associateBy { it.id }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MainUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message, duration = SnackbarDuration.Short)
                is MainUiEvent.NoteTrashed -> {
                    val result = snackbarHostState.showSnackbar("Moved to Recycle Bin", actionLabel = "Undo", duration = SnackbarDuration.Short)
                    if (result == SnackbarResult.ActionPerformed) viewModel.restoreFromTrash(event.entity)
                }
                is MainUiEvent.NoteMovedToVault -> {
                    val result = snackbarHostState.showSnackbar("Moved to Hidden Vault", actionLabel = "Undo", duration = SnackbarDuration.Short)
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoMoveToVault(event.entity)
                }
                is MainUiEvent.OpenCreatedNote -> onOpenDetail(event.noteId)
                MainUiEvent.CloseAddDialog -> showAddDialog = false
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
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        navigationIcon = {
                            IconButton(onClick = viewModel::clearSelection) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                            }
                        },
                        title = { Text("${state.selectedIds.size} selected", fontWeight = FontWeight.Bold) },
                        actions = {
                            IconButton(onClick = viewModel::moveSelectedToVault) {
                                Icon(Icons.Rounded.Lock, contentDescription = "Move selected to Hidden Vault", tint = VaultAccent)
                            }
                            IconButton(onClick = viewModel::trashSelected) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Move selected to Trash", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    )
                } else {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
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
                                Image(
                                    painter = painterResource(R.drawable.ic_linkpad_brand),
                                    contentDescription = "LinkPad",
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "LinkPad",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = ChipSurfaceDark
                                ) {
                                    Text(
                                        text = "${state.totalCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(onClick = { showInsightsSheet = true }, modifier = Modifier.size(38.dp)) {
                                Icon(Icons.Rounded.AutoGraph, contentDescription = "Insights", modifier = Modifier.size(20.dp))
                            }
                            if (!state.stealthModeEnabled) {
                                IconButton(onClick = onOpenVault, modifier = Modifier.size(38.dp)) {
                                    Icon(Icons.Rounded.Lock, contentDescription = "Hidden Vault", tint = VaultAccent, modifier = Modifier.size(20.dp))
                                }
                            }
                            IconButton(onClick = { showSortSheet = true }, modifier = Modifier.size(38.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort items", modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = viewModel::toggleViewMode, modifier = Modifier.size(38.dp)) {
                                Icon(
                                    imageVector = if (state.isGridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                    contentDescription = "Toggle layout",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = onOpenSettings, modifier = Modifier.size(38.dp)) {
                                Icon(Icons.Rounded.Settings, contentDescription = "Settings", modifier = Modifier.size(20.dp))
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
            ) {
                // Sleek single-line 52.dp search bar + floating Trie autocomplete dropdown
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = viewModel::onSearchQueryChange,
                            placeholder = {
                                Text(
                                    text = "Search links, notes, tags...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            },
                            trailingIcon = {
                                if (state.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            maxLines = 1,
                            shape = RoundedCornerShape(50),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = CardHairlineDark
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        )

                        AnimatedVisibility(visible = state.searchSuggestions.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, CardHairlineDark),
                                shadowElevation = 6.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            ) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(state.searchSuggestions) { suggestion ->
                                        AssistChip(
                                            onClick = { viewModel.applyAutocompleteSuggestion(suggestion) },
                                            label = { Text(suggestion, maxLines = 1) },
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.height(30.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Sleek 34.dp type/platform filter chips + collapsible Collections toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        LazyRow(
                            contentPadding = PaddingValues(start = 16.dp, end = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1
                                        )
                                    },
                                    shape = RoundedCornerShape(50),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = ChipSurfaceDark,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = CardHairlineDark
                                    ),
                                    modifier = Modifier.height(34.dp)
                                )
                            }
                        }
                        // Subtle right-edge fade so chips never slice harshly into the chevron button
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(22.dp)
                                .height(34.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.background
                                        )
                                    )
                                )
                        )
                    }
                    if (state.collections.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = { showCollectionsRow = !showCollectionsRow },
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (showCollectionsRow) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Toggle collections",
                                tint = if (state.selectedCollectionId != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showCollectionsRow || state.selectedCollectionId != null) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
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
                                    Icon(collectionIcon(col.iconName), contentDescription = null, modifier = Modifier.size(14.dp))
                                },
                                label = { Text(col.name, style = MaterialTheme.typography.labelSmall) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ChipSurfaceDark,
                                    selectedContainerColor = accent.copy(alpha = 0.2f),
                                    selectedLabelColor = accent,
                                    selectedLeadingIconColor = accent
                                ),
                                modifier = Modifier.height(32.dp)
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
                ) { (noItemsAtAll, noMatches, isGrid) ->
                    when {
                        noItemsAtAll -> EmptyNotepadState(
                            onPasteClipboard = {
                                val clipboard = context.getSystemService<ClipboardManager>()
                                val raw = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                val url = UrlExtractor.extractFirstUrl(raw) ?: raw?.let(UrlExtractor::normalizeUserInput)
                                if (url != null) {
                                    viewModel.addManualLink(url, "", null, false)
                                } else {
                                    scope.launch { snackbarHostState.showSnackbar("No valid link in clipboard") }
                                }
                            },
                            onOpenGuide = { showShareGuideSheet = true },
                            modifier = Modifier.fillMaxSize()
                        )
                        noMatches -> NoMatchesState(modifier = Modifier.fillMaxSize())
                        isGrid -> {
                            val gridCols = com.example.linkpad.ui.theme.LocalAppearanceConfig.current.gridDensity.columns
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(gridCols),
                                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                state.rediscoverCandidate?.let { candidate ->
                                    item(
                                        key = "rediscover_card",
                                        span = { GridItemSpan(maxLineSpan) }
                                    ) {
                                        RediscoverCard(
                                            item = candidate,
                                            onOpen = { onOpenDetail(candidate.id) },
                                            onDismiss = { viewModel.dismissRediscover(candidate.id) }
                                        )
                                    }
                                }
                                items(
                                    items = state.notes,
                                    key = { it.id },
                                    contentType = { it.entryType }
                                ) { item ->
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
                                        onToggleChecklistItem = { checkId -> viewModel.toggleChecklistItem(item, checkId) },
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
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                state.rediscoverCandidate?.let { candidate ->
                                    item(key = "rediscover_card") {
                                        RediscoverCard(
                                            item = candidate,
                                            onOpen = { onOpenDetail(candidate.id) },
                                            onDismiss = { viewModel.dismissRediscover(candidate.id) }
                                        )
                                    }
                                }
                                items(
                                    items = state.notes,
                                    key = { it.id },
                                    contentType = { it.entryType }
                                ) { item ->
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
                                        onToggleChecklistItem = { checkId -> viewModel.toggleChecklistItem(item, checkId) },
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

        // FIXED: Full-screen scrim drawn ABOVE Scaffold content and BELOW SpeedDialFab!
        AnimatedVisibility(
            visible = fabExpanded && !state.inSelectionMode,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { fabExpanded = false }
            )
        }

        // SpeedDialFab rendered cleanly above the dimmed scrim so labels stay crystal clear
        if (!state.inSelectionMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 16.dp),
                contentAlignment = Alignment.BottomEnd
            ) {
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
    }

    if (showSortSheet) {
        SortBottomSheet(
            currentMode = state.sortMode,
            onSelectMode = viewModel::setSortMode,
            onDismiss = { showSortSheet = false }
        )
    }

    if (showInsightsSheet) {
        InsightsBottomSheet(
            insights = state.insights,
            onDismiss = { showInsightsSheet = false }
        )
    }

    if (showShareGuideSheet) {
        ShareGuideBottomSheet(onDismiss = { showShareGuideSheet = false })
    }

    if (showAddDialog) {
        AddLinkDialog(
            collections = state.collections,
            isSaving = state.isAddingLink,
            findDuplicate = viewModel::findDuplicate,
            onOpenExisting = { existing ->
                showAddDialog = false
                onOpenDetail(existing.id)
            },
            onDismiss = { showAddDialog = false },
            onAddLink = { url, note, colId, hidden ->
                viewModel.addManualLink(url, note, colId, hidden)
            }
        )
    }
}

@Composable
private fun RediscoverCard(
    item: LinkNoteEntity,
    onOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Rediscover • Worth Revisiting",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = DateTimeFormatter.formatRelativeAndExact(item.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun EmptyNotepadState(
    onPasteClipboard: () -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ringSpin")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringAngle"
    )

    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Animated gradient ring emblem
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(94.dp)
                    .rotate(angle)
                    .background(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color(0xFF60A5FA),
                                Color(0xFF818CF8),
                                Color(0xFF1E293B),
                                Color(0xFF60A5FA)
                            )
                        ),
                        shape = CircleShape
                    )
            )
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .background(MaterialTheme.colorScheme.background, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_linkpad_brand),
                    contentDescription = "LinkPad",
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = "Your visual link notepad",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Save links, notes, checklists, and private files with permanent previews.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))
        OutlinedButton(
            onClick = onPasteClipboard,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Paste from Clipboard")
        }
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(50),
            color = ChipSurfaceDark,
            border = BorderStroke(1.dp, CardHairlineDark),
            onClick = onOpenGuide,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "How to Share from Instagram / YouTube",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
        Icon(Icons.Rounded.SearchOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(52.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text("No matching items", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
