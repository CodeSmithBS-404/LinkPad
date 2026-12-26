package com.example.linkpad.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.linkpad.data.LinkNoteRepository
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.metadata.PlatformFilter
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
    val totalCount: Int = 0,
    val searchQuery: String = "",
    val selectedFilter: PlatformFilter = PlatformFilter.ALL,
    val isGridMode: Boolean = false,
    val retryingIds: Set<Long> = emptySet(),
    val isAddingLink: Boolean = false
)

sealed interface MainUiEvent {
    data class ShowMessage(val message: String) : MainUiEvent
    data class NoteDeleted(val entity: LinkNoteEntity) : MainUiEvent
    data object CloseAddDialog : MainUiEvent
}

class MainViewModel(
    private val repository: LinkNoteRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(PlatformFilter.ALL)
    private val isGridMode = MutableStateFlow(false)
    private val retryingIds = MutableStateFlow<Set<Long>>(emptySet())
    private val isAddingLink = MutableStateFlow(false)

    private val _events = MutableSharedFlow<MainUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<MainUiEvent> = _events.asSharedFlow()

    private val filterControls = combine(
        searchQuery,
        selectedFilter,
        isGridMode,
        retryingIds,
        isAddingLink
    ) { query, filter, grid, retrying, adding ->
        FilterControls(query, filter, grid, retrying, adding)
    }

    val uiState: StateFlow<MainUiState> = combine(
        repository.observeAllNotes(),
        filterControls
    ) { allNotes, controls ->
        val trimmedQuery = controls.query.trim()
        val filtered = allNotes.filter { note ->
            val matchesPlatform = controls.filter.matches(note.platform)
            val matchesQuery = trimmedQuery.isEmpty() ||
                note.title.contains(trimmedQuery, ignoreCase = true) ||
                note.note.contains(trimmedQuery, ignoreCase = true) ||
                note.url.contains(trimmedQuery, ignoreCase = true)
            matchesPlatform && matchesQuery
        }
        MainUiState(
            notes = filtered,
            totalCount = allNotes.size,
            searchQuery = controls.query,
            selectedFilter = controls.filter,
            isGridMode = controls.isGridMode,
            retryingIds = controls.retryingIds,
            isAddingLink = controls.isAddingLink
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

    fun toggleViewMode() {
        isGridMode.update { !it }
    }

    fun togglePin(entity: LinkNoteEntity) {
        viewModelScope.launch {
            repository.togglePin(entity)
        }
    }

    fun editNote(id: Long, title: String, note: String) {
        viewModelScope.launch {
            repository.updateTitleAndNote(id, title, note)
            _events.emit(MainUiEvent.ShowMessage("Note updated"))
        }
    }

    fun deleteNote(entity: LinkNoteEntity) {
        viewModelScope.launch {
            repository.deleteNote(entity)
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

    fun addManualLink(normalizedUrl: String, note: String) {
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
                    platform = metadata.platform.storageKey
                )
                _events.emit(MainUiEvent.CloseAddDialog)
                _events.emit(MainUiEvent.ShowMessage("Saved to LinkPad"))
            } finally {
                isAddingLink.value = false
            }
        }
    }

    private data class FilterControls(
        val query: String,
        val filter: PlatformFilter,
        val isGridMode: Boolean,
        val retryingIds: Set<Long>,
        val isAddingLink: Boolean
    )

    companion object {
        fun factory(repository: LinkNoteRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(repository) as T
                }
            }
    }
}
