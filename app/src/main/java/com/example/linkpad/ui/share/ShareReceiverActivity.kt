package com.example.linkpad.ui.share

import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.linkpad.LinkPadApplication
import com.example.linkpad.MainActivity
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.metadata.PlatformDetector
import com.example.linkpad.data.metadata.UrlExtractor
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.domain.dsa.InvertedIndexRecommender
import com.example.linkpad.domain.dsa.UrlCanonicalizerAndDedup
import com.example.linkpad.notification.LinkNotificationManager
import com.example.linkpad.ui.theme.LinkPadTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

class ShareReceiverActivity : ComponentActivity() {

    private var uiState by mutableStateOf(ShareUiState())
    private var userEditedTitle = false
    private var userPickedCollection = false
    private var pendingExplicitTileClipboardRead = false
    private var initializedContent = false
    private var metadataFinished = false
    private var sharedStreamUris: List<Uri> = emptyList()
    private var metadataFetchJob: kotlinx.coroutines.Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as LinkPadApplication
        handleIncomingIntent(intent)

        setContent {
            val appearanceConfig by app.appearancePreferences.configFlow.collectAsStateWithLifecycle(
                initialValue = com.example.linkpad.data.preferences.AppearanceConfig()
            )
            val collections by app.repository.observeCollections().collectAsStateWithLifecycle(initialValue = emptyList())

            LinkPadTheme(appearanceConfig = appearanceConfig) {
                if (initializedContent) {
                    ShareBottomSheet(
                        state = uiState,
                        collections = collections,
                        onTitleChange = { newTitle ->
                            userEditedTitle = true
                            uiState = uiState.copy(title = newTitle)
                        },
                        onNoteChange = { newNote ->
                            uiState = uiState.copy(note = newNote)
                        },
                        onSelectCollection = { colId ->
                            userPickedCollection = true
                            uiState = uiState.copy(selectedCollectionId = colId)
                        },
                        onToggleHidden = {
                            uiState = uiState.copy(isHidden = !uiState.isHidden)
                        },
                        onOpenExisting = { existing ->
                            openExistingInMain(existing)
                        },
                        onSave = {
                            saveAndFinish()
                        },
                        onDismiss = {
                            metadataFetchJob?.cancel()
                            finish()
                        }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        metadataFetchJob?.cancel()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        metadataFetchJob?.cancel()
        setIntent(intent)
        userEditedTitle = false
        userPickedCollection = false
        pendingExplicitTileClipboardRead = false
        initializedContent = false
        metadataFinished = false
        sharedStreamUris = emptyList()
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) {
            finish()
            return
        }
        Log.d(TAG, "Intent received: action=${intent.action}, type=${intent.type}, data=${intent.data}")

        val fromVaultShortcut = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            intent.getStringExtra(Intent.EXTRA_SHORTCUT_ID) == DirectShareShortcuts.SHORTCUT_SAVE_VAULT
        val preHideInVault = intent.getBooleanExtra(EXTRA_HIDE_IN_VAULT, false) || fromVaultShortcut

        // Clipboard reading happens ONLY when user explicitly tapped the Quick Settings Tile / Quick Capture button.
        val isExplicitClipboardAction = intent.action == ACTION_SAVE_CLIPBOARD ||
            intent.getBooleanExtra(EXTRA_READ_CLIPBOARD, false)

        if (isExplicitClipboardAction) {
            pendingExplicitTileClipboardRead = true
            uiState = ShareUiState(isHidden = preHideInVault, isFetchingMetadata = true)
            return
        }

        when (intent.action) {
            Intent.ACTION_SEND -> {
                val streamUri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                val sharedUrl = extractUrlInPriorityOrder(intent)
                Log.d(TAG, "Extracted URL=$sharedUrl, streamUri=$streamUri")
                when {
                    sharedUrl != null -> startWithUrl(sharedUrl, preHideInVault)
                    streamUri != null -> startWithFiles(listOf(streamUri), intent.getStringExtra(Intent.EXTRA_SUBJECT), preHideInVault)
                    else -> {
                        Toast.makeText(this, "No valid link or file found", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                }
            }

            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.filterNotNull().orEmpty()
                val sharedUrl = extractUrlInPriorityOrder(intent)
                Log.d(TAG, "SEND_MULTIPLE URL=$sharedUrl, fileCount=${uris.size}")
                when {
                    uris.isNotEmpty() -> startWithFiles(uris, intent.getStringExtra(Intent.EXTRA_SUBJECT), preHideInVault)
                    sharedUrl != null -> startWithUrl(sharedUrl, preHideInVault)
                    else -> {
                        Toast.makeText(this, "No valid items found to share", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                }
            }

            else -> {
                Toast.makeText(this, "Unsupported share action", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Explicit user-triggered Quick Settings Tile / Quick Capture Bar action only
        if (hasFocus && pendingExplicitTileClipboardRead && !initializedContent) {
            pendingExplicitTileClipboardRead = false
            val clipboard = getSystemService<ClipboardManager>()
            val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
            val extracted = UrlExtractor.extractFirstUrl(clipText)
                ?: clipText?.let { UrlExtractor.normalizeUserInput(it) }
            Log.d(TAG, "Explicit tile clipboard extraction URL=$extracted")

            if (extracted == null) {
                Toast.makeText(this, "No URL found in clipboard", Toast.LENGTH_SHORT).show()
                finish()
                return
            }
            startWithUrl(extracted, uiState.isHidden)
        }
    }

    /**
     * Priority order:
     * 1. Intent.EXTRA_TEXT
     * 2. intent.clipData?.getItemAt(0)?.coerceToText(this)
     * 3. Intent.EXTRA_SUBJECT
     * 4. intent.data
     */
    private fun extractUrlInPriorityOrder(intent: Intent): String? {
        val extraText = intent.getStringExtra(Intent.EXTRA_TEXT)
        UrlExtractor.extractFirstUrl(extraText)?.let { return it }

        val textList = intent.getStringArrayListExtra(Intent.EXTRA_TEXT)?.joinToString("\n")
        UrlExtractor.extractFirstUrl(textList)?.let { return it }

        val clipText = runCatching {
            if (intent.clipData != null && intent.clipData!!.itemCount > 0) {
                intent.clipData!!.getItemAt(0)?.coerceToText(this)?.toString()
            } else null
        }.getOrNull()
        UrlExtractor.extractFirstUrl(clipText)?.let { return it }

        val extraSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        UrlExtractor.extractFirstUrl(extraSubject)?.let { return it }

        val dataUri = intent.data?.toString()
        UrlExtractor.extractFirstUrl(dataUri)?.let { return it }

        return null
    }

    private fun startWithFiles(uris: List<Uri>, subject: String?, hideInVault: Boolean) {
        sharedStreamUris = uris
        initializedContent = true
        metadataFinished = true
        val initialTitle = subject?.takeIf { it.isNotBlank() }
            ?: if (uris.size > 1) "${uris.size} Shared Files" else "Shared File"

        uiState = ShareUiState(
            entryType = EntryType.FILE,
            sharedFileCount = uris.size,
            url = "",
            title = initialTitle,
            note = "",
            thumbnailUrl = null,
            platform = PlatformDetector.detect(""),
            isHidden = hideInVault,
            createdAt = System.currentTimeMillis(),
            isFetchingMetadata = false
        )
    }

    private fun startWithUrl(extractedUrl: String, hideInVault: Boolean) {
        initializedContent = true
        metadataFinished = false
        val detectedPlatform = PlatformDetector.detect(extractedUrl)
        val initialTitle = PlatformDetector.fallbackTitle(extractedUrl, detectedPlatform)
        val createdAt = System.currentTimeMillis()

        uiState = ShareUiState(
            entryType = EntryType.LINK,
            url = extractedUrl,
            title = initialTitle,
            note = "",
            thumbnailUrl = null,
            platform = detectedPlatform,
            selectedCollectionId = null,
            suggestedCollectionId = null,
            duplicateMatch = null,
            isHidden = hideInVault,
            createdAt = createdAt,
            isFetchingMetadata = true
        )

        val app = application as LinkPadApplication
        metadataFetchJob?.cancel()
        metadataFetchJob = lifecycleScope.launch {
            val existingItems = app.repository.observeVisibleNotes().first()
            val collections = app.repository.observeCollections().first()
            val dupIndex = UrlCanonicalizerAndDedup.DuplicateIndex(existingItems)
            val duplicate = dupIndex.findDuplicate(extractedUrl)

            val metadata = app.repository.fetchMetadata(extractedUrl)
            val recommender = InvertedIndexRecommender()
            val suggested = recommender.suggestCollection(
                url = extractedUrl,
                title = metadata.title,
                note = uiState.note,
                platform = metadata.platform.storageKey,
                collections = collections,
                existingItems = existingItems
            )

            metadataFinished = true
            uiState = uiState.copy(
                title = if (userEditedTitle) uiState.title else metadata.title,
                thumbnailUrl = metadata.thumbnailUrl,
                platform = metadata.platform,
                duplicateMatch = duplicate,
                suggestedCollectionId = suggested?.id,
                selectedCollectionId = if (userPickedCollection) uiState.selectedCollectionId else suggested?.id,
                isFetchingMetadata = false
            )
        }
    }

    private fun openExistingInMain(existing: LinkNoteEntity) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(LinkNotificationManager.EXTRA_NOTE_ID, existing.id)
        }
        startActivity(openIntent)
        finish()
    }

    /**
     * Guaranteed non-blocking save: writes immediately to Room on Dispatchers.IO BEFORE calling finish(),
     * and delegates any unfinished metadata/thumbnail download to applicationScope so finish() never cancels it.
     */
    private fun saveAndFinish() {
        if (uiState.isSaving || uiState.savedSuccess) return
        uiState = uiState.copy(isSaving = true)
        val app = application as LinkPadApplication
        val current = uiState
        val needsBackgroundEnrich = current.entryType == EntryType.LINK && !metadataFinished
        val preserveTitle = userEditedTitle

        lifecycleScope.launch {
            val settings = withContext(Dispatchers.IO) { app.vaultPreferences.currentSettings() }
            val savedId = withContext(Dispatchers.IO) {
                if (current.entryType == EntryType.FILE && sharedStreamUris.isNotEmpty()) {
                    val imported = sharedStreamUris.mapNotNull { uri ->
                        app.repository.fileStore.importFromUri(uri, isHidden = current.isHidden)
                    }
                    if (imported.isEmpty()) return@withContext -1L
                    app.repository.saveNote(
                        url = null,
                        title = current.title.ifBlank { imported.first().displayName },
                        note = current.note,
                        thumbnailUrl = null,
                        platform = "WEB",
                        entryType = EntryType.FILE,
                        collectionId = current.selectedCollectionId,
                        attachments = imported,
                        isHidden = current.isHidden,
                        createdAt = current.createdAt
                    )
                } else {
                    app.repository.saveNote(
                        url = current.url,
                        title = current.title.ifBlank {
                            PlatformDetector.fallbackTitle(current.url, current.platform)
                        },
                        note = current.note,
                        thumbnailUrl = current.thumbnailUrl,
                        platform = current.platform.storageKey,
                        entryType = EntryType.LINK,
                        collectionId = current.selectedCollectionId,
                        isHidden = current.isHidden,
                        createdAt = current.createdAt
                    )
                }
            }

            if (savedId <= 0L) {
                Toast.makeText(this@ShareReceiverActivity, "Couldn't read shared file", Toast.LENGTH_SHORT).show()
                uiState = uiState.copy(isSaving = false)
                return@launch
            }

            Log.d(TAG, "DB row saved immediately: id=$savedId, hidden=${current.isHidden}, needsEnrich=$needsBackgroundEnrich")

            // Offload sound + background enrichment + rich notification to applicationScope (survives finish())
            app.applicationScope.launch {
                if (current.isHidden) {
                    app.saveSoundPlayer.playVaultAction(settings.soundPreset)
                } else {
                    app.saveSoundPlayer.play(settings.soundPreset)
                }
                val finalEntity = if (needsBackgroundEnrich) {
                    app.repository.enrichSavedLinkInBackground(
                        id = savedId,
                        url = current.url,
                        isHidden = current.isHidden,
                        preserveUserTitle = preserveTitle
                    )
                } else {
                    app.repository.getNoteById(savedId)
                }
                finalEntity?.let { entity ->
                    app.notificationManager.showSavedNotification(entity, settings.hideContentOnLockscreen)
                }
            }

            Toast.makeText(
                this@ShareReceiverActivity,
                if (current.isHidden) "Saved to Hidden Vault" else "Saved to LinkPad",
                Toast.LENGTH_SHORT
            ).show()
            uiState = uiState.copy(isSaving = false, savedSuccess = true)
            delay(420.milliseconds)
            finish()
        }
    }

    companion object {
        private const val TAG = "LinkPadShare"
        const val ACTION_SAVE_CLIPBOARD = "com.example.linkpad.ACTION_SAVE_CLIPBOARD"
        const val EXTRA_HIDE_IN_VAULT = "extra_hide_in_vault"
        const val EXTRA_READ_CLIPBOARD = "extra_read_clipboard"
    }
}
