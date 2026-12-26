package com.example.linkpad.ui.main

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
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
import com.example.linkpad.data.local.CollectionEntity
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.metadata.UrlExtractor
import com.example.linkpad.data.model.FeedFilter
import com.example.linkpad.data.preferences.WorkspaceMode
import com.example.linkpad.ui.components.AddLinkDialog
import com.example.linkpad.ui.components.CrispIconButton
import com.example.linkpad.ui.components.InsightsBottomSheet
import com.example.linkpad.ui.components.LinkCardActions
import com.example.linkpad.ui.components.LinkCardUiModel
import com.example.linkpad.ui.components.SafeUrlGuard
import com.example.linkpad.ui.components.ShareGuideBottomSheet
import com.example.linkpad.ui.components.SortBottomSheet
import com.example.linkpad.ui.components.SpeedDialFab
import com.example.linkpad.ui.components.SwipeableLinkNoteCard
import com.example.linkpad.ui.components.UnsafeUrlWarningDialog
import com.example.linkpad.ui.components.collectionIcon
import com.example.linkpad.ui.components.parseHexColor
import com.example.linkpad.ui.theme.LocalAppearanceConfig
import com.example.linkpad.ui.theme.VaultAccent
import com.example.linkpad.util.DateTimeFormatter
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkPadMainScreen(
    viewModel: MainViewModel,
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
    var showPlatformMenu by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }
    var unsafeUrlPending by remember { mutableStateOf<String?>(null) }
    var expandedCardIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var activeSnackbarJob by remember { mutableStateOf<Job?>(null) }
    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600

    fun showSingleSnackbar(
        message: String,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ) {
        activeSnackbarJob?.cancel()
        snackbarHostState.currentSnackbarData?.dismiss()
        activeSnackbarJob = scope.launch {
            val res = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importFileFromUri(uri)
    }

    val collectionsById = remember(state.collections) {
        state.collections.associateBy { it.id }
    }

    val toggleExpandCard: (Long) -> Unit = remember {
        { id ->
            expandedCardIds = if (id in expandedCardIds) expandedCardIds - id else expandedCardIds + id
        }
    }

    val handleOpenItemUrl: (LinkNoteEntity) -> Unit = remember(context) {
        { item ->
            val url = item.url
            if (url.isNullOrBlank()) {
                viewModel.recordOpened(item.id)
                onOpenDetail(item.id)
            } else if (SafeUrlGuard.needsWarning(url)) {
                unsafeUrlPending = url
            } else {
                viewModel.recordOpened(item.id)
                openExternalUrl(context, url) { msg -> showSingleSnackbar(msg) }
            }
        }
    }

    val handleCardClick: (LinkNoteEntity) -> Unit = remember(state.inSelectionMode) {
        { item ->
            if (state.inSelectionMode) {
                viewModel.toggleSelection(item.id)
            } else {
                viewModel.recordOpened(item.id)
                onOpenDetail(item.id)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MainUiEvent.ShowMessage -> showSingleSnackbar(event.message)
                is MainUiEvent.NoteTrashed -> showSingleSnackbar(
                    message = "Moved to Recycle Bin",
                    actionLabel = "Undo",
                    onAction = { viewModel.restoreFromTrash(event.entity) }
                )
                is MainUiEvent.NoteMovedToVault -> showSingleSnackbar(
                    message = "Moved to Hidden Vault",
                    actionLabel = "Undo",
                    onAction = { viewModel.undoMoveToVault(event.entity) }
                )
                is MainUiEvent.OpenCreatedNote -> onOpenDetail(event.noteId)
                MainUiEvent.CloseAddDialog -> showAddDialog = false
            }
        }
    }

    val isSingleTypeFilter = state.selectedFilter != FeedFilter.ALL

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
                            Box(modifier = Modifier.padding(start = 8.dp)) {
                                CrispIconButton(Icons.Rounded.Close, "Clear selection", onClick = viewModel::clearSelection)
                            }
                        },
                        title = { Text("${state.selectedIds.size} selected", fontWeight = FontWeight.Bold) },
                        actions = {
                            CrispIconButton(Icons.Rounded.Lock, "Move to Vault", tint = VaultAccent, onClick = viewModel::moveSelectedToVault)
                            Spacer(modifier = Modifier.width(6.dp))
                            CrispIconButton(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "Move to Trash",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(end = 8.dp),
                                onClick = viewModel::trashSelected
                            )
                        }
                    )
                } else {
                    // Decluttered TopAppBar: brand mark + 4 clean high-contrast icons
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
                                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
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
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(end = 10.dp)
                            ) {
                                if (!state.stealthModeEnabled) {
                                    CrispIconButton(
                                        icon = Icons.Rounded.Lock,
                                        contentDescription = "Hidden Vault",
                                        tint = VaultAccent,
                                        size = 36.dp,
                                        iconSize = 18.dp,
                                        onClick = onOpenVault
                                    )
                                }
                                CrispIconButton(
                                    icon = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = "Sort & Group",
                                    size = 36.dp,
                                    iconSize = 18.dp,
                                    onClick = { showSortSheet = true }
                                )
                                CrispIconButton(
                                    icon = if (state.isGridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                    contentDescription = "Toggle grid/list",
                                    size = 36.dp,
                                    iconSize = 18.dp,
                                    onClick = viewModel::toggleViewMode
                                )
                                CrispIconButton(
                                    icon = Icons.Rounded.Settings,
                                    contentDescription = "Settings",
                                    size = 36.dp,
                                    iconSize = 18.dp,
                                    onClick = onOpenSettings
                                )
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
                // Single-line 52.dp search bar + floating Trie autocomplete
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = viewModel::onSearchQueryChange,
                            placeholder = {
                                Text("Search links, notes, tags...", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f))
                            },
                            trailingIcon = {
                                if (state.searchQuery.isNotEmpty()) {
                                    CrispIconButton(
                                        icon = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        size = 28.dp,
                                        iconSize = 15.dp,
                                        onClick = { viewModel.onSearchQueryChange("") }
                                    )
                                }
                            },
                            singleLine = true,
                            maxLines = 1,
                            shape = RoundedCornerShape(50),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        )

                        AnimatedVisibility(visible = state.searchSuggestions.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shadowElevation = 6.dp,
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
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

                // 1. Pinned Primary Filter Strip (4 equal-weight pills, always visible, NEVER scrolls off-screen)
                val primaryFilters = remember {
                    listOf(FeedFilter.ALL, FeedFilter.LINKS, FeedFilter.NOTES, FeedFilter.CHECKLISTS)
                }
                val platformFilters = remember {
                    listOf(
                        FeedFilter.INSTAGRAM,
                        FeedFilter.YOUTUBE,
                        FeedFilter.DISCORD,
                        FeedFilter.TWITCH,
                        FeedFilter.X,
                        FeedFilter.OTHER
                    )
                }
                val isPlatformFilterActive = state.selectedFilter in platformFilters

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    primaryFilters.forEach { filter ->
                        val selected = state.selectedFilter == filter
                        val shortTitle = when (filter) {
                            FeedFilter.ALL -> "All ${state.totalCount}"
                            FeedFilter.LINKS -> "Links ${state.linksCount}"
                            FeedFilter.NOTES -> "Notes ${state.notesCount}"
                            FeedFilter.CHECKLISTS -> "Tasks ${state.checklistsCount}"
                            else -> filter.label
                        }
                        Surface(
                            onClick = { viewModel.onFilterSelect(filter) },
                            shape = RoundedCornerShape(50),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
                            },
                            border = BorderStroke(
                                width = if (selected) 1.3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.weight(1f).height(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(
                                    text = shortTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // 2. Compact Quick Action Row: + Quick Note | Platform Dropdown (removable badge) | Insights | Collections
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = viewModel::createNewNote,
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.height(34.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Quick Note",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Box {
                        Surface(
                            onClick = {
                                if (isPlatformFilterActive) {
                                    viewModel.onFilterSelect(FeedFilter.ALL)
                                } else {
                                    showPlatformMenu = true
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = if (isPlatformFilterActive) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
                            },
                            border = BorderStroke(
                                width = if (isPlatformFilterActive) 1.3.dp else 1.dp,
                                color = if (isPlatformFilterActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isPlatformFilterActive) state.selectedFilter.label else "Platform",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isPlatformFilterActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Icon(
                                    imageVector = if (isPlatformFilterActive) Icons.Rounded.Close else Icons.Rounded.ExpandMore,
                                    contentDescription = if (isPlatformFilterActive) "Clear platform filter" else "Filter by platform",
                                    tint = if (isPlatformFilterActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showPlatformMenu,
                            onDismissRequest = { showPlatformMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Platforms", maxLines = 1) },
                                onClick = {
                                    showPlatformMenu = false
                                    viewModel.onFilterSelect(FeedFilter.ALL)
                                }
                            )
                            platformFilters.forEach { pf ->
                                DropdownMenuItem(
                                    text = { Text(pf.label, maxLines = 1) },
                                    onClick = {
                                        showPlatformMenu = false
                                        viewModel.onFilterSelect(pf)
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    CrispIconButton(
                        icon = Icons.Rounded.AutoGraph,
                        contentDescription = "Insights",
                        size = 34.dp,
                        iconSize = 17.dp,
                        onClick = { showInsightsSheet = true }
                    )

                    if (state.collections.isNotEmpty()) {
                        CrispIconButton(
                            icon = if (showCollectionsRow) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle collections",
                            tint = if (state.selectedCollectionId != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                            size = 34.dp,
                            iconSize = 18.dp,
                            onClick = { showCollectionsRow = !showCollectionsRow }
                        )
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
                                leadingIcon = { Icon(collectionIcon(col.iconName), null, modifier = Modifier.size(14.dp)) },
                                label = { Text(col.name, style = MaterialTheme.typography.labelSmall) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                    selectedContainerColor = accent.copy(alpha = 0.22f),
                                    selectedLabelColor = accent,
                                    selectedLeadingIconColor = accent
                                ),
                                modifier = Modifier.height(32.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Direct non-overlapping rendering (zero double-drawn ghosting crossfades on LazyLists!)
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        state.totalCount == 0 -> EmptyNotepadState(
                            onPasteClipboard = {
                                val clipboard = context.getSystemService<ClipboardManager>()
                                val raw = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                val url = UrlExtractor.extractFirstUrl(raw) ?: raw?.let(UrlExtractor::normalizeUserInput)
                                if (url != null) {
                                    viewModel.addManualLink(url, "", null, false)
                                } else {
                                    showSingleSnackbar("No valid link in clipboard")
                                }
                            },
                            onOpenGuide = { showShareGuideSheet = true },
                            modifier = Modifier.fillMaxSize()
                        )
                        state.notes.isEmpty() -> NoMatchesState(modifier = Modifier.fillMaxSize())
                        state.workspaceMode == WorkspaceMode.DUAL_TABS && !isSingleTypeFilter -> DualTabsWorkspace(
                            state = state,
                            collectionsById = collectionsById,
                            expandedIds = expandedCardIds,
                            onToggleExpand = toggleExpandCard,
                            onCardClick = handleCardClick,
                            onOpenUrl = handleOpenItemUrl,
                            onCopyUrl = { url ->
                                copyUrlToClipboard(context, url)
                                showSingleSnackbar("URL copied")
                            },
                            viewModel = viewModel
                        )
                        state.workspaceMode == WorkspaceMode.SIDE_BY_SIDE && !isSingleTypeFilter && isWideScreen -> SideBySideWorkspace(
                            state = state,
                            collectionsById = collectionsById,
                            expandedIds = expandedCardIds,
                            onToggleExpand = toggleExpandCard,
                            onCardClick = handleCardClick,
                            onOpenUrl = handleOpenItemUrl,
                            onCopyUrl = { url ->
                                copyUrlToClipboard(context, url)
                                showSingleSnackbar("URL copied")
                            },
                            viewModel = viewModel
                        )
                        state.workspaceMode == WorkspaceMode.NOTES_BELOW_LINKS && !isSingleTypeFilter -> NotesBelowLinksWorkspace(
                            state = state,
                            collectionsById = collectionsById,
                            expandedIds = expandedCardIds,
                            onToggleExpand = toggleExpandCard,
                            onCardClick = handleCardClick,
                            onOpenUrl = handleOpenItemUrl,
                            onCopyUrl = { url ->
                                copyUrlToClipboard(context, url)
                                showSingleSnackbar("URL copied")
                            },
                            viewModel = viewModel
                        )
                        else -> UnifiedFeedWorkspace(
                            state = state,
                            collectionsById = collectionsById,
                            expandedIds = expandedCardIds,
                            onToggleExpand = toggleExpandCard,
                            onCardClick = handleCardClick,
                            onOpenUrl = handleOpenItemUrl,
                            onCopyUrl = { url ->
                                copyUrlToClipboard(context, url)
                                showSingleSnackbar("URL copied")
                            },
                            viewModel = viewModel
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = fabExpanded && !state.inSelectionMode,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        fabExpanded = false
                    }
            )
        }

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
            groupIntoSections = state.groupIntoSections,
            onToggleGroupSections = viewModel::setGroupIntoSections,
            onSelectMode = viewModel::setSortMode,
            onDismiss = { showSortSheet = false }
        )
    }

    if (showInsightsSheet) {
        InsightsBottomSheet(insights = state.insights, onDismiss = { showInsightsSheet = false })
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
                viewModel.recordOpened(existing.id)
                onOpenDetail(existing.id)
            },
            onDismiss = { showAddDialog = false },
            onAddLink = { url, note, colId, hidden -> viewModel.addManualLink(url, note, colId, hidden) }
        )
    }

    unsafeUrlPending?.let { pending ->
        UnsafeUrlWarningDialog(
            url = pending,
            onConfirmOpen = {
                unsafeUrlPending = null
                openExternalUrl(context, pending) { msg -> showSingleSnackbar(msg) }
            },
            onDismiss = { unsafeUrlPending = null }
        )
    }
}

@Composable
private fun UnifiedFeedWorkspace(
    state: MainUiState,
    collectionsById: Map<Long, CollectionEntity>,
    expandedIds: Set<Long>,
    onToggleExpand: (Long) -> Unit,
    onCardClick: (LinkNoteEntity) -> Unit,
    onOpenUrl: (LinkNoteEntity) -> Unit,
    onCopyUrl: (String) -> Unit,
    viewModel: MainViewModel
) {
    val haptics = LocalHapticFeedback.current
    val gridCols = LocalAppearanceConfig.current.gridDensity.columns
    val useSections = state.groupIntoSections && state.sections.isNotEmpty()

    if (state.isGridMode) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(gridCols),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 108.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            state.rediscoverCandidate?.let { candidate ->
                item(key = "rediscover_card", span = { GridItemSpan(maxLineSpan) }) {
                    RediscoverCard(candidate, onOpen = { onCardClick(candidate) }, onDismiss = { viewModel.dismissRediscover(candidate.id) })
                }
            }
            if (useSections) {
                state.sections.forEach { section ->
                    item(key = section.key, span = { GridItemSpan(maxLineSpan) }) {
                        SectionHeaderDivider(section.title, section.items.size)
                    }
                    items(
                        items = section.items,
                        key = { it.id },
                        span = { item -> if (item.id in expandedIds) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                        contentType = { it.entryType }
                    ) { item ->
                        FeedCardItem(item, collectionsById, state, true, item.id in expandedIds, onToggleExpand, onCardClick, onOpenUrl, onCopyUrl, viewModel, haptics, Modifier.animateItem())
                    }
                }
            } else {
                items(
                    items = state.notes,
                    key = { it.id },
                    span = { item -> if (item.id in expandedIds) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                    contentType = { it.entryType }
                ) { item ->
                    FeedCardItem(item, collectionsById, state, true, item.id in expandedIds, onToggleExpand, onCardClick, onOpenUrl, onCopyUrl, viewModel, haptics, Modifier.animateItem())
                }
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            state.rediscoverCandidate?.let { candidate ->
                item(key = "rediscover_card") {
                    RediscoverCard(candidate, onOpen = { onCardClick(candidate) }, onDismiss = { viewModel.dismissRediscover(candidate.id) })
                }
            }
            if (useSections) {
                state.sections.forEach { section ->
                    item(key = section.key) { SectionHeaderDivider(section.title, section.items.size) }
                    items(items = section.items, key = { it.id }, contentType = { it.entryType }) { item ->
                        FeedCardItem(
                            item, collectionsById, state, false, item.id in expandedIds, onToggleExpand, onCardClick, onOpenUrl, onCopyUrl, viewModel, haptics,
                            Modifier.animateItem(placementSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
                        )
                    }
                }
            } else {
                items(items = state.notes, key = { it.id }, contentType = { it.entryType }) { item ->
                    FeedCardItem(
                        item, collectionsById, state, false, item.id in expandedIds, onToggleExpand, onCardClick, onOpenUrl, onCopyUrl, viewModel, haptics,
                        Modifier.animateItem(placementSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesBelowLinksWorkspace(
    state: MainUiState,
    collectionsById: Map<Long, CollectionEntity>,
    expandedIds: Set<Long>,
    onToggleExpand: (Long) -> Unit,
    onCardClick: (LinkNoteEntity) -> Unit,
    onOpenUrl: (LinkNoteEntity) -> Unit,
    onCopyUrl: (String) -> Unit,
    viewModel: MainViewModel
) {
    val haptics = LocalHapticFeedback.current
    val gridCols = LocalAppearanceConfig.current.gridDensity.columns

    LazyVerticalGrid(
        columns = GridCells.Fixed(if (state.isGridMode) gridCols else 1),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 108.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "links_hdr", span = { GridItemSpan(maxLineSpan) }) {
            SectionHeaderDivider("Saved Links", state.linkItems.size)
        }
        items(
            items = state.linkItems,
            key = { it.id },
            span = { item -> if (item.id in expandedIds) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
            contentType = { it.entryType }
        ) { item ->
            FeedCardItem(item, collectionsById, state, state.isGridMode, item.id in expandedIds, onToggleExpand, onCardClick, onOpenUrl, onCopyUrl, viewModel, haptics, Modifier.animateItem())
        }

        item(key = "notes_hdr", span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionHeaderDivider("Notes & Checklists", state.noteItems.size, Modifier.weight(1f))
                TextButton(onClick = viewModel::createNewNote) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Quick Note", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (state.noteItems.isEmpty()) {
            item(key = "notes_empty", span = { GridItemSpan(maxLineSpan) }) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Rounded.StickyNote2, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("No notes yet. Tap + Quick Note to start a notepad.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(state.noteItems, key = { it.id }, contentType = { it.entryType }) { item ->
                FeedCardItem(item, collectionsById, state, state.isGridMode, false, onToggleExpand, onCardClick, onOpenUrl, onCopyUrl, viewModel, haptics, Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun SideBySideWorkspace(
    state: MainUiState,
    collectionsById: Map<Long, CollectionEntity>,
    expandedIds: Set<Long>,
    onToggleExpand: (Long) -> Unit,
    onCardClick: (LinkNoteEntity) -> Unit,
    onOpenUrl: (LinkNoteEntity) -> Unit,
    onCopyUrl: (String) -> Unit,
    viewModel: MainViewModel
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            SectionHeaderDivider("Links", state.linkItems.size, Modifier.height(30.dp).padding(horizontal = 4.dp))
            LazyColumn(
                contentPadding = PaddingValues(top = 6.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(state.linkItems, key = { it.id }, contentType = { it.entryType }) { item ->
                    FeedCardItem(item, collectionsById, state, true, item.id in expandedIds, onToggleExpand, onCardClick, onOpenUrl, onCopyUrl, viewModel, haptics, Modifier.animateItem())
                }
            }
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            SectionHeaderDivider("Notes", state.noteItems.size, Modifier.height(30.dp).padding(horizontal = 4.dp))
            LazyColumn(
                contentPadding = PaddingValues(top = 6.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(state.noteItems, key = { it.id }, contentType = { it.entryType }) { item ->
                    FeedCardItem(item, collectionsById, state, true, false, onToggleExpand, onCardClick, onOpenUrl, onCopyUrl, viewModel, haptics, Modifier.animateItem())
                }
            }
        }
    }
}

@Composable
private fun DualTabsWorkspace(
    state: MainUiState,
    collectionsById: Map<Long, CollectionEntity>,
    expandedIds: Set<Long>,
    onToggleExpand: (Long) -> Unit,
    onCardClick: (LinkNoteEntity) -> Unit,
    onOpenUrl: (LinkNoteEntity) -> Unit,
    onCopyUrl: (String) -> Unit,
    viewModel: MainViewModel
) {
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val gridCols = LocalAppearanceConfig.current.gridDensity.columns

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(
            selectedTabIndex = pagerState.currentPage,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = pagerState.currentPage == 0,
                onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Link, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Links (${state.linkItems.size})", fontWeight = FontWeight.SemiBold)
                    }
                }
            )
            Tab(
                selected = pagerState.currentPage == 1,
                onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Rounded.StickyNote2, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Notes (${state.noteItems.size})", fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }

        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            val itemsForPage = if (page == 0) state.linkItems else state.noteItems
            if (state.isGridMode) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridCols),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 104.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = itemsForPage,
                        key = { it.id },
                        span = { item -> if (item.id in expandedIds) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                        contentType = { it.entryType }
                    ) { item ->
                        FeedCardItem(item, collectionsById, state, true, item.id in expandedIds, onToggleExpand, onCardClick, onOpenUrl, onCopyUrl, viewModel, haptics, Modifier.animateItem())
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(itemsForPage, key = { it.id }, contentType = { it.entryType }) { item ->
                        FeedCardItem(item, collectionsById, state, false, item.id in expandedIds, onToggleExpand, onCardClick, onOpenUrl, onCopyUrl, viewModel, haptics, Modifier.animateItem())
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedCardItem(
    item: LinkNoteEntity,
    collectionsById: Map<Long, CollectionEntity>,
    state: MainUiState,
    isGrid: Boolean,
    isExpanded: Boolean,
    onToggleExpand: (Long) -> Unit,
    onCardClick: (LinkNoteEntity) -> Unit,
    onOpenUrl: (LinkNoteEntity) -> Unit,
    onCopyUrl: (String) -> Unit,
    viewModel: MainViewModel,
    haptics: androidx.compose.ui.hapticfeedback.HapticFeedback,
    modifier: Modifier = Modifier
) {
    val model = remember(item, collectionsById, state.retryingIds, state.aiGeneratingIds, isGrid, isExpanded, state.selectedIds, state.inSelectionMode) {
        LinkCardUiModel(
            item = item,
            collection = item.collectionId?.let { collectionsById[it] },
            isRetrying = item.id in state.retryingIds,
            isGridMode = isGrid && !isExpanded,
            isSelected = item.id in state.selectedIds,
            inSelectionMode = state.inSelectionMode,
            isVaultMode = false,
            isExpanded = isExpanded,
            isGeneratingAi = item.id in state.aiGeneratingIds
        )
    }
    val actions = remember(item, viewModel, onCardClick, onOpenUrl, onCopyUrl, onToggleExpand, haptics) {
        LinkCardActions(
            onClick = { onCardClick(item) },
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.toggleSelection(item.id)
            },
            onOpen = { onOpenUrl(item) },
            onCopyUrl = { item.url?.let(onCopyUrl) },
            onTogglePin = { viewModel.togglePin(item) },
            onMoveVault = { viewModel.moveToVault(item) },
            onRetryFetch = { viewModel.retryMetadataFetch(item) },
            onDelete = { viewModel.moveToTrash(item) },
            onToggleChecklistItem = { checkId -> viewModel.toggleChecklistItem(item, checkId) },
            onToggleExpand = { onToggleExpand(item.id) },
            onSaveInlineNote = { text -> viewModel.saveInlineNote(item, text) },
            onSaveInlineAiNotes = { text -> viewModel.saveInlineAiNotes(item, text) },
            onGenerateAiNotes = { viewModel.generateInlineAiNotes(item) },
            onOpenFullView = { onCardClick(item) }
        )
    }
    SwipeableLinkNoteCard(model = model, actions = actions, modifier = modifier)
}

@Composable
private fun SectionHeaderDivider(title: String, count: Int, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.width(6.dp))
        Text("$count", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(8.dp))
        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f), thickness = 0.75.dp)
    }
}

@Composable
private fun RediscoverCard(item: LinkNoteEntity, onOpen: () -> Unit, onDismiss: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(38.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Rediscover • Worth Revisiting", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(DateTimeFormatter.formatRelativeAndExact(item.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            CrispIconButton(Icons.Rounded.Close, "Dismiss", size = 30.dp, iconSize = 15.dp, onClick = onDismiss)
        }
    }
}

@Composable
private fun EmptyNotepadState(onPasteClipboard: () -> Unit, onOpenGuide: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier.size(94.dp).background(
                    brush = Brush.sweepGradient(listOf(Color(0xFF60A5FA), Color(0xFF818CF8), Color(0xFF1E293B), Color(0xFF60A5FA))),
                    shape = CircleShape
                )
            )
            Box(modifier = Modifier.size(86.dp).background(MaterialTheme.colorScheme.background, CircleShape), contentAlignment = Alignment.Center) {
                Image(painter = painterResource(R.drawable.ic_linkpad_brand), contentDescription = "LinkPad", modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)))
            }
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text("Your visual link notepad", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(6.dp))
        Text("Save links, notes, checklists, and private files with permanent previews.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(22.dp))
        Button(onClick = onPasteClipboard, shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.ContentPaste, null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Paste from Clipboard", fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(onClick = onOpenGuide, shape = RoundedCornerShape(50), border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Share, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("How to Share from Instagram / YouTube", maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun NoMatchesState(modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.SearchOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(52.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text("No matching items", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(4.dp))
        Text("Try a different search term, filter, or collection.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

fun openExternalUrl(context: Context, url: String, onError: (String) -> Unit) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
    } catch (_: Exception) {
        onError("No app found to open this link")
    }
}

fun copyUrlToClipboard(context: Context, url: String) {
    val clipboard = context.getSystemService<ClipboardManager>() ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("LinkPad URL", url))
}
