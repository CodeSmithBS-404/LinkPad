package com.example.linkpad.ui.detail

import android.Manifest
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.linkpad.data.LinkNoteRepository
import com.example.linkpad.data.metadata.Platform
import com.example.linkpad.data.model.ChecklistItem
import com.example.linkpad.data.model.EntryJsonCodec
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.data.model.NOTE_COLOR_TAGS
import com.example.linkpad.domain.dsa.BacklinkGraphEngine
import com.example.linkpad.domain.dsa.InvertedIndexRecommender
import com.example.linkpad.notification.LinkNotificationManager
import com.example.linkpad.ui.components.LinkThumbnail
import com.example.linkpad.ui.components.PlatformBadge
import com.example.linkpad.ui.components.ReminderPickerDialog
import com.example.linkpad.ui.components.attachmentIcon
import com.example.linkpad.ui.components.collectionIcon
import com.example.linkpad.ui.components.openPrivateAttachment
import com.example.linkpad.ui.components.parseHexColor
import com.example.linkpad.ui.main.copyUrlToClipboard
import com.example.linkpad.ui.main.openExternalUrl
import com.example.linkpad.ui.settings.findFragmentActivity
import com.example.linkpad.ui.theme.VaultAccent
import com.example.linkpad.util.DateTimeFormatter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun LinkDetailScreen(
    noteId: Long,
    repository: LinkNoteRepository,
    notificationManager: LinkNotificationManager,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onOpenRelated: (Long) -> Unit = {},
    onBack: () -> Unit
) {
    val note by repository.observeNoteById(noteId).collectAsStateWithLifecycle(initialValue = null)
    val allVisible by repository.observeVisibleNotes().collectAsStateWithLifecycle(initialValue = emptyList())
    val collections by repository.observeCollections().collectAsStateWithLifecycle(initialValue = emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var titleDraft by remember(noteId) { mutableStateOf("") }
    var noteDraft by remember(noteId) { mutableStateOf("") }
    val undoStack = remember(noteId) { mutableStateListOf<String>() }
    val redoStack = remember(noteId) { mutableStateListOf<String>() }
    var newChecklistText by remember { mutableStateOf("") }
    var draftsInitialized by remember(noteId) { mutableStateOf(false) }
    var isRetrying by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showReminderDialog = true
        else scope.launch { snackbarHostState.showSnackbar("Enable notifications to receive reminders") }
    }

    val attachFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val current = note ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val meta = repository.fileStore.importFromUri(uri, isHidden = current.isHidden)
                if (meta != null) {
                    repository.addAttachment(current, meta)
                    snackbarHostState.showSnackbar("Attached ${meta.displayName}")
                } else {
                    snackbarHostState.showSnackbar("Couldn't attach file")
                }
            }
        }
    }

    LaunchedEffect(note?.id) {
        val current = note
        if (current != null && !draftsInitialized) {
            titleDraft = current.title
            noteDraft = current.note
            draftsInitialized = true
        }
    }

    val currentNote = note
    if (currentNote == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Detail") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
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
    val hasChanges = titleDraft != currentNote.title || noteDraft != currentNote.note
    val hostActivity = remember(context) { context.findFragmentActivity() }

    val wordCount = remember(noteDraft) {
        noteDraft.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    }

    DisposableEffect(hostActivity, currentNote.isHidden) {
        if (currentNote.isHidden) {
            hostActivity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (currentNote.isHidden) {
                hostActivity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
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
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = if (currentNote.isHidden) "Vault ${entryType.label}" else entryType.label,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                actions = {
                    IconButton(
                        enabled = undoStack.isNotEmpty(),
                        onClick = {
                            val previous = undoStack.removeAt(undoStack.lastIndex)
                            redoStack.add(noteDraft)
                            noteDraft = previous
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                    }
                    IconButton(
                        enabled = redoStack.isNotEmpty(),
                        onClick = {
                            val next = redoStack.removeAt(redoStack.lastIndex)
                            undoStack.add(noteDraft)
                            noteDraft = next
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                val nextHidden = !currentNote.isHidden
                                repository.setHidden(currentNote, nextHidden)
                                snackbarHostState.showSnackbar(
                                    if (nextHidden) "Moved to Hidden Vault" else "Moved back to Main"
                                )
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (currentNote.isHidden) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = if (currentNote.isHidden) "Unhide" else "Move to Vault",
                            tint = VaultAccent
                        )
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                repository.moveToTrash(currentNote)
                                onBack()
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Move to Trash",
                            tint = MaterialTheme.colorScheme.error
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
                val sharedThumbModifier = with(sharedTransitionScope) {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(20.dp))
                        .sharedElement(
                            sharedContentState = rememberSharedContentState(key = "thumb_${currentNote.id}"),
                            animatedVisibilityScope = animatedVisibilityScope,
                            boundsTransform = { _, _ ->
                                spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            }
                        )
                }

                Box(modifier = sharedThumbModifier) {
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
                if (entryType == EntryType.LINK) {
                    PlatformBadge(platform = platform)
                } else {
                    Text(
                        text = entryType.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                FilterChip(
                    selected = currentNote.reminderAt != null && currentNote.reminderAt > System.currentTimeMillis(),
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !notificationManager.hasNotificationPermission()
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            showReminderDialog = true
                        }
                    },
                    leadingIcon = { Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(16.dp)) },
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
                            openExternalUrl(context, currentNote.url) { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open")
                    }
                    OutlinedButton(
                        onClick = {
                            copyUrlToClipboard(context, currentNote.url)
                            scope.launch { snackbarHostState.showSnackbar("URL copied") }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy")
                    }
                    OutlinedButton(
                        enabled = !isRetrying,
                        shape = RoundedCornerShape(14.dp),
                        onClick = {
                            scope.launch {
                                isRetrying = true
                                try {
                                    val res = repository.retryMetadataFetch(currentNote)
                                    snackbarHostState.showSnackbar(
                                        if (res != null && (res.fetchedSuccessfully || res.thumbnailUrl != null)) "Thumbnail refreshed"
                                        else "Couldn't fetch preview"
                                    )
                                } finally {
                                    isRetrying = false
                                }
                            }
                        }
                    ) {
                        if (isRetrying) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Rounded.Refresh, contentDescription = "Retry thumbnail", modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val titleModifier = with(sharedTransitionScope) {
                Modifier
                    .fillMaxWidth()
                    .sharedBounds(
                        sharedContentState = rememberSharedContentState(key = "title_${currentNote.id}"),
                        animatedVisibilityScope = animatedVisibilityScope
                    )
            }

            OutlinedTextField(
                value = titleDraft,
                onValueChange = { titleDraft = it },
                label = { Text("Title") },
                shape = RoundedCornerShape(14.dp),
                modifier = titleModifier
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
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        scope.launch { repository.toggleChecklistItem(currentNote, item.id) }
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (item.isChecked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                        contentDescription = "Toggle",
                                        tint = if (item.isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    enabled = index > 0,
                                    onClick = {
                                        val mutable = checklistItems.toMutableList()
                                        val moved = mutable.removeAt(index)
                                        mutable.add(index - 1, moved)
                                        scope.launch { repository.updateChecklist(currentNote.id, mutable) }
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    enabled = index < checklistItems.lastIndex,
                                    onClick = {
                                        val mutable = checklistItems.toMutableList()
                                        val moved = mutable.removeAt(index)
                                        mutable.add(index + 1, moved)
                                        scope.launch { repository.updateChecklist(currentNote.id, mutable) }
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        val updated = checklistItems.filterNot { it.id == item.id }
                                        scope.launch { repository.updateChecklist(currentNote.id, updated) }
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add item")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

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
                label = { Text("Notepad") },
                placeholder = { Text("Write notes, quotes, ideas, or reminders...") },
                supportingText = { Text("$wordCount words • ${noteDraft.length} characters") },
                minLines = 5,
                maxLines = 14,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = {
                    scope.launch {
                        repository.updateTitleAndNote(currentNote.id, titleDraft, noteDraft)
                        snackbarHostState.showSnackbar("Saved changes")
                    }
                },
                enabled = hasChanges,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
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
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable {
                                scope.launch { repository.updateColorTag(currentNote.id, null) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "None", modifier = Modifier.size(14.dp))
                    }
                }
                items(NOTE_COLOR_TAGS) { hex ->
                    val swatch = parseHexColor(hex)
                    val selected = currentNote.colorTagHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (selected) 3.dp else 0.dp,
                                color = if (selected) Color.White else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable {
                                scope.launch { repository.updateColorTag(currentNote.id, hex) }
                            }
                    )
                }
            }

            // Attachments section
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Attachments (${attachments.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                OutlinedButton(
                    onClick = { attachFileLauncher.launch(arrayOf("*/*")) },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Attach Image/File")
                }
            }
            if (attachments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    attachments.forEach { meta ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            onClick = {
                                openPrivateAttachment(context, meta) { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = attachmentIcon(meta),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(meta.displayName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(meta.mimeType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch { repository.removeAttachment(currentNote, meta) }
                                    }
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove attachment", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            // Collections
            if (collections.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Text("Collection", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 8.dp)) {
                    items(collections, key = { it.id }) { col ->
                        val selected = currentNote.collectionId == col.id
                        val accent = parseHexColor(col.colorHex)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                scope.launch {
                                    repository.updateCollection(currentNote.id, if (selected) null else col.id)
                                }
                            },
                            leadingIcon = { Icon(collectionIcon(col.iconName), contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text(col.name) },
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

            // Bidirectional Backlinks ([[Title]] wiki-links)
            val backlinks = remember(currentNote, allVisible) {
                BacklinkGraphEngine.computeBacklinksFor(currentNote, allVisible)
            }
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

            // Related Saves strip powered by InvertedIndexRecommender
            val relatedItems = remember(currentNote, allVisible) {
                if (allVisible.size > 1 && !currentNote.isHidden) {
                    InvertedIndexRecommender().findRelated(currentNote, allVisible, limit = 5)
                } else {
                    emptyList()
                }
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
                            onClick = { onOpenRelated(rel.id) },
                            modifier = Modifier.width(180.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = Platform.fromKey(rel.platform).displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Platform.fromKey(rel.platform).accentColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = rel.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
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
}
