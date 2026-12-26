package com.example.linkpad.ui.vault

import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.linkpad.audio.SaveSoundPlayer
import com.example.linkpad.data.LinkNoteRepository
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.data.model.FeedFilter
import com.example.linkpad.data.preferences.AppSettings
import com.example.linkpad.data.preferences.VaultPreferences
import com.example.linkpad.domain.NaturalSortComparator
import com.example.linkpad.ui.components.SortBottomSheet
import com.example.linkpad.ui.components.SwipeableLinkNoteCard
import com.example.linkpad.ui.main.copyUrlToClipboard
import com.example.linkpad.ui.main.openExternalUrl
import com.example.linkpad.ui.settings.canUseBiometric
import com.example.linkpad.ui.settings.findFragmentActivity
import com.example.linkpad.ui.settings.promptBiometric
import com.example.linkpad.ui.theme.VaultAccent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun HiddenVaultScreen(
    repository: LinkNoteRepository,
    preferences: VaultPreferences,
    soundPlayer: SaveSoundPlayer,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onOpenDetail: (Long) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by preferences.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
    val hiddenNotes by repository.observeHiddenNotes().collectAsStateWithLifecycle(initialValue = emptyList())
    val collections by repository.observeCollections().collectAsStateWithLifecycle(initialValue = emptyList())
    val collectionsById = remember(collections) { collections.associateBy { it.id } }

    var isUnlocked by remember { mutableStateOf(false) }
    var unlockAnimating by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var setupFirstPin by remember { mutableStateOf("") }
    var setupConfirming by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(FeedFilter.ALL) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var retryingIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showSortSheet by remember { mutableStateOf(false) }

    val privateFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val meta = repository.fileStore.importFromUri(uri, isHidden = true)
                if (meta != null) {
                    repository.saveNote(
                        url = null,
                        title = meta.displayName,
                        note = "",
                        thumbnailUrl = null,
                        platform = "WEB",
                        entryType = EntryType.FILE,
                        attachments = listOf(meta),
                        isHidden = true
                    )
                    soundPlayer.playVaultAction(settings.soundPreset)
                    snackbarHostState.showSnackbar("Imported private file")
                } else {
                    snackbarHostState.showSnackbar("Couldn't import file")
                }
            }
        }
    }

    val biometricAvailable = remember(context) { canUseBiometric(context) }

    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                isUnlocked = false
                unlockAnimating = false
                pinInput = ""
                selectedIds = emptySet()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun triggerUnlock() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        unlockAnimating = true
        scope.launch {
            soundPlayer.playVaultAction(settings.soundPreset)
            delay(260.milliseconds)
            isUnlocked = true
        }
    }

    fun launchBiometric() {
        val host = activity ?: return
        if (!biometricAvailable) return
        promptBiometric(
            activity = host,
            title = "Unlock Hidden Vault",
            subtitle = "Use fingerprint, face, or fall back to your PIN",
            onSuccess = { triggerUnlock() },
            onFailure = { }
        )
    }

    LaunchedEffect(Unit) {
        if (!isUnlocked && biometricAvailable && settings.hasPinConfigured) {
            launchBiometric()
        }
    }

    AnimatedContent(
        targetState = isUnlocked,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "vaultLockTransition"
    ) { unlocked ->
        if (!unlocked) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        },
                        title = { Text("Hidden Vault", fontWeight = FontWeight.Bold) }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    if (!settings.hasPinConfigured) {
                        val activeLen = if (setupConfirming) pinInput.length else setupFirstPin.length
                        PinPadContent(
                            title = if (setupConfirming) "Confirm Vault PIN" else "Set Up Vault PIN",
                            subtitle = if (setupConfirming) "Re-enter your 4-digit PIN" else "Create a 4-digit PIN to protect hidden items",
                            enteredLength = activeLen,
                            isUnlocked = unlockAnimating,
                            errorText = errorText,
                            onDigit = { digit ->
                                errorText = null
                                if (!setupConfirming) {
                                    if (setupFirstPin.length < 4) {
                                        setupFirstPin += digit
                                        if (setupFirstPin.length == 4) setupConfirming = true
                                    }
                                } else {
                                    if (pinInput.length < 4) {
                                        pinInput += digit
                                        if (pinInput.length == 4) {
                                            if (pinInput == setupFirstPin) {
                                                val chosenPin = setupFirstPin
                                                scope.launch {
                                                    preferences.savePin(chosenPin)
                                                    triggerUnlock()
                                                }
                                            } else {
                                                errorText = "PINs didn't match. Start over."
                                                setupFirstPin = ""
                                                pinInput = ""
                                                setupConfirming = false
                                            }
                                        }
                                    }
                                }
                            },
                            onBackspace = {
                                errorText = null
                                if (setupConfirming) pinInput = pinInput.dropLast(1)
                                else setupFirstPin = setupFirstPin.dropLast(1)
                            }
                        )
                    } else {
                        PinPadContent(
                            title = "Vault Locked",
                            subtitle = "Enter your 4-digit PIN or use biometrics",
                            enteredLength = pinInput.length,
                            isUnlocked = unlockAnimating,
                            errorText = errorText,
                            showBiometricButton = biometricAvailable,
                            onBiometricClick = { launchBiometric() },
                            onDigit = { digit ->
                                errorText = null
                                if (pinInput.length < 4) {
                                    pinInput += digit
                                    if (pinInput.length == 4) {
                                        val candidate = pinInput
                                        scope.launch {
                                            if (preferences.verifyPin(candidate)) {
                                                triggerUnlock()
                                            } else {
                                                errorText = "Incorrect PIN"
                                                pinInput = ""
                                            }
                                        }
                                    }
                                }
                            },
                            onBackspace = {
                                errorText = null
                                pinInput = pinInput.dropLast(1)
                            }
                        )
                    }
                }
            }
        } else {
            val filtered = remember(hiddenNotes, searchQuery, selectedFilter, settings.sortMode) {
                val q = searchQuery.trim()
                val matching = hiddenNotes.filter { note ->
                    val matchFilter = selectedFilter.matches(note.entryType, note.platform)
                    val matchQ = q.isEmpty() ||
                        note.title.contains(q, ignoreCase = true) ||
                        note.note.contains(q, ignoreCase = true) ||
                        note.url.orEmpty().contains(q, ignoreCase = true)
                    matchFilter && matchQ
                }
                NaturalSortComparator.sortEntities(matching, settings.sortMode)
            }
            val inSelectionMode = selectedIds.isNotEmpty()

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    if (!inSelectionMode) {
                        FloatingActionButton(
                            onClick = { privateFileLauncher.launch(arrayOf("*/*")) },
                            containerColor = VaultAccent,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.AttachFile, contentDescription = "Import Private File")
                        }
                    }
                },
                topBar = {
                    if (inSelectionMode) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = VaultAccent.copy(alpha = 0.2f)),
                            navigationIcon = {
                                IconButton(onClick = { selectedIds = emptySet() }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                                }
                            },
                            title = { Text("${selectedIds.size} selected", fontWeight = FontWeight.Bold) },
                            actions = {
                                IconButton(
                                    onClick = {
                                        val ids = selectedIds.toList()
                                        scope.launch {
                                            repository.setHiddenBatch(ids, hidden = false)
                                            selectedIds = emptySet()
                                            snackbarHostState.showSnackbar("Moved ${ids.size} back to Main")
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.LockOpen, contentDescription = "Unhide selected", tint = VaultAccent)
                                }
                                IconButton(
                                    onClick = {
                                        val ids = selectedIds.toList()
                                        scope.launch {
                                            repository.trashBatch(ids)
                                            selectedIds = emptySet()
                                            snackbarHostState.showSnackbar("Moved ${ids.size} to Recycle Bin")
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Trash selected", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        )
                    } else {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                            navigationIcon = {
                                IconButton(onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                                }
                            },
                            title = {
                                Column {
                                    Text("Hidden Vault", fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Protected • Screenshots blocked",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VaultAccent
                                    )
                                }
                            },
                            actions = {
                                IconButton(onClick = { showSortSheet = true }) {
                                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort vault")
                                }
                                IconButton(
                                    onClick = {
                                        isUnlocked = false
                                        unlockAnimating = false
                                        pinInput = ""
                                    }
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = "Lock vault", tint = VaultAccent)
                                }
                            }
                        )
                    }
                }
            ) { innerPadding ->
                Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search vault...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(FeedFilter.entries) { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter.label) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VaultAccent.copy(alpha = 0.2f),
                                    selectedLabelColor = VaultAccent
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    if (filtered.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = VaultAccent, modifier = Modifier.size(56.dp))
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = if (hiddenNotes.isEmpty()) "Your vault is empty" else "No matching vault items",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Swipe left on any item in Main, share via \"Save to Hidden Vault\", or tap the paperclip button to import private files.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { item ->
                                SwipeableLinkNoteCard(
                                    item = item,
                                    collection = item.collectionId?.let { collectionsById[it] },
                                    isRetrying = item.id in retryingIds,
                                    isGridMode = false,
                                    isSelected = item.id in selectedIds,
                                    inSelectionMode = inSelectionMode,
                                    isVaultMode = true,
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    onClick = {
                                        if (inSelectionMode) {
                                            selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                                        } else {
                                            onOpenDetail(item.id)
                                        }
                                    },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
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
                                    onTogglePin = { },
                                    onMoveVault = {
                                        scope.launch {
                                            repository.setHidden(item, hidden = false)
                                            snackbarHostState.showSnackbar("Moved back to Main")
                                        }
                                    },
                                    onRetryFetch = {
                                        if (item.id !in retryingIds && !item.url.isNullOrBlank()) {
                                            scope.launch {
                                                retryingIds = retryingIds + item.id
                                                try {
                                                    repository.retryMetadataFetch(item)
                                                    snackbarHostState.showSnackbar("Preview refreshed")
                                                } finally {
                                                    retryingIds = retryingIds - item.id
                                                }
                                            }
                                        }
                                    },
                                    onDelete = {
                                        scope.launch {
                                            repository.moveToTrash(item)
                                            snackbarHostState.showSnackbar("Moved to Recycle Bin")
                                        }
                                    },
                                    onToggleChecklistItem = { checkId ->
                                        scope.launch { repository.toggleChecklistItem(item, checkId) }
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

    if (showSortSheet) {
        SortBottomSheet(
            currentMode = settings.sortMode,
            onSelectMode = { mode ->
                scope.launch { preferences.setSortMode(mode) }
            },
            onDismiss = { showSortSheet = false }
        )
    }
}
