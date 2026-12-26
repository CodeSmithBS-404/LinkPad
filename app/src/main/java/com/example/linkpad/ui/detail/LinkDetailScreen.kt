package com.example.linkpad.ui.detail

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.linkpad.LinkPadApplication
import com.example.linkpad.ai.VideoNoteAiEngine
import com.example.linkpad.data.metadata.Platform
import com.example.linkpad.data.model.ChecklistItem
import com.example.linkpad.data.model.EntryJsonCodec
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.data.model.NOTE_COLOR_TAGS
import com.example.linkpad.domain.dsa.BacklinkGraphEngine
import com.example.linkpad.domain.dsa.InvertedIndexRecommender
import com.example.linkpad.ui.components.CrispIconButton
import com.example.linkpad.ui.components.LinkThumbnail
import com.example.linkpad.ui.components.PlatformBadge
import com.example.linkpad.ui.components.ReminderPickerDialog
import com.example.linkpad.ui.components.SafeUrlGuard
import com.example.linkpad.ui.components.UnsafeUrlWarningDialog
import com.example.linkpad.ui.components.attachmentIcon
import com.example.linkpad.ui.components.collectionIcon
import com.example.linkpad.ui.components.openPrivateAttachment
import com.example.linkpad.ui.components.parseHexColor
import com.example.linkpad.ui.main.copyUrlToClipboard
import com.example.linkpad.ui.main.openExternalUrl
import com.example.linkpad.ui.theme.VaultAccent
import com.example.linkpad.util.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LinkDetailScreen(
    app: LinkPadApplication,
    noteId: Long,
    onHiddenStateChanged: (Boolean) -> Unit,
    onOpenRelated: (Long) -> Unit,
    onBack: () -> Unit
) {
    val repository = app.repository
    val notificationManager = app.notificationManager
    val aiEngine = app.videoNoteAiEngine
    val preferences = app.vaultPreferences

    // Draft-first ID: 0L means an unsaved in-memory standalone note draft (zero blank Room rows!)
    var persistedId by rememberSaveable(noteId) { androidx.compose.runtime.mutableLongStateOf(noteId) }
    val isDraftMode = persistedId <= 0L

    val noteFlow = remember(persistedId) {
        if (persistedId > 0L) repository.observeNoteById(persistedId) else kotlinx.coroutines.flow.flowOf(null)
    }
    val note by noteFlow.collectAsStateWithLifecycle(initialValue = null)
    val allVisible by repository.observeVisibleNotes().collectAsStateWithLifecycle(initialValue = emptyList())
    val collections by repository.observeCollections().collectAsStateWithLifecycle(initialValue = emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // rememberSaveable keyed on noteId so recompositions never wipe typed edits
    var titleDraft by rememberSaveable(noteId) { mutableStateOf("") }
    var noteDraft by rememberSaveable(noteId) { mutableStateOf("") }
    var aiNoteDraft by rememberSaveable(noteId) { mutableStateOf("") }
    var aiSourceModeDraft by rememberSaveable(noteId) { mutableStateOf<String?>(null) }
    var newChecklistText by rememberSaveable(noteId) { mutableStateOf("") }
    var draftsInitialized by rememberSaveable(noteId) { mutableStateOf(noteId == 0L) }
    var activeNoteTab by rememberSaveable(noteId) { mutableIntStateOf(0) } // 0 = My Notes, 1 = AI Notes

    val undoStack = remember(noteId) { mutableStateListOf<String>() }
    val redoStack = remember(noteId) { mutableStateListOf<String>() }
    var isRetrying by remember { mutableStateOf(false) }
    var isGeneratingAi by remember { mutableStateOf(false) }
    var isPersistingDraft by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showSavedBadge by remember { mutableStateOf(false) }
    var unsafeUrlPending by remember { mutableStateOf<String?>(null) }
    val titleFocusRequester = remember { FocusRequester() }

    val latestNote by rememberUpdatedState(note)
    val latestPersistedId by rememberUpdatedState(persistedId)
    val latestTitle by rememberUpdatedState(titleDraft)
    val latestBody by rememberUpdatedState(noteDraft)
    val latestAiNotes by rememberUpdatedState(aiNoteDraft)
    val latestAiSource by rememberUpdatedState(aiSourceModeDraft)
    val latestInitialized by rememberUpdatedState(draftsInitialized)

    LaunchedEffect(noteId) {
        if (noteId > 0L) {
            withContext(Dispatchers.IO) { repository.recordOpened(noteId) }
        } else {
            // Wait 260ms after nav slide transition finishes so keyboard never stutters animation
            delay(260.milliseconds)
            runCatching { titleFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(note?.isHidden) {
        onHiddenStateChanged(note?.isHidden == true)
    }

    LaunchedEffect(note?.id) {
        val current = note
        if (current != null && !draftsInitialized) {
            titleDraft = current.title
            noteDraft = current.note
            aiNoteDraft = current.aiNotes.orEmpty()
            aiSourceModeDraft = current.aiSourceMode
            draftsInitialized = true
        }
    }

    fun persistDraftsAsync(showToastBadge: Boolean = false) {
        if (!latestInitialized) return
        val t = latestTitle
        val b = latestBody
        val ai = latestAiNotes
        val aiMode = latestAiSource
        val id = latestPersistedId

        if (id <= 0L) {
            // Draft-first rule: NEVER insert a blank note row
            if (!com.example.linkpad.data.model.DraftNotePolicy.shouldPersistDraft(t, b)) return
            if (isPersistingDraft) return
            isPersistingDraft = true
            app.applicationScope.launch {
                try {
                    val newId = repository.saveNote(
                        url = null,
                        title = t.trim().ifEmpty { "Untitled Note" },
                        note = b.trim(),
                        thumbnailUrl = null,
                        platform = "WEB",
                        entryType = EntryType.NOTE
                    )
                    withContext(Dispatchers.Main) {
                        persistedId = newId
                        isPersistingDraft = false
                        if (showToastBadge) showSavedBadge = true
                    }
                } catch (_: Exception) {
                    withContext(Dispatchers.Main) { isPersistingDraft = false }
                }
            }
            return
        }

        val current = latestNote ?: return
        val titleOrNoteDirty = t != current.title || b != current.note
        val aiDirty = ai.trim() != current.aiNotes.orEmpty().trim()
        if (!titleOrNoteDirty && !aiDirty) return

        app.applicationScope.launch {
            if (titleOrNoteDirty) {
                repository.updateTitleAndNote(current.id, t.ifBlank { "Untitled" }, b)
            }
            if (aiDirty) {
                repository.saveAiNotes(current.id, ai, aiMode ?: VideoNoteAiEngine.SOURCE_SMART_LOCAL)
            }
        }
        if (showToastBadge) {
            showSavedBadge = true
        }
    }

    // Debounced auto-save (600ms) while typing
    LaunchedEffect(titleDraft, noteDraft, aiNoteDraft, draftsInitialized) {
        if (!draftsInitialized) return@LaunchedEffect
        delay(600.milliseconds)
        persistDraftsAsync(showToastBadge = false)
    }

    LaunchedEffect(showSavedBadge) {
        if (showSavedBadge) {
            delay(1800.milliseconds)
            showSavedBadge = false
        }
    }

    DisposableEffect(noteId) {
        onDispose { persistDraftsAsync(showToastBadge = false) }
    }

    BackHandler {
        persistDraftsAsync(showToastBadge = false)
        onBack()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showReminderDialog = true
        else scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("Enable notifications to receive reminders")
        }
    }

    val attachFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val targetNote = note
                val meta = repository.fileStore.importFromUri(uri, isHidden = targetNote?.isHidden == true)
                if (meta != null) {
                    if (targetNote != null) {
                        repository.addAttachment(targetNote, meta)
                    } else {
                        val newId = repository.saveNote(
                            url = null,
                            title = titleDraft.trim().ifEmpty { meta.displayName },
                            note = noteDraft.trim(),
                            thumbnailUrl = null,
                            platform = "WEB",
                            entryType = EntryType.NOTE,
                            attachments = listOf(meta)
                        )
                        persistedId = newId
                    }
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("Attached ${meta.displayName}")
                } else {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("Couldn't attach file")
                }
            }
        }
    }

    // Virtual in-memory entity while draft is unsaved (id = 0L)
    val currentNote = note ?: if (isDraftMode) {
        com.example.linkpad.data.local.LinkNoteEntity(
            id = 0L,
            entryType = EntryType.NOTE.storageKey,
            title = "",
            note = "",
            platform = "WEB"
        )
    } else {
        null
    }
    if (currentNote == null) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    navigationIcon = {
                        Box(modifier = Modifier.padding(start = 8.dp)) {
                            CrispIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                        }
                    },
                    title = { Text("Loading...") }
                )
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }

    val entryType = remember(currentNote.entryType) { EntryType.fromKey(currentNote.entryType) }
    val platform = remember(currentNote.platform) { Platform.fromKey(currentNote.platform) }
    val checklistItems = remember(currentNote.checklistJson) { EntryJsonCodec.decodeChecklist(currentNote.checklistJson) }
    val attachments = remember(currentNote.attachmentPathsJson) { EntryJsonCodec.decodeAttachments(currentNote.attachmentPathsJson) }
    val hasChanges = titleDraft != currentNote.title ||
        noteDraft != currentNote.note ||
        aiNoteDraft.trim() != currentNote.aiNotes.orEmpty().trim()
    val wordCount = remember(noteDraft) { noteDraft.trim().split(Regex("\\s+")).count { it.isNotEmpty() } }

    fun generateAiNotesForCurrent() {
        val targetUrl = currentNote.url ?: return
        if (isGeneratingAi) return
        isGeneratingAi = true
        activeNoteTab = 1
        scope.launch {
            try {
                val settings = withContext(Dispatchers.IO) { preferences.currentSettings() }
                val apiKey = withContext(Dispatchers.IO) { preferences.getDecryptedGeminiApiKey() }
                val result = aiEngine.generateNotes(
                    url = targetUrl,
                    fallbackTitle = titleDraft.ifBlank { currentNote.title },
                    geminiApiKey = apiKey,
                    geminiModel = settings.geminiModel.modelId
                )
                if (!result.hasAiContext || result.markdownNotes.isBlank()) {
                    aiNoteDraft = ""
                    aiSourceModeDraft = null
                    repository.saveAiNotes(currentNote.id, null, null, hasAiContext = false)
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("No meaningful context found for an AI summary")
                } else {
                    aiNoteDraft = result.markdownNotes
                    aiSourceModeDraft = result.sourceMode
                    repository.saveAiNotes(currentNote.id, result.markdownNotes, result.sourceMode, hasAiContext = true)
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        result.fallbackReason ?: if (result.sourceMode == VideoNoteAiEngine.SOURCE_GEMINI_AI) {
                            "AI summary generated with Gemini"
                        } else {
                            "Local AI summary generated"
                        }
                    )
                }
            } finally {
                isGeneratingAi = false
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    Box(modifier = Modifier.padding(start = 8.dp)) {
                        CrispIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = {
                            persistDraftsAsync()
                            onBack()
                        })
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (currentNote.isHidden) "Vault ${entryType.label}" else entryType.label,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        if (showSavedBadge) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Saved", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                },
                actions = {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(end = 8.dp)) {
                        CrispIconButton(
                            icon = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Undo",
                            enabled = undoStack.isNotEmpty(),
                            size = 34.dp,
                            iconSize = 17.dp,
                            onClick = {
                                val prev = undoStack.removeAt(undoStack.lastIndex)
                                redoStack.add(noteDraft)
                                noteDraft = prev
                            }
                        )
                        CrispIconButton(
                            icon = Icons.AutoMirrored.Rounded.Redo,
                            contentDescription = "Redo",
                            enabled = redoStack.isNotEmpty(),
                            size = 34.dp,
                            iconSize = 17.dp,
                            onClick = {
                                val next = redoStack.removeAt(redoStack.lastIndex)
                                undoStack.add(noteDraft)
                                noteDraft = next
                            }
                        )
                        CrispIconButton(
                            icon = if (currentNote.isHidden) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = if (currentNote.isHidden) "Unhide" else "Move to Vault",
                            tint = VaultAccent,
                            size = 34.dp,
                            iconSize = 17.dp,
                            onClick = {
                                scope.launch {
                                    val nextHidden = !currentNote.isHidden
                                    repository.setHidden(currentNote, nextHidden)
                                    snackbarHostState.showSnackbar(if (nextHidden) "Moved to Hidden Vault" else "Moved back to Main")
                                }
                            }
                        )
                        CrispIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Move to Trash",
                            tint = MaterialTheme.colorScheme.error,
                            size = 34.dp,
                            iconSize = 17.dp,
                            onClick = {
                                scope.launch {
                                    repository.moveToTrash(currentNote)
                                    onBack()
                                }
                            }
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (entryType == EntryType.LINK) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    LinkThumbnail(
                        localThumbnailPath = currentNote.localThumbnailPath,
                        thumbnailUrl = currentNote.thumbnailUrl,
                        platform = platform,
                        url = currentNote.url.orEmpty(),
                        title = currentNote.title,
                        isLoading = isRetrying,
                        modifier = Modifier.matchParentSize()
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (entryType == EntryType.LINK) PlatformBadge(platform = platform)
                else Text(entryType.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

                FilterChip(
                    selected = currentNote.reminderAt != null && currentNote.reminderAt > System.currentTimeMillis(),
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationManager.hasNotificationPermission()) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            showReminderDialog = true
                        }
                    },
                    leadingIcon = { Icon(Icons.Rounded.Alarm, null, modifier = Modifier.size(16.dp)) },
                    label = {
                        val active = currentNote.reminderAt?.takeIf { it > System.currentTimeMillis() }
                        Text(active?.let { DateTimeFormatter.formatTimestamp(it) } ?: "Remind me", style = MaterialTheme.typography.labelSmall)
                    },
                    shape = RoundedCornerShape(50)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Created ${DateTimeFormatter.formatTimestamp(currentNote.createdAt)} • Modified ${DateTimeFormatter.formatTimestamp(currentNote.updatedAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!currentNote.url.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = currentNote.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (SafeUrlGuard.needsWarning(currentNote.url)) unsafeUrlPending = currentNote.url
                            else openExternalUrl(context, currentNote.url) { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open")
                    }
                    OutlinedButton(
                        onClick = {
                            copyUrlToClipboard(context, currentNote.url)
                            scope.launch { snackbarHostState.showSnackbar("URL copied") }
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy")
                    }
                    OutlinedButton(
                        enabled = !isRetrying,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                        onClick = {
                            scope.launch {
                                isRetrying = true
                                try {
                                    val res = repository.retryMetadataFetch(currentNote)
                                    snackbarHostState.showSnackbar(
                                        if (res != null && (res.fetchedSuccessfully || res.thumbnailUrl != null)) "Thumbnail refreshed"
                                        else "Couldn't fetch preview"
                                    )
                                } finally { isRetrying = false }
                            }
                        }
                    ) {
                        if (isRetrying) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Rounded.Refresh, "Retry thumbnail", modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = titleDraft,
                onValueChange = { titleDraft = it },
                label = { Text("Title") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().focusRequester(titleFocusRequester)
            )

            // Interactive checklist builder
            if (entryType == EntryType.CHECKLIST || checklistItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text("Checklist", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    checklistItems.forEachIndexed { index, item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { scope.launch { repository.toggleChecklistItem(currentNote, item.id) } },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        if (item.isChecked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                        null,
                                        tint = if (item.isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = item.text,
                                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    enabled = index > 0,
                                    onClick = {
                                        val mutable = checklistItems.toMutableList()
                                        mutable.add(index - 1, mutable.removeAt(index))
                                        scope.launch { repository.updateChecklist(currentNote.id, mutable) }
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) { Icon(Icons.Rounded.ArrowUpward, "Move up", modifier = Modifier.size(16.dp)) }
                                IconButton(
                                    enabled = index < checklistItems.lastIndex,
                                    onClick = {
                                        val mutable = checklistItems.toMutableList()
                                        mutable.add(index + 1, mutable.removeAt(index))
                                        scope.launch { repository.updateChecklist(currentNote.id, mutable) }
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) { Icon(Icons.Rounded.ArrowDownward, "Move down", modifier = Modifier.size(16.dp)) }
                                IconButton(
                                    onClick = {
                                        scope.launch { repository.updateChecklist(currentNote.id, checklistItems.filterNot { it.id == item.id }) }
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) { Icon(Icons.Rounded.Close, "Remove", modifier = Modifier.size(16.dp)) }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newChecklistText,
                            onValueChange = { newChecklistText = it },
                            placeholder = { Text("Add checklist item...") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            enabled = newChecklistText.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                val updated = checklistItems + ChecklistItem(text = newChecklistText.trim())
                                newChecklistText = ""
                                scope.launch { repository.updateChecklist(currentNote.id, updated) }
                            }
                        ) { Icon(Icons.Rounded.Add, "Add item") }
                    }
                }
            }

            // NOTES SECTION (My Notes | AI Notes pill tabs for Links)
            Spacer(modifier = Modifier.height(16.dp))
            if (entryType == EntryType.LINK) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = activeNoteTab == 0,
                        onClick = { activeNoteTab = 0 },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.StickyNote2, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("My Notes", fontWeight = FontWeight.SemiBold) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                    FilterChip(
                        selected = activeNoteTab == 1,
                        onClick = { activeNoteTab = 1 },
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp)) },
                        label = {
                            Text(
                                text = if (aiNoteDraft.isNotBlank()) "AI Notes • Ready" else "AI Notes",
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            AnimatedContent(
                targetState = if (entryType == EntryType.LINK) activeNoteTab else 0,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "notesTabSwitch"
            ) { tab ->
                if (tab == 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            AssistChip(
                                onClick = {
                                    val stamp = DateTimeFormatter.formatTimestamp(System.currentTimeMillis())
                                    if (undoStack.size > 40) undoStack.removeAt(0)
                                    undoStack.add(noteDraft)
                                    noteDraft = if (noteDraft.isBlank()) "[$stamp] " else "$noteDraft\n[$stamp] "
                                },
                                leadingIcon = { Icon(Icons.Rounded.Schedule, null, modifier = Modifier.size(15.dp)) },
                                label = { Text("Insert Timestamp") },
                                shape = RoundedCornerShape(50),
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { updated ->
                                if (updated != noteDraft) {
                                    if (undoStack.size > 40) undoStack.removeAt(0)
                                    undoStack.add(noteDraft)
                                    redoStack.clear()
                                    noteDraft = updated
                                }
                            },
                            label = { Text("My Notes") },
                            placeholder = { Text("Write notes, [[Backlinks]], quotes, or ideas...") },
                            supportingText = { Text("$wordCount words • ${noteDraft.length} characters • Auto-saves") },
                            minLines = 5,
                            maxLines = 16,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                enabled = !isGeneratingAi,
                                shape = RoundedCornerShape(50),
                                onClick = ::generateAiNotesForCurrent
                            ) {
                                if (isGeneratingAi) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Generating...")
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (aiNoteDraft.isBlank()) "Generate AI Notes" else "Regenerate")
                                }
                            }
                            OutlinedButton(
                                enabled = aiNoteDraft.isNotBlank(),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                                onClick = {
                                    noteDraft = if (noteDraft.isBlank()) aiNoteDraft else "$noteDraft\n\n$aiNoteDraft"
                                    activeNoteTab = 0
                                    persistDraftsAsync(showToastBadge = true)
                                    scope.launch { snackbarHostState.showSnackbar("Copied to My Notes") }
                                }
                            ) {
                                Text("Copy to My Notes")
                            }
                            OutlinedButton(
                                enabled = aiNoteDraft.isNotBlank(),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                                onClick = {
                                    copyUrlToClipboard(context, aiNoteDraft)
                                    scope.launch { snackbarHostState.showSnackbar("AI notes copied") }
                                }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy")
                            }
                        }

                        val sourceBadge = when (aiSourceModeDraft) {
                            VideoNoteAiEngine.SOURCE_GEMINI_AI -> "Generated with Gemini Cloud AI • Editable"
                            VideoNoteAiEngine.SOURCE_SMART_LOCAL -> "Generated locally (Smart Notes) • Editable"
                            else -> "Tap Generate AI Notes for structured takeaways & timestamps"
                        }
                        OutlinedTextField(
                            value = aiNoteDraft,
                            onValueChange = { aiNoteDraft = it },
                            label = { Text("AI Video Notes (Editable)") },
                            placeholder = { Text("Structured overview, takeaways, timestamps & tags will appear here...") },
                            supportingText = { Text(sourceBadge) },
                            minLines = 6,
                            maxLines = 18,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = { persistDraftsAsync(showToastBadge = true) },
                enabled = hasChanges,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(if (hasChanges) Icons.Rounded.Save else Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (hasChanges) "Save Changes" else "All Changes Saved")
            }

            // Accent color picker
            Spacer(modifier = Modifier.height(16.dp))
            Text("Accent Color", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    val selected = currentNote.colorTagHex == null
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(if (selected) 2.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { scope.launch { repository.updateColorTag(currentNote.id, null) } },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Close, "None", modifier = Modifier.size(14.dp)) }
                }
                items(NOTE_COLOR_TAGS) { hex ->
                    val swatch = parseHexColor(hex)
                    val selected = currentNote.colorTagHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(if (selected) 2.5.dp else 0.dp, if (selected) Color.White else Color.Transparent, CircleShape)
                            .clickable { scope.launch { repository.updateColorTag(currentNote.id, hex) } }
                    )
                }
            }

            // Attachments
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Attachments (${attachments.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                OutlinedButton(
                    onClick = { attachFileLauncher.launch(arrayOf("*/*")) },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(Icons.Rounded.AttachFile, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Attach File")
                }
            }
            if (attachments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    attachments.forEach { meta ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            onClick = {
                                openPrivateAttachment(context, meta) { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            }
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(attachmentIcon(meta), null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(meta.displayName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(meta.mimeType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { scope.launch { repository.removeAttachment(currentNote, meta) } }) {
                                    Icon(Icons.Rounded.DeleteOutline, "Remove attachment", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            if (collections.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Text("Collection", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(collections, key = { it.id }) { col ->
                        val selected = currentNote.collectionId == col.id
                        val accent = parseHexColor(col.colorHex)
                        FilterChip(
                            selected = selected,
                            onClick = { scope.launch { repository.updateCollection(currentNote.id, if (selected) null else col.id) } },
                            leadingIcon = { Icon(collectionIcon(col.iconName), null, modifier = Modifier.size(15.dp)) },
                            label = { Text(col.name) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.22f),
                                selectedLabelColor = accent,
                                selectedLeadingIconColor = accent
                            )
                        )
                    }
                }
            }

            val backlinks = remember(currentNote, allVisible) { BacklinkGraphEngine.computeBacklinksFor(currentNote, allVisible) }
            if (backlinks.outgoing.isNotEmpty() || backlinks.incoming.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Text("Linked Notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(backlinks.outgoing + backlinks.incoming, key = { "bl_${it.id}" }) { linked ->
                        FilterChip(
                            selected = false,
                            onClick = { onOpenRelated(linked.id) },
                            label = { Text("[[${linked.title}]]", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
            }

            val relatedItems = remember(currentNote, allVisible) {
                if (allVisible.size > 1 && !currentNote.isHidden) InvertedIndexRecommender().findRelated(currentNote, allVisible, limit = 5)
                else emptyList()
            }
            if (relatedItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Text("Related Saves", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(relatedItems, key = { "rel_${it.id}" }) { rel ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            onClick = { onOpenRelated(rel.id) },
                            modifier = Modifier.width(180.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(Platform.fromKey(rel.platform).displayName, style = MaterialTheme.typography.labelSmall, color = Platform.fromKey(rel.platform).accentColor, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(rel.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(28.dp))
        }
    }

    if (showReminderDialog) {
        ReminderPickerDialog(
            currentReminderAt = currentNote.reminderAt,
            onDismiss = { showReminderDialog = false },
            onSelectReminder = { triggerAt ->
                showReminderDialog = false
                scope.launch {
                    repository.setReminder(currentNote.id, triggerAt)
                    snackbarHostState.showSnackbar(
                        if (triggerAt == null) "Reminder cleared"
                        else "Reminder set for ${DateTimeFormatter.formatTimestamp(triggerAt)}"
                    )
                }
            }
        )
    }

    unsafeUrlPending?.let { pending ->
        UnsafeUrlWarningDialog(
            url = pending,
            onConfirmOpen = {
                unsafeUrlPending = null
                openExternalUrl(context, pending) { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            },
            onDismiss = { unsafeUrlPending = null }
        )
    }
}
