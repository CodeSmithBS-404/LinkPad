package com.example.linkpad.ui.share

import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.linkpad.LinkPadApplication
import com.example.linkpad.data.metadata.PlatformDetector
import com.example.linkpad.data.metadata.UrlExtractor
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.data.preferences.AppSettings
import com.example.linkpad.ui.theme.LinkPadTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class ShareReceiverActivity : ComponentActivity() {

    private var uiState by mutableStateOf(ShareUiState())
    private var userEditedTitle = false
    private var pendingClipboardRead = false
    private var initializedUrl = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as LinkPadApplication
        val fromVaultShortcut = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            intent?.getStringExtra(Intent.EXTRA_SHORTCUT_ID) == DirectShareShortcuts.SHORTCUT_SAVE_VAULT
        val preHideInVault = intent?.getBooleanExtra(EXTRA_HIDE_IN_VAULT, false) == true || fromVaultShortcut

        val isClipboardMode = intent?.action == ACTION_SAVE_CLIPBOARD ||
            intent?.getBooleanExtra(EXTRA_READ_CLIPBOARD, false) == true

        if (isClipboardMode) {
            pendingClipboardRead = true
            uiState = ShareUiState(
                isHidden = preHideInVault,
                isFetchingMetadata = true
            )
        } else {
            val extractedUrl = extractUrlFromIntent(intent)
            if (extractedUrl == null) {
                Toast.makeText(this, "No valid link found to save", Toast.LENGTH_SHORT).show()
                finish()
                return
            }
            startWithUrl(extractedUrl, preHideInVault)
        }

        setContent {
            val settings by app.vaultPreferences.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
            val collections by app.repository.observeCollections().collectAsStateWithLifecycle(initialValue = emptyList())

            LinkPadTheme(dynamicColor = settings.dynamicColorEnabled) {
                if (initializedUrl) {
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
                            uiState = uiState.copy(selectedCollectionId = colId)
                        },
                        onToggleHidden = {
                            uiState = uiState.copy(isHidden = !uiState.isHidden)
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

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && pendingClipboardRead && !initializedUrl) {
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

    private fun startWithUrl(extractedUrl: String, hideInVault: Boolean) {
        initializedUrl = true
        val detectedPlatform = PlatformDetector.detect(extractedUrl)
        val initialTitle = PlatformDetector.fallbackTitle(extractedUrl, detectedPlatform)
        val createdAt = System.currentTimeMillis()

        uiState = ShareUiState(
            url = extractedUrl,
            title = initialTitle,
            note = "",
            thumbnailUrl = null,
            platform = detectedPlatform,
            selectedCollectionId = null,
            isHidden = hideInVault,
            createdAt = createdAt,
            isFetchingMetadata = true,
            isSaving = false,
            savedSuccess = false
        )

        val repository = (application as LinkPadApplication).repository
        lifecycleScope.launch {
            val metadata = repository.fetchMetadata(extractedUrl)
            uiState = uiState.copy(
                title = if (userEditedTitle) uiState.title else metadata.title,
                thumbnailUrl = metadata.thumbnailUrl,
                platform = metadata.platform,
                isFetchingMetadata = false
            )
        }
    }

    private fun extractUrlFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        if (intent.action != Intent.ACTION_SEND) return null
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        val subjectText = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        return UrlExtractor.extractFirstUrl(sharedText)
            ?: UrlExtractor.extractFirstUrl(subjectText)
    }

    private fun saveAndFinish() {
        if (uiState.isSaving || uiState.savedSuccess) return
        uiState = uiState.copy(isSaving = true)
        val app = application as LinkPadApplication
        val current = uiState

        lifecycleScope.launch {
            val settings = app.vaultPreferences.currentSettings()
            val savedId = app.repository.saveNote(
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
