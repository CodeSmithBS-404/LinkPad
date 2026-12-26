package com.example.linkpad.ui.main

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.linkpad.ai.VideoNoteAiEngine
import com.example.linkpad.audio.SaveSoundPlayer
import com.example.linkpad.data.LinkNoteRepository
import com.example.linkpad.data.local.CollectionEntity
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.model.ChecklistItem
import com.example.linkpad.data.model.DraftNotePolicy
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.data.model.FeedFilter
import com.example.linkpad.data.model.SortMode
import com.example.linkpad.data.preferences.AppSettings
import com.example.linkpad.data.preferences.AppearanceConfig
import com.example.linkpad.data.preferences.AppearancePreferences
import com.example.linkpad.data.preferences.VaultPreferences
import com.example.linkpad.data.preferences.WorkspaceMode
import com.example.linkpad.domain.dsa.BacklinkGraphEngine
import com.example.linkpad.domain.dsa.FeedSection
import com.example.linkpad.domain.dsa.InvertedIndexRecommender
import com.example.linkpad.domain.dsa.RealWorldSortEngine
import com.example.linkpad.domain.dsa.RediscoverPriorityQueue
import com.example.linkpad.domain.dsa.SearchTrieAndFuzzyEngine
import com.example.linkpad.domain.dsa.UrlCanonicalizerAndDedup
import com.example.linkpad.domain.dsa.VaultInsights
import com.example.linkpad.notification.LinkNotificationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

