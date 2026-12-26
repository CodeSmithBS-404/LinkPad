package com.example.linkpad.ui.main

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.linkpad.audio.SaveSoundPlayer
import com.example.linkpad.data.LinkNoteRepository
import com.example.linkpad.data.local.CollectionEntity
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.model.ChecklistItem
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.data.model.FeedFilter
import com.example.linkpad.data.model.SortMode
import com.example.linkpad.data.preferences.AppSettings
import com.example.linkpad.data.preferences.VaultPreferences
import com.example.linkpad.domain.NaturalSortComparator
import com.example.linkpad.notification.LinkNotificationManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val notes: List<LinkNoteEntity> = emptyList(),
    val collections: List<CollectionEntity> = emptyList(),
    val totalCount: Int = 0,
    val trashedCount: Int = 0,
    val searchQuery: String = "",
    val selectedFilter: FeedFilter = FeedFilter.ALL,
    val selectedCollectionId: Long? = null,
    val sortMode: SortMode = SortMode.NEWEST_FIRST,
    val isGridMode: Boolean = false,
    val stealthModeEnabled: Boolean = false,
    val retryingIds: Set<Long> = emptySet(),
    val selectedIds: Set<Long> = emptySet(),
    val isAddingLink: Boolean = false
) {
    val inSelectionMode: Boolean get() = selectedIds.isNotEmpty()
}

sealed interface MainUiEvent {
    data class ShowMessage(val message: String) : MainUiEvent
    data class NoteTrashed(val entity: LinkNoteEntity) : MainUiEvent
    data class NoteMovedToVault(val entity: LinkNoteEntity) : MainUiEvent
    data class OpenCreatedNote(val noteId: Long) : MainUiEvent
    data object CloseAddDialog : MainUiEvent
}

