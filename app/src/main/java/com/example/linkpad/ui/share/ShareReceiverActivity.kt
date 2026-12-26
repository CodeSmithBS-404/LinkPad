package com.example.linkpad.ui.share

import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
import com.example.linkpad.data.preferences.AppSettings
import com.example.linkpad.domain.dsa.InvertedIndexRecommender
import com.example.linkpad.domain.dsa.UrlCanonicalizerAndDedup
import com.example.linkpad.notification.LinkNotificationManager
import com.example.linkpad.ui.theme.LinkPadTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class ShareReceiverActivity : ComponentActivity() {

    private var uiState by mutableStateOf(ShareUiState())
    private var userEditedTitle = false
    private var userPickedCollection = false
    private var pendingClipboardRead = false
    private var initializedContent = false
    private var sharedStreamUris: List<Uri> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as LinkPadApplication
        handleIncomingIntent(intent)

        setContent {
            val settings by app.vaultPreferences.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
            val collections by app.repository.observeCollections().collectAsStateWithLifecycle(initialValue = emptyList())

            LinkPadTheme(dynamicColor = settings.dynamicColorEnabled) {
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
                            finish()
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        userEditedTitle = false
        userPickedCollection = false
        pendingClipboardRead = false
        initializedContent = false
        sharedStreamUris = emptyList()
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) {
            finish()
            return
        }

        val fromVaultShortcut = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            intent.getStringExtra(Intent.EXTRA_SHORTCUT_ID) == DirectShareShortcuts.SHORTCUT_SAVE_VAULT
        val preHideInVault = intent.getBooleanExtra(EXTRA_HIDE_IN_VAULT, false) || fromVaultShortcut

        val isClipboardMode = intent.action == ACTION_SAVE_CLIPBOARD ||
            intent.getBooleanExtra(EXTRA_READ_CLIPBOARD, false)

        if (isClipboardMode) {
            pendingClipboardRead = true
            uiState = ShareUiState(isHidden = preHideInVault, isFetchingMetadata = true)
            return
        }

        when (intent.action) {
            Intent.ACTION_SEND -> {
                val streamUri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                val sharedUrl = extractUrlFromTextExtras(intent)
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
                val sharedUrl = extractUrlFromTextExtras(intent)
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
        if (hasFocus && pendingClipboardRead && !initializedContent) {
            pendingClipboardRead = false
            val clipboard = getSystemService<ClipboardManager>()
            val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
            val extracted = UrlExtractor.extractFirstUrl(clipText)
                ?: clipText?.let { UrlExtractor.normalizeUserInput(it) }

            if (extracted == null) {
                Toast.makeText(this, "No URL found in clipboard", Toast.LENGTH_SHORT).show()
                finish()
                return
            }
            startWithUrl(extracted, uiState.isHidden)
        }
    }

    private fun startWithFiles(uris: List<Uri>, subject: String?, hideInVault: Boolean) {
        sharedStreamUris = uris
        initializedContent = true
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
        lifecycleScope.launch {
            // Check O(1) duplicate + smart collection suggestion in parallel with metadata fetch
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

    private fun extractUrlFromTextExtras(intent: Intent): String? {
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        val subjectText = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        val textList = intent.getStringArrayListExtra(Intent.EXTRA_TEXT)?.joinToString(" ")
        return UrlExtractor.extractFirstUrl(sharedText)
            ?: UrlExtractor.extractFirstUrl(subjectText)
            ?: UrlExtractor.extractFirstUrl(textList)
    }

    private fun openExistingInMain(existing: LinkNoteEntity) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(LinkNotificationManager.EXTRA_NOTE_ID, existing.id)
        }
        startActivity(openIntent)
        finish()
    }

    private fun saveAndFinish() {
        if (uiState.isSaving || uiState.savedSuccess) return
        uiState = uiState.copy(isSaving = true)
        val app = application as LinkPadApplication
        val current = uiState

        lifecycleScope.launch {
            val settings = app.vaultPreferences.currentSettings()
            val savedId = if (current.entryType == EntryType.FILE && sharedStreamUris.isNotEmpty()) {
                val imported = sharedStreamUris.mapNotNull { uri ->
                    app.repository.fileStore.importFromUri(uri, isHidden = current.isHidden)
                }
                if (imported.isEmpty()) {
                    Toast.makeText(this@ShareReceiverActivity, "Couldn't read shared file", Toast.LENGTH_SHORT).show()
                    uiState = uiState.copy(isSaving = false)
                    return@launch
                }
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

            if (current.isHidden) {
                app.saveSoundPlayer.playVaultAction(settings.soundPreset)
            } else {
                app.saveSoundPlayer.play(settings.soundPreset)
            }
            app.repository.getNoteById(savedId)?.let { entity ->
                app.notificationManager.showSavedNotification(entity, settings.hideContentOnLockscreen)
            }
            uiState = uiState.copy(isSaving = false, savedSuccess = true)
            delay(650.milliseconds)
            finish()
        }
    }

    companion object {
        const val ACTION_SAVE_CLIPBOARD = "com.example.linkpad.ACTION_SAVE_CLIPBOARD"
        const val EXTRA_HIDE_IN_VAULT = "extra_hide_in_vault"
        const val EXTRA_READ_CLIPBOARD = "extra_read_clipboard"
    }
}
