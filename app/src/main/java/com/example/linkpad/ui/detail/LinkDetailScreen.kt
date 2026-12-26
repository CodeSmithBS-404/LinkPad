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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Alarm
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.linkpad.data.LinkNoteRepository
import com.example.linkpad.data.metadata.Platform
import com.example.linkpad.ui.components.LinkThumbnail
import com.example.linkpad.ui.components.PlatformBadge
import com.example.linkpad.ui.components.ReminderPickerDialog
import com.example.linkpad.ui.components.collectionIcon
import com.example.linkpad.ui.components.parseHexColor
import com.example.linkpad.ui.main.copyUrlToClipboard
import com.example.linkpad.ui.main.openExternalUrl
import com.example.linkpad.ui.settings.findFragmentActivity
import com.example.linkpad.ui.theme.VaultAccent
import com.example.linkpad.util.DateTimeFormatter
import com.example.linkpad.worker.NotificationHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun LinkDetailScreen(
    noteId: Long,
    repository: LinkNoteRepository,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onBack: () -> Unit
) {
    val note by repository.observeNoteById(noteId).collectAsStateWithLifecycle(initialValue = null)
    val collections by repository.observeCollections().collectAsStateWithLifecycle(initialValue = emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var titleDraft by remember(noteId) { mutableStateOf("") }
    var noteDraft by remember(noteId) { mutableStateOf("") }
    var draftsInitialized by remember(noteId) { mutableStateOf(false) }
    var isRetrying by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showReminderDialog = true
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Enable notifications to receive reminders")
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
                    title = { Text("Link Detail") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        return
    }

    val platform = remember(currentNote.platform) { Platform.fromKey(currentNote.platform) }
    val hasChanges = titleDraft != currentNote.title || noteDraft != currentNote.note
    val hostActivity = remember(context) { context.findFragmentActivity() }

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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = if (currentNote.isHidden) "Vault Link" else "Link Note",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                actions = {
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
                                repository.deleteNote(currentNote, deleteFile = true)
                                onBack()
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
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
                    url = currentNote.url,
                    title = currentNote.title,
                    isLoading = isRetrying,
                    modifier = Modifier.matchParentSize()
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlatformBadge(platform = platform)
                FilterChip(
                    selected = currentNote.reminderAt != null && currentNote.reminderAt > System.currentTimeMillis(),
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !NotificationHelper.hasNotificationPermission(context)
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            showReminderDialog = true
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        val active = currentNote.reminderAt?.takeIf { it > System.currentTimeMillis() }
                        Text(
                            text = active?.let { DateTimeFormatter.formatTimestamp(it) } ?: "Remind me",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    shape = RoundedCornerShape(50)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Saved ${DateTimeFormatter.formatTimestamp(currentNote.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (currentNote.updatedAt > currentNote.createdAt + 2_000L) {
                Text(
                    text = "Updated ${DateTimeFormatter.formatTimestamp(currentNote.updatedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = currentNote.url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Primary action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        openExternalUrl(context, currentNote.url) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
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
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy")
                }
                OutlinedButton(
                    onClick = {
                        if (isRetrying) return@OutlinedButton
                        scope.launch {
                            isRetrying = true
                            try {
                                val res = repository.retryMetadataFetch(currentNote)
                                snackbarHostState.showSnackbar(
                                    if (res.fetchedSuccessfully || res.thumbnailUrl != null) {
                                        "Thumbnail refreshed"
                                    } else {
                                        "Couldn't fetch preview"
                                    }
                                )
                            } finally {
                                isRetrying = false
                            }
                        }
                    },
                    enabled = !isRetrying,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isRetrying) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Retry thumbnail",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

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

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it },
                label = { Text("Notepad") },
                placeholder = { Text("Write notes, timestamps, quotes, or reminders...") },
                minLines = 5,
                maxLines = 12,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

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
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (hasChanges) "Save Changes" else "All Changes Saved")
            }

            if (collections.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Collection",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 8.dp)
                ) {
                    items(collections, key = { it.id }) { col ->
                        val selected = currentNote.collectionId == col.id
                        val accent = parseHexColor(col.colorHex)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                scope.launch {
                                    repository.updateCollection(
                                        currentNote.id,
                                        if (selected) null else col.id
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = collectionIcon(col.iconName),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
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