class MainViewModel(
    private val repository: LinkNoteRepository,
    private val preferences: VaultPreferences,
    private val soundPlayer: SaveSoundPlayer,
    private val notificationManager: LinkNotificationManager
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(FeedFilter.ALL)
    private val selectedCollectionId = MutableStateFlow<Long?>(null)
    private val retryingIds = MutableStateFlow<Set<Long>>(emptySet())
    private val selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    private val isAddingLink = MutableStateFlow(false)

    private val _events = MutableSharedFlow<MainUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<MainUiEvent> = _events.asSharedFlow()

    private val filterControls = combine(
        searchQuery,
        selectedFilter,
        selectedCollectionId,
        retryingIds,
        selectedIds
    ) { query, filter, collectionId, retrying, selected ->
        FilterControls(query, filter, collectionId, retrying, selected)
    }

    private val dataFlow = combine(
        repository.observeVisibleNotes(),
        repository.observeCollections(),
        repository.observeTrashedNotes(),
        preferences.settingsFlow
    ) { notes, collections, trashed, settings ->
        DataBundle(notes, collections, trashed.size, settings)
    }

    val uiState: StateFlow<MainUiState> = combine(
        dataFlow,
        filterControls,
        isAddingLink
    ) { bundle, controls, adding ->
        val trimmedQuery = controls.query.trim()
        val filtered = bundle.notes.filter { note ->
            val matchesFilter = controls.filter.matches(note.entryType, note.platform)
            val matchesCollection = controls.collectionId == null || note.collectionId == controls.collectionId
            val matchesQuery = trimmedQuery.isEmpty() ||
                note.title.contains(trimmedQuery, ignoreCase = true) ||
                note.note.contains(trimmedQuery, ignoreCase = true) ||
                note.url.orEmpty().contains(trimmedQuery, ignoreCase = true) ||
                note.checklistJson.orEmpty().contains(trimmedQuery, ignoreCase = true) ||
                note.attachmentPathsJson.orEmpty().contains(trimmedQuery, ignoreCase = true)
            matchesFilter && matchesCollection && matchesQuery
        }
        val sorted = NaturalSortComparator.sortEntities(filtered, bundle.settings.sortMode)

        MainUiState(
            notes = sorted,
            collections = bundle.collections,
            totalCount = bundle.notes.size,
            trashedCount = bundle.trashedCount,
            searchQuery = controls.query,
            selectedFilter = controls.filter,
            selectedCollectionId = controls.collectionId,
            sortMode = bundle.settings.sortMode,
            isGridMode = bundle.settings.isGridMode,
            stealthModeEnabled = bundle.settings.stealthModeEnabled,
            retryingIds = controls.retryingIds,
            selectedIds = controls.selectedIds,
            isAddingLink = adding
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onFilterSelect(filter: FeedFilter) {
        selectedFilter.value = filter
    }

    fun onCollectionSelect(collectionId: Long?) {
        selectedCollectionId.update { if (it == collectionId) null else collectionId }
    }

    fun setSortMode(mode: SortMode) {
        viewModelScope.launch {
            preferences.setSortMode(mode)
        }
    }

    fun toggleViewMode() {
        val next = !uiState.value.isGridMode
        viewModelScope.launch {
            preferences.setGridMode(next)
        }
    }

    fun toggleSelection(id: Long) {
        selectedIds.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun clearSelection() {
        selectedIds.value = emptySet()
    }

    fun togglePin(entity: LinkNoteEntity) {
        viewModelScope.launch {
            repository.togglePin(entity)
        }
    }

    fun toggleChecklistItem(entity: LinkNoteEntity, itemId: String) {
        viewModelScope.launch {
            repository.toggleChecklistItem(entity, itemId)
        }
    }

    fun moveToVault(entity: LinkNoteEntity) {
        viewModelScope.launch {
            val settings = preferences.currentSettings()
            val moved = repository.setHidden(entity, hidden = true)
            soundPlayer.playVaultAction(settings.soundPreset)
            _events.emit(MainUiEvent.NoteMovedToVault(moved))
        }
    }

    fun undoMoveToVault(entity: LinkNoteEntity) {
        viewModelScope.launch {
            repository.setHidden(entity, hidden = false)
        }
    }

    fun moveSelectedToVault() {
        val ids = selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val settings = preferences.currentSettings()
            repository.setHiddenBatch(ids, hidden = true)
            soundPlayer.playVaultAction(settings.soundPreset)
            selectedIds.value = emptySet()
            _events.emit(MainUiEvent.ShowMessage("Moved ${ids.size} to Hidden Vault"))
        }
    }

    fun trashSelected() {
        val ids = selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.trashBatch(ids)
            selectedIds.value = emptySet()
            _events.emit(MainUiEvent.ShowMessage("Moved ${ids.size} to Trash"))
        }
    }

    fun moveToTrash(entity: LinkNoteEntity) {
        viewModelScope.launch {
            repository.moveToTrash(entity)
            _events.emit(MainUiEvent.NoteTrashed(entity))
        }
    }

    fun restoreFromTrash(entity: LinkNoteEntity) {
        viewModelScope.launch {
            repository.restoreFromTrash(entity)
        }
    }

    fun retryMetadataFetch(entity: LinkNoteEntity) {
        if (entity.id in retryingIds.value || entity.url.isNullOrBlank()) return
        viewModelScope.launch {
            retryingIds.update { it + entity.id }
            try {
                val result = repository.retryMetadataFetch(entity)
                val message = if (result != null && (result.fetchedSuccessfully || result.thumbnailUrl != null)) {
                    "Preview updated"
                } else {
                    "Couldn't fetch preview for this link"
                }
                _events.emit(MainUiEvent.ShowMessage(message))
            } finally {
                retryingIds.update { it - entity.id }
            }
        }
    }

    fun addManualLink(normalizedUrl: String, note: String, collectionId: Long?, isHidden: Boolean) {
        if (isAddingLink.value) return
        viewModelScope.launch {
            isAddingLink.value = true
            try {
                val settings = preferences.currentSettings()
                val metadata = repository.fetchMetadata(normalizedUrl)
                val id = repository.saveNote(
                    url = normalizedUrl,
                    title = metadata.title,
                    note = note,
                    thumbnailUrl = metadata.thumbnailUrl,
                    platform = metadata.platform.storageKey,
                    entryType = EntryType.LINK,
                    collectionId = collectionId,
                    isHidden = isHidden
                )
                if (isHidden) {
                    soundPlayer.playVaultAction(settings.soundPreset)
                } else {
                    soundPlayer.play(settings.soundPreset)
                }
                repository.getNoteById(id)?.let { saved ->
                    notificationManager.showSavedNotification(saved, settings.hideContentOnLockscreen)
                }
                _events.emit(MainUiEvent.CloseAddDialog)
                _events.emit(
                    MainUiEvent.ShowMessage(
                        if (isHidden) "Saved to Hidden Vault" else "Saved to LinkPad"
                    )
                )
            } finally {
                isAddingLink.value = false
            }
        }
    }

    fun createNewNote() {
        viewModelScope.launch {
            val settings = preferences.currentSettings()
            val id = repository.saveNote(
                url = null,
                title = "New Note",
                note = "",
                thumbnailUrl = null,
                platform = "WEB",
                entryType = EntryType.NOTE
            )
            soundPlayer.play(settings.soundPreset)
            _events.emit(MainUiEvent.OpenCreatedNote(id))
        }
    }

    fun createNewChecklist() {
        viewModelScope.launch {
            val settings = preferences.currentSettings()
            val id = repository.saveNote(
                url = null,
                title = "New Checklist",
                note = "",
                thumbnailUrl = null,
                platform = "WEB",
                entryType = EntryType.CHECKLIST,
                checklist = listOf(ChecklistItem(text = "First item"))
            )
            soundPlayer.play(settings.soundPreset)
            _events.emit(MainUiEvent.OpenCreatedNote(id))
        }
    }

    fun importFileFromUri(uri: Uri) {
        viewModelScope.launch {
            val settings = preferences.currentSettings()
            val meta = repository.fileStore.importFromUri(uri, isHidden = false)
            if (meta == null) {
                _events.emit(MainUiEvent.ShowMessage("Couldn't import file"))
                return@launch
            }
            val id = repository.saveNote(
                url = null,
                title = meta.displayName,
                note = "",
                thumbnailUrl = null,
                platform = "WEB",
                entryType = EntryType.FILE,
                attachments = listOf(meta),
                isHidden = false
            )
            soundPlayer.play(settings.soundPreset)
            repository.getNoteById(id)?.let { saved ->
                notificationManager.showSavedNotification(saved, settings.hideContentOnLockscreen)
            }
            _events.emit(MainUiEvent.ShowMessage("Imported ${meta.displayName}"))
        }
    }

    private data class DataBundle(
        val notes: List<LinkNoteEntity>,
        val collections: List<CollectionEntity>,
        val trashedCount: Int,
        val settings: AppSettings
    )

    private data class FilterControls(
        val query: String,
        val filter: FeedFilter,
        val collectionId: Long?,
        val retryingIds: Set<Long>,
        val selectedIds: Set<Long>
    )

    companion object {
        fun factory(
            repository: LinkNoteRepository,
            preferences: VaultPreferences,
            soundPlayer: SaveSoundPlayer,
            notificationManager: LinkNotificationManager
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(repository, preferences, soundPlayer, notificationManager) as T
                }
            }
    }
}
