package com.example.linkpad.ui.vault

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.linkpad.audio.SaveSoundPlayer
import com.example.linkpad.data.LinkNoteRepository
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.data.model.FeedFilter
import com.example.linkpad.data.preferences.AppSettings
import com.example.linkpad.data.preferences.VaultPreferences
import com.example.linkpad.data.security.PinHasher
import com.example.linkpad.domain.dsa.RealWorldSortEngine
import com.example.linkpad.ui.components.CrispIconButton
import com.example.linkpad.ui.components.SafeUrlGuard
import com.example.linkpad.ui.components.SortBottomSheet
import com.example.linkpad.ui.components.SwipeableLinkNoteCard
import com.example.linkpad.ui.components.UnsafeUrlWarningDialog
import com.example.linkpad.ui.main.copyUrlToClipboard
import com.example.linkpad.ui.main.openExternalUrl
import com.example.linkpad.ui.settings.canUseBiometric
import com.example.linkpad.ui.settings.findFragmentActivity
import com.example.linkpad.ui.settings.promptBiometric
import com.example.linkpad.ui.theme.VaultAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HiddenVaultScreen(
    repository: LinkNoteRepository,
    preferences: VaultPreferences,
    soundPlayer: SaveSoundPlayer,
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
    val collections by repository.observeCollections().collectAsStateWithLifecycle(initialValue = emptyList())
    val collectionsById = remember(collections) { collections.associateBy { it.id } }

    var isUnlocked by remember { mutableStateOf(false) }
    var unlockAnimating by remember { mutableStateOf(false) }
    var showPinPadInstead by remember { mutableStateOf(false) }
    var biometricAttempted by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var setupFirstPin by remember { mutableStateOf("") }
    var setupConfirming by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var lastBackgroundedAt by remember { mutableLongStateOf(0L) }
    var lockoutRemainingSec by remember { mutableLongStateOf(0L) }
    var unsafeUrlPending by remember { mutableStateOf<String?>(null) }

    // Memory hygiene: decrypted Vault rows are ONLY collected while Vault is unlocked
    val hiddenNotesFlow = remember(isUnlocked, repository) {
        if (isUnlocked) repository.observeHiddenNotesDecrypted() else flowOf(emptyList())
    }
    val hiddenNotes by hiddenNotesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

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
                    launch(Dispatchers.IO) { soundPlayer.playVaultAction(settings.soundPreset) }
                    snackbarHostState.showSnackbar("Imported private file")
                } else {
                    snackbarHostState.showSnackbar("Couldn't import file")
                }
            }
        }
    }

    val biometricAvailable = remember(context) { canUseBiometric(context) }

    // FLAG_SECURE is managed centrally inside LinkPadNavHost using Activity lifecycleScope
    // so navigating away never leaks FLAG_SECURE when this composable leaves composition.

    // Configurable Vault Auto-Lock timeout (Immediate / 1 min / 5 min)
    DisposableEffect(lifecycleOwner, settings.vaultAutoLockTimeout) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    lastBackgroundedAt = System.currentTimeMillis()
                    if (settings.vaultAutoLockTimeout.delayMs == 0L) {
                        isUnlocked = false
                        unlockAnimating = false
                        pinInput = ""
                        selectedIds = emptySet()
                    }
                }
                Lifecycle.Event.ON_START -> {
                    if (isUnlocked && lastBackgroundedAt > 0L) {
                        val elapsed = System.currentTimeMillis() - lastBackgroundedAt
                        if (elapsed >= settings.vaultAutoLockTimeout.delayMs && settings.vaultAutoLockTimeout.delayMs > 0L) {
                            isUnlocked = false
                            unlockAnimating = false
                            pinInput = ""
                            selectedIds = emptySet()
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Live brute-force lockout countdown
    LaunchedEffect(settings.pinLockoutUntilMs) {
        while (true) {
            val rem = PinHasher.computeLockoutRemainingMs(settings.pinLockoutUntilMs)
            lockoutRemainingSec = (rem + 999L) / 1000L
            if (rem <= 0L) break
            delay(1.seconds)
        }
    }

    fun triggerUnlock() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        unlockAnimating = true
        scope.launch {
            launch(Dispatchers.IO) { soundPlayer.playVaultAction(settings.soundPreset) }
            delay(220.milliseconds)
            isUnlocked = true
        }
    }

    fun launchBiometric() {
        val host = activity ?: return
        if (!biometricAvailable) {
            showPinPadInstead = true
            return
        }
        promptBiometric(
            activity = host,
            title = "Unlock Hidden Vault",
            subtitle = "Touch sensor to access protected items",
            onSuccess = { triggerUnlock() },
            onFailure = { /* User can retry or tap Use PIN */ }
        )
    }

    // Auto-trigger Fingerprint / Biometric immediately on entry
    LaunchedEffect(Unit) {
        if (!isUnlocked && !biometricAttempted) {
            biometricAttempted = true
            if (biometricAvailable) {
                delay(120.milliseconds)
                launchBiometric()
            } else {
                showPinPadInstead = true
            }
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
                            Box(modifier = Modifier.padding(start = 8.dp)) {
                                CrispIconButton(
                                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    onClick = onBack
                                )
                            }
                        },
                        title = { Text("Hidden Vault", fontWeight = FontWeight.Bold) }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        // Biometric-first default screen (if enrolled and user didn't switch to PIN)
                        biometricAvailable && !showPinPadInstead -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    onClick = ::launchBiometric,
                                    shape = CircleShape,
                                    color = VaultAccent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.5.dp, VaultAccent.copy(alpha = 0.55f)),
                                    modifier = Modifier.size(96.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Fingerprint,
                                            contentDescription = "Touch sensor to unlock Vault",
                                            tint = VaultAccent,
                                            modifier = Modifier.size(52.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(20.dp))
                                Text(
                                    text = "Touch sensor to unlock Vault",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Encrypted locally with Android Keystore AES-256-GCM",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(26.dp))
                                Button(
                                    onClick = ::launchBiometric,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VaultAccent,
                                        contentColor = Color(0xFF140D02)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Retry Fingerprint", fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { showPinPadInstead = true },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Use PIN instead", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        !settings.hasPinConfigured -> {
                            val activeLen = if (setupConfirming) pinInput.length else setupFirstPin.length
                            PinPadContent(
                                title = if (setupConfirming) "Confirm Vault PIN" else "Set Up Vault PIN",
                                subtitle = if (setupConfirming) "Re-enter your 4-digit PIN" else "Create a 4-digit backup PIN (PBKDF2 protected)",
                                enteredLength = activeLen,
                                isUnlocked = unlockAnimating,
                                errorText = errorText,
                                showBiometricButton = biometricAvailable,
                                onBiometricClick = {
                                    showPinPadInstead = false
                                    launchBiometric()
                                },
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
                        }

                        else -> {
                            val isLockedOut = lockoutRemainingSec > 0L
                            PinPadContent(
                                title = if (isLockedOut) "Too Many Attempts" else "Vault Locked",
                                subtitle = if (isLockedOut) {
                                    "Try again in ${lockoutRemainingSec}s"
                                } else {
                                    "Enter your 4-digit PIN or use fingerprint"
                                },
                                enteredLength = pinInput.length,
                                isUnlocked = unlockAnimating,
                                errorText = if (isLockedOut) "Locked for ${lockoutRemainingSec}s" else errorText,
                                showBiometricButton = biometricAvailable,
                                onBiometricClick = { launchBiometric() },
                                onDigit = { digit ->
                                    if (isLockedOut) return@PinPadContent
                                    errorText = null
                                    if (pinInput.length < 4) {
                                        pinInput += digit
                                        if (pinInput.length == 4) {
                                            val candidate = pinInput
                                            scope.launch {
                                                if (preferences.verifyPin(candidate)) {
                                                    triggerUnlock()
                                                } else {
                                                    val updatedSettings = preferences.currentSettings()
                                                    val rem = PinHasher.computeLockoutRemainingMs(updatedSettings.pinLockoutUntilMs)
                                                    errorText = if (rem > 0L) {
                                                        "Locked for ${(rem + 999L) / 1000L}s"
                                                    } else {
                                                        val left = PinHasher.MAX_FAILED_ATTEMPTS - updatedSettings.failedPinAttempts
                                                        "Incorrect PIN ($left tries left)"
                                                    }
                                                    pinInput = ""
                                                }
                                            }
                                        }
                                    }
                                },
                                onBackspace = {
                                    if (isLockedOut) return@PinPadContent
                                    errorText = null
                                    pinInput = pinInput.dropLast(1)
                                }
                            )
                        }
                    }
                }
            }
        } else {
            val filtered: List<LinkNoteEntity> = remember(hiddenNotes, searchQuery, selectedFilter, settings.sortMode) {
                val q = searchQuery.trim()
                val matching = hiddenNotes.filter { note ->
                    val matchFilter = selectedFilter.matches(note.entryType, note.platform)
                    val matchQ = q.isEmpty() ||
                        note.title.contains(q, ignoreCase = true) ||
                        note.note.contains(q, ignoreCase = true) ||
                        note.url.orEmpty().contains(q, ignoreCase = true)
                    matchFilter && matchQ
                }
                RealWorldSortEngine.sort(matching, settings.sortMode)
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
                            contentColor = Color(0xFF140D02),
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
                                Box(modifier = Modifier.padding(start = 8.dp)) {
                                    CrispIconButton(
                                        icon = Icons.Rounded.Close,
                                        contentDescription = "Clear selection",
                                        onClick = { selectedIds = emptySet() }
                                    )
                                }
                            },
                            title = { Text("${selectedIds.size} selected", fontWeight = FontWeight.Bold) },
                            actions = {
                                CrispIconButton(
                                    icon = Icons.Rounded.LockOpen,
                                    contentDescription = "Unhide selected",
                                    tint = VaultAccent,
                                    onClick = {
                                        val ids = selectedIds.toList()
                                        scope.launch {
                                            repository.setHiddenBatch(ids, hidden = false)
                                            selectedIds = emptySet()
                                            snackbarHostState.showSnackbar("Moved ${ids.size} back to Main")
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                CrispIconButton(
                                    icon = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Trash selected",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(end = 8.dp),
                                    onClick = {
                                        val ids = selectedIds.toList()
                                        scope.launch {
                                            repository.trashBatch(ids)
                                            selectedIds = emptySet()
                                            snackbarHostState.showSnackbar("Moved ${ids.size} to Recycle Bin")
                                        }
                                    }
                                )
                            }
                        )
                    } else {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                            navigationIcon = {
                                Box(modifier = Modifier.padding(start = 8.dp)) {
                                    CrispIconButton(
                                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        onClick = onBack
                                    )
                                }
                            },
                            title = {
                                Column {
                                    Text("Hidden Vault", fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "AES-256 encrypted • Screenshots blocked",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VaultAccent
                                    )
                                }
                            },
                            actions = {
                                CrispIconButton(
                                    icon = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = "Sort vault",
                                    onClick = { showSortSheet = true }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                CrispIconButton(
                                    icon = Icons.Rounded.Lock,
                                    contentDescription = "Lock vault",
                                    tint = VaultAccent,
                                    modifier = Modifier.padding(end = 8.dp),
                                    onClick = {
                                        isUnlocked = false
                                        unlockAnimating = false
                                        showPinPadInstead = false
                                        pinInput = ""
                                    }
                                )
                            }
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
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search encrypted vault...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                CrispIconButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = "Clear",
                                    size = 30.dp,
                                    iconSize = 16.dp,
                                    onClick = { searchQuery = "" }
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = VaultAccent,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .height(52.dp)
                    )

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(FeedFilter.entries) { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter.label) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VaultAccent.copy(alpha = 0.22f),
                                    selectedLabelColor = VaultAccent
                                )
                            )
                        }
                    }

                    if (filtered.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = VaultAccent, modifier = Modifier.size(56.dp))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Your Private Vault is empty",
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
                                val model = remember(item, collectionsById, retryingIds, selectedIds, inSelectionMode) {
                                    com.example.linkpad.ui.components.LinkCardUiModel(
                                        item = item,
                                        collection = item.collectionId?.let { collectionsById[it] },
                                        isRetrying = item.id in retryingIds,
                                        isGridMode = false,
                                        isSelected = item.id in selectedIds,
                                        inSelectionMode = inSelectionMode,
                                        isVaultMode = true
                                    )
                                }
                                val actions = remember(item, inSelectionMode, retryingIds) {
                                    com.example.linkpad.ui.components.LinkCardActions(
                                        onClick = {
                                            if (inSelectionMode) {
                                                selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                                            } else {
                                                scope.launch(Dispatchers.IO) { repository.recordOpened(item.id) }
                                                onOpenDetail(item.id)
                                            }
                                        },
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                                        },
                                        onOpen = {
                                            val url = item.url
                                            if (url.isNullOrBlank()) {
                                                onOpenDetail(item.id)
                                            } else if (SafeUrlGuard.needsWarning(url)) {
                                                unsafeUrlPending = url
                                            } else {
                                                scope.launch(Dispatchers.IO) { repository.recordOpened(item.id) }
                                                openExternalUrl(context, url) { msg ->
                                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                                }
                                            }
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
                                        }
                                    )
                                }
                                SwipeableLinkNoteCard(
                                    model = model,
                                    actions = actions,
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
            onSelectMode = { mode -> scope.launch { preferences.setSortMode(mode) } },
            onDismiss = { showSortSheet = false }
        )
    }

    unsafeUrlPending?.let { pending ->
        UnsafeUrlWarningDialog(
            url = pending,
            onConfirmOpen = {
                unsafeUrlPending = null
                openExternalUrl(context, pending) { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            },
            onDismiss = { unsafeUrlPending = null }
        )
    }
}
