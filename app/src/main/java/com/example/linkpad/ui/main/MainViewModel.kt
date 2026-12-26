package com.example.linkpad.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.linkpad.data.LinkNoteRepository
import com.example.linkpad.data.local.CollectionEntity
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.metadata.PlatformFilter
import com.example.linkpad.data.preferences.VaultPreferences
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
    val searchQuery: String = "",
    val selectedFilter: PlatformFilter = PlatformFilter.ALL,
    val selectedCollectionId: Long? = null,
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
    data class NoteDeleted(val entity: LinkNoteEntity) : MainUiEvent
    data class NoteMovedToVault(val entity: LinkNoteEntity) : MainUiEvent
    data object CloseAddDialog : MainUiEvent
}

class MainViewModel(
    private val repository: LinkNoteRepository,
    private val preferences: VaultPreferences
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(PlatformFilter.ALL)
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
        preferences.settingsFlow
    ) { notes, collections, settings ->
        Triple(notes, collections, settings)
    }

    val uiState: StateFlow<MainUiState> = combine(
        dataFlow,
        filterControls,
        isAddingLink
    ) { (allNotes, collections, settings), controls, adding ->
        val trimmedQuery = controls.query.trim()
        val filtered = allNotes.filter { note ->
            val matchesPlatform = controls.filter.matches(note.platform)
            val matchesCollection = controls.collectionId == null || note.collectionId == controls.collectionId
            val matchesQuery = trimmedQuery.isEmpty() ||
                note.title.contains(trimmedQuery, ignoreCase = true) ||
                note.note.contains(trimmedQuery, ignoreCase = true) ||
                note.url.contains(trimmedQuery, ignoreCase = true)
            matchesPlatform && matchesCollection && matchesQuery
        }
        MainUiState(
            notes = filtered,
            collections = collections,
            totalCount = allNotes.size,
            searchQuery = controls.query,
            selectedFilter = controls.filter,
            selectedCollectionId = controls.collectionId,
            isGridMode = settings.isGridMode,
            stealthModeEnabled = settings.stealthModeEnabled,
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

    fun onFilterSelect(filter: PlatformFilter) {
        selectedFilter.value = filter
    }

    fun onCollectionSelect(collectionId: Long?) {
        selectedCollectionId.update { if (it == collectionId) null else collectionId }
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

    fun moveToVault(entity: LinkNoteEntity) {
        viewModelScope.launch {
            val moved = repository.setHidden(entity, hidden = true)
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
            repository.setHiddenBatch(ids, hidden = true)
            selectedIds.value = emptySet()
            _events.emit(MainUiEvent.ShowMessage("Moved ${ids.size} to Hidden Vault"))
        }
    }

    fun deleteSelected() {
        val ids = selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.deleteNotesBatch(ids)
            selectedIds.value = emptySet()
            _events.emit(MainUiEvent.ShowMessage("Deleted ${ids.size} links"))
        }
    }

    fun deleteNote(entity: LinkNoteEntity) {
        viewModelScope.launch {
            repository.deleteNote(entity, deleteFile = false)
            _events.emit(MainUiEvent.NoteDeleted(entity))
        }
    }

    fun undoDelete(entity: LinkNoteEntity) {
        viewModelScope.launch {
            repository.restoreNote(entity)
        }
    }

    fun retryMetadataFetch(entity: LinkNoteEntity) {
        if (entity.id in retryingIds.value) return
        viewModelScope.launch {
            retryingIds.update { it + entity.id }
            try {
                val result = repository.retryMetadataFetch(entity)
                val message = if (result.fetchedSuccessfully || result.thumbnailUrl != null) {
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
                val metadata = repository.fetchMetadata(normalizedUrl)
                repository.saveNote(
                    url = normalizedUrl,
                    title = metadata.title,
                    note = note,
                    thumbnailUrl = metadata.thumbnailUrl,
                    platform = metadata.platform.storageKey,
                    collectionId = collectionId,
                    isHidden = isHidden
                )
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

    private data class FilterControls(
        val query: String,
        val filter: PlatformFilter,
        val collectionId: Long?,
        val retryingIds: Set<Long>,
        val selectedIds: Set<Long>
    )

    companion object {
        fun factory(
            repository: LinkNoteRepository,
            preferences: VaultPreferences
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(repository, preferences) as T
                }
            }
    }
}