@Immutable
data class MainUiState(
    val notes: List<LinkNoteEntity> = emptyList(),
    val sections: List<FeedSection> = emptyList(),
    val linkItems: List<LinkNoteEntity> = emptyList(),
    val noteItems: List<LinkNoteEntity> = emptyList(),
    val collections: List<CollectionEntity> = emptyList(),
    val totalCount: Int = 0,
    val linksCount: Int = 0,
    val notesCount: Int = 0,
    val checklistsCount: Int = 0,
    val trashedCount: Int = 0,
    val searchQuery: String = "",
    val searchSuggestions: List<String> = emptyList(),
    val rediscoverCandidate: LinkNoteEntity? = null,
    val insights: VaultInsights = VaultInsights(),
    val selectedFilter: FeedFilter = FeedFilter.ALL,
    val selectedCollectionId: Long? = null,
    val sortMode: SortMode = SortMode.NEWEST_FIRST,
    val groupIntoSections: Boolean = true,
    val workspaceMode: WorkspaceMode = WorkspaceMode.UNIFIED,
    val isGridMode: Boolean = false,
    val stealthModeEnabled: Boolean = false,
    val retryingIds: Set<Long> = emptySet(),
    val aiGeneratingIds: Set<Long> = emptySet(),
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

@OptIn(FlowPreview::class)
class MainViewModel(
    private val repository: LinkNoteRepository,
    private val preferences: VaultPreferences,
    private val appearancePreferences: AppearancePreferences,
    private val soundPlayer: SaveSoundPlayer,
    private val notificationManager: LinkNotificationManager,
    private val aiEngine: VideoNoteAiEngine
) : ViewModel() {

    private val searchTrie = SearchTrieAndFuzzyEngine()
    private val recommender = InvertedIndexRecommender()
    private val duplicateIndex = UrlCanonicalizerAndDedup.DuplicateIndex()

    private val rawSearchQuery = MutableStateFlow("")
    private val debouncedSearchQuery = rawSearchQuery.debounce(120.milliseconds)
    private val selectedFilter = MutableStateFlow(FeedFilter.ALL)
    private val selectedCollectionId = MutableStateFlow<Long?>(null)
    private val retryingIds = MutableStateFlow<Set<Long>>(emptySet())
    private val aiGeneratingIds = MutableStateFlow<Set<Long>>(emptySet())
    private val selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    private val dismissedRediscoverIds = MutableStateFlow<Set<Long>>(emptySet())
    private val isAddingLink = MutableStateFlow(false)

    private val _events = MutableSharedFlow<MainUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<MainUiEvent> = _events.asSharedFlow()

    private val filterControls = combine(
        debouncedSearchQuery,
        selectedFilter,
        selectedCollectionId,
        retryingIds,
        selectedIds
    ) { debouncedQuery, filter, collectionId, retrying, selected ->
        FilterControls(debouncedQuery, filter, collectionId, retrying, selected)
    }

    private var lastIndexRevision: Long = Long.MIN_VALUE
    private var cachedInsights: VaultInsights = VaultInsights()

    private fun computeRevisionKey(notes: List<LinkNoteEntity>): Long {
        var xorIds = 0L
        var maxUpdated = 0L
        for (n in notes) {
            xorIds = xorIds xor n.id
            if (n.updatedAt > maxUpdated) maxUpdated = n.updatedAt
        }
        return (notes.size.toLong() shl 40) xor maxUpdated xor (xorIds * 31L)
    }

    private val dataFlow = combine(
        repository.observeVisibleNotes(),
        repository.observeCollections(),
        repository.observeTrashedNotes(),
        preferences.settingsFlow,
        appearancePreferences.configFlow
    ) { notes, collections, trashed, settings, appearance ->
        val revision = computeRevisionKey(notes)
        if (revision != lastIndexRevision) {
            lastIndexRevision = revision
            searchTrie.rebuild(notes)
            recommender.rebuild(notes)
            duplicateIndex.rebuild(notes)
            cachedInsights = BacklinkGraphEngine.computeInsights(notes)
        }
        DataBundle(notes, collections, trashed.size, settings, appearance, cachedInsights)
    }.flowOn(Dispatchers.Default)

    private val computedStateFlow = combine(
        dataFlow,
        filterControls,
        dismissedRediscoverIds,
        isAddingLink,
        aiGeneratingIds
    ) { bundle, controls, dismissedIds, adding, aiIds ->
        val trimmedQuery = controls.query.trim()
        val now = System.currentTimeMillis()

        var linksTotal = 0
        var notesTotal = 0
        var checklistsTotal = 0
        for (n in bundle.notes) {
            when (EntryType.fromKey(n.entryType)) {
                EntryType.LINK -> linksTotal++
                EntryType.NOTE -> notesTotal++
                EntryType.CHECKLIST -> checklistsTotal++
                EntryType.FILE -> Unit
            }
        }

        val filteredByTypeAndCollection = bundle.notes.filter { note ->
            val matchesFilter = controls.filter.matches(note.entryType, note.platform)
            val matchesCollection = controls.collectionId == null || note.collectionId == controls.collectionId
            matchesFilter && matchesCollection
        }

        val sortedList: List<LinkNoteEntity>
        val sections: List<FeedSection>
        if (trimmedQuery.isEmpty()) {
            val result = RealWorldSortEngine.sortAndGroup(
                items = filteredByTypeAndCollection,
                mode = bundle.settings.sortMode,
                groupIntoSections = bundle.settings.groupIntoSections,
                nowMillis = now
            )
            sortedList = result.sortedItems
            sections = result.sections
        } else {
            val hits = searchTrie.search(filteredByTypeAndCollection, trimmedQuery)
            sortedList = RealWorldSortEngine.quickSelectTopK(
                items = hits,
                k = hits.size,
                descendingComparator = { a, b ->
                    val pinCmp = b.isPinned.compareTo(a.isPinned)
                    if (pinCmp != 0) pinCmp else b.updatedAt.compareTo(a.updatedAt)
                }
            )
            sections = emptyList()
        }

        val linkItems = sortedList.filter { EntryType.fromKey(it.entryType) == EntryType.LINK }
        val noteItems = sortedList.filter { EntryType.fromKey(it.entryType) != EntryType.LINK }

        val suggestions = if (trimmedQuery.length >= 2) {
            searchTrie.autocomplete(trimmedQuery, limit = 5)
        } else {
            emptyList()
        }

        val rediscover = if (trimmedQuery.isEmpty() && controls.filter == FeedFilter.ALL && controls.collectionId == null) {
            RediscoverPriorityQueue.pickTopCandidate(
                items = bundle.notes,
                minItemsThreshold = 3,
                dismissedIds = dismissedIds
            )
        } else {
            null
        }

        MainUiState(
            notes = sortedList,
            sections = sections,
            linkItems = linkItems,
            noteItems = noteItems,
            collections = bundle.collections,
            totalCount = bundle.notes.size,
            linksCount = linksTotal,
            notesCount = notesTotal,
            checklistsCount = checklistsTotal,
            trashedCount = bundle.trashedCount,
            searchQuery = controls.query,
            searchSuggestions = suggestions,
            rediscoverCandidate = rediscover,
            insights = bundle.insights,
            selectedFilter = controls.filter,
            selectedCollectionId = controls.collectionId,
            sortMode = bundle.settings.sortMode,
            groupIntoSections = bundle.settings.groupIntoSections,
            workspaceMode = bundle.appearance.workspaceMode,
            isGridMode = bundle.settings.isGridMode,
            stealthModeEnabled = bundle.settings.stealthModeEnabled,
            retryingIds = controls.retryingIds,
            aiGeneratingIds = aiIds,
            selectedIds = controls.selectedIds,
            isAddingLink = adding
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<MainUiState> = combine(
        computedStateFlow,
        rawSearchQuery
    ) { computed, liveQuery ->
        computed.copy(searchQuery = liveQuery)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    fun findDuplicate(url: String): LinkNoteEntity? = duplicateIndex.findDuplicate(url)

    fun recordOpened(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.recordOpened(id) }
    }

    fun onSearchQueryChange(query: String) {
        rawSearchQuery.value = query
    }

    fun applyAutocompleteSuggestion(suggestion: String) {
        val current = rawSearchQuery.value
        val prefix = current.substringBeforeLast(' ', "")
        rawSearchQuery.value = if (prefix.isBlank() || !current.contains(' ')) suggestion else "$prefix $suggestion"
    }

    fun dismissRediscover(id: Long) {
        dismissedRediscoverIds.update { it + id }
    }

    fun onFilterSelect(filter: FeedFilter) {
        selectedFilter.value = filter
    }

    fun onCollectionSelect(collectionId: Long?) {
        selectedCollectionId.update { if (it == collectionId) null else collectionId }
    }

    fun setSortMode(mode: SortMode) {
        viewModelScope.launch { preferences.setSortMode(mode) }
    }

    fun setGroupIntoSections(enabled: Boolean) {
        viewModelScope.launch { preferences.setGroupIntoSections(enabled) }
    }

    fun setWorkspaceMode(mode: WorkspaceMode) {
        viewModelScope.launch { appearancePreferences.setWorkspaceMode(mode) }
    }

    // No snackbar spam on layout toggle — active icon state reflects selection instantly
    fun cycleWorkspaceMode() {
        val modes = WorkspaceMode.entries
        val next = modes[(uiState.value.workspaceMode.ordinal + 1) % modes.size]
        setWorkspaceMode(next)
    }

    fun toggleViewMode() {
        val next = !uiState.value.isGridMode
        viewModelScope.launch { preferences.setGridMode(next) }
    }

    fun toggleSelection(id: Long) {
        selectedIds.update { current -> if (id in current) current - id else current + id }
    }

    fun clearSelection() {
        selectedIds.value = emptySet()
    }

    fun togglePin(entity: LinkNoteEntity) {
        viewModelScope.launch { repository.togglePin(entity) }
    }

    fun toggleChecklistItem(entity: LinkNoteEntity, itemId: String) {
        viewModelScope.launch { repository.toggleChecklistItem(entity, itemId) }
    }

    fun saveInlineNote(entity: LinkNoteEntity, noteText: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateTitleAndNote(entity.id, entity.title, noteText)
            _events.emit(MainUiEvent.ShowMessage("Note saved"))
        }
    }

    fun saveInlineAiNotes(entity: LinkNoteEntity, aiText: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val clean = aiText.trim()
            repository.saveAiNotes(
                id = entity.id,
                aiNotes = clean,
                sourceMode = entity.aiSourceMode ?: VideoNoteAiEngine.SOURCE_SMART_LOCAL,
                hasAiContext = clean.isNotEmpty()
            )
            _events.emit(MainUiEvent.ShowMessage(if (clean.isNotEmpty()) "AI summary saved" else "AI summary cleared"))
        }
    }

    fun generateInlineAiNotes(entity: LinkNoteEntity) {
        val url = entity.url ?: return
        if (entity.id in aiGeneratingIds.value) return
        viewModelScope.launch {
            aiGeneratingIds.update { it + entity.id }
            try {
                val settings = withContext(Dispatchers.IO) { preferences.currentSettings() }
                val apiKey = withContext(Dispatchers.IO) { preferences.getDecryptedGeminiApiKey() }
                val result = aiEngine.generateNotes(
                    url = url,
                    fallbackTitle = entity.title,
                    geminiApiKey = apiKey,
                    geminiModel = settings.geminiModel.modelId
                )
                if (!result.hasAiContext || result.markdownNotes.isBlank()) {
                    repository.saveAiNotes(entity.id, null, null, hasAiContext = false)
                    _events.emit(MainUiEvent.ShowMessage("Not enough real context for an AI summary"))
                } else {
                    repository.saveAiNotes(entity.id, result.markdownNotes, result.sourceMode, hasAiContext = true)
                    _events.emit(
                        MainUiEvent.ShowMessage(
                            result.fallbackReason ?: if (result.sourceMode == VideoNoteAiEngine.SOURCE_GEMINI_AI) {
                                "AI summary ready (Gemini)"
                            } else {
                                "Local AI summary ready"
                            }
                        )
                    )
                }
            } finally {
                aiGeneratingIds.update { it - entity.id }
            }
        }
    }

    fun setCollection(id: Long, collectionId: Long?) {
        viewModelScope.launch { repository.updateCollection(id, collectionId) }
    }

    fun moveToVault(entity: LinkNoteEntity) {
        viewModelScope.launch {
            val settings = preferences.currentSettings()
            val moved = repository.setHidden(entity, hidden = true)
            launch(Dispatchers.IO) { soundPlayer.playVaultAction(settings.soundPreset) }
            _events.emit(MainUiEvent.NoteMovedToVault(moved))
        }
    }

    fun undoMoveToVault(entity: LinkNoteEntity) {
        viewModelScope.launch { repository.setHidden(entity, hidden = false) }
    }

    fun moveSelectedToVault() {
        val ids = selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val settings = preferences.currentSettings()
            repository.setHiddenBatch(ids, hidden = true)
            launch(Dispatchers.IO) { soundPlayer.playVaultAction(settings.soundPreset) }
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
            _events.emit(MainUiEvent.ShowMessage("Moved ${ids.size} to Recycle Bin"))
        }
    }

    fun moveToTrash(entity: LinkNoteEntity) {
        viewModelScope.launch {
            repository.moveToTrash(entity)
            _events.emit(MainUiEvent.NoteTrashed(entity))
        }
    }

    fun restoreFromTrash(entity: LinkNoteEntity) {
        viewModelScope.launch { repository.restoreFromTrash(entity) }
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
                val autoColId = collectionId ?: recommender.suggestCollection(
                    url = normalizedUrl,
                    title = metadata.title,
                    note = note,
                    platform = metadata.platform.storageKey,
                    collections = uiState.value.collections,
                    existingItems = uiState.value.notes
                )?.id
                val id = repository.saveNote(
                    url = normalizedUrl,
                    title = metadata.title,
                    note = note,
                    thumbnailUrl = metadata.thumbnailUrl,
                    platform = metadata.platform.storageKey,
                    entryType = EntryType.LINK,
                    collectionId = autoColId,
                    isHidden = isHidden
                )
                launch(Dispatchers.IO) {
                    if (isHidden) soundPlayer.playVaultAction(settings.soundPreset)
                    else soundPlayer.play(settings.soundPreset)
                }
                repository.getNoteById(id)?.let { saved ->
                    notificationManager.showSavedNotification(saved, settings.hideContentOnLockscreen)
                }
                _events.emit(MainUiEvent.CloseAddDialog)
                _events.emit(MainUiEvent.ShowMessage(if (isHidden) "Saved to Hidden Vault" else "Saved to LinkPad"))
            } finally {
                isAddingLink.value = false
            }
        }
    }

    // Draft-first: never inserts blank "New Note" rows into Room
    fun createNewNote() {
        viewModelScope.launch {
            _events.emit(MainUiEvent.OpenCreatedNote(DraftNotePolicy.DRAFT_NOTE_ID))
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
            launch(Dispatchers.IO) { soundPlayer.play(settings.soundPreset) }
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
            launch(Dispatchers.IO) { soundPlayer.play(settings.soundPreset) }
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
        val settings: AppSettings,
        val appearance: AppearanceConfig,
        val insights: VaultInsights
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
            appearancePreferences: AppearancePreferences,
            soundPlayer: SaveSoundPlayer,
            notificationManager: LinkNotificationManager,
            aiEngine: VideoNoteAiEngine
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(
                        repository,
                        preferences,
                        appearancePreferences,
                        soundPlayer,
                        notificationManager,
                        aiEngine
                    ) as T
                }
            }
    }
}
