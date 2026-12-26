package com.example.linkpad.ui.share

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.example.linkpad.LinkPadApplication
import com.example.linkpad.data.metadata.PlatformDetector
import com.example.linkpad.data.metadata.UrlExtractor
import com.example.linkpad.ui.theme.LinkPadTheme
import kotlinx.coroutines.launch

class ShareReceiverActivity : ComponentActivity() {

    private var uiState by mutableStateOf(ShareUiState())
    private var userEditedTitle = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val extractedUrl = extractUrlFromIntent(intent)
        if (extractedUrl == null) {
            Toast.makeText(this, "No valid link found to save", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val detectedPlatform = PlatformDetector.detect(extractedUrl)
        val initialTitle = PlatformDetector.fallbackTitle(extractedUrl, detectedPlatform)
        val createdAt = System.currentTimeMillis()

        uiState = ShareUiState(
            url = extractedUrl,
            title = initialTitle,
            note = "",
            thumbnailUrl = null,
            platform = detectedPlatform,
            createdAt = createdAt,
            isFetchingMetadata = true,
            isSaving = false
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

        setContent {
            LinkPadTheme {
                ShareBottomSheet(
                    state = uiState,
                    onTitleChange = { newTitle ->
                        userEditedTitle = true
                        uiState = uiState.copy(title = newTitle)
                    },
                    onNoteChange = { newNote ->
                        uiState = uiState.copy(note = newNote)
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

    private fun extractUrlFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        if (intent.action != Intent.ACTION_SEND) return null
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        val subjectText = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        return UrlExtractor.extractFirstUrl(sharedText)
            ?: UrlExtractor.extractFirstUrl(subjectText)
    }

    private fun saveAndFinish() {
        if (uiState.isSaving) return
        uiState = uiState.copy(isSaving = true)
        val repository = (application as LinkPadApplication).repository
        val current = uiState

        lifecycleScope.launch {
            repository.saveNote(
                url = current.url,
                title = current.title.ifBlank {
                    PlatformDetector.fallbackTitle(current.url, current.platform)
                },
                note = current.note,
                thumbnailUrl = current.thumbnailUrl,
                platform = current.platform.storageKey,
                createdAt = current.createdAt
            )
            Toast.makeText(
                this@ShareReceiverActivity,
                "Saved to LinkPad",
                Toast.LENGTH_SHORT
            ).show()
            finish()
        }
    }
}
