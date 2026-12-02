package io.docvault.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.docvault.app.DocVaultApplication
import io.docvault.app.data.backup.BackupExportResult
import io.docvault.app.data.backup.BackupRestoreResult
import io.docvault.app.data.db.CategoryEntity
import io.docvault.app.data.db.CategoryWithStats
import io.docvault.app.data.db.DocumentWithCategory
import io.docvault.app.data.db.SubcategoryEntity
import io.docvault.app.data.preferences.ThemeMode
import io.docvault.app.data.preferences.UserPreferencesState
import io.docvault.app.data.repository.PreparedImport
import io.docvault.app.data.repository.ProcessingStep
import io.docvault.app.domain.ai.SearchMatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class DocumentSortOrder(val label: String) {
    RECENTLY_ADDED("Recently Added"),
    ALPHABETICAL("Alphabetical"),
    DOCUMENT_TYPE("Document Type"),
    MODIFIED_DATE("Modified Date")
}

sealed class ProcessingUiState {
    data object Idle : ProcessingUiState()
    data class Running(val step: ProcessingStep) : ProcessingUiState()
    data class DuplicateFound(val prepared: PreparedImport) : ProcessingUiState()
    data class NeedsConfirmation(val prepared: PreparedImport) : ProcessingUiState()
    data class Completed(val documentId: String, val documentTitle: String) : ProcessingUiState()
    data class Error(val message: String) : ProcessingUiState()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as DocVaultApplication).container
    val repository = container.repository
    val preferences = container.preferences
    val backupManager = container.backupManager

    val prefsState: StateFlow<UserPreferencesState> = preferences.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferencesState())

    val allDocuments: StateFlow<List<DocumentWithCategory>> = repository.observeAllDocuments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categoriesWithStats: StateFlow<List<CategoryWithStats>> = repository.observeCategoriesWithStats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCategories: StateFlow<List<CategoryEntity>> = repository.observeAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSubcategories: StateFlow<List<SubcategoryEntity>> = repository.observeAllSubcategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalCount: StateFlow<Int> = repository.observeTotalCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val favoriteDocuments: StateFlow<List<DocumentWithCategory>> = allDocuments
        .map { docs -> docs.filter { it.isFavorite } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _processingState = MutableStateFlow<ProcessingUiState>(ProcessingUiState.Idle)
    val processingState: StateFlow<ProcessingUiState> = _processingState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<SearchMatch>>(emptyList())
    val searchResults: StateFlow<List<SearchMatch>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    init {
        @OptIn(FlowPreview::class)
        _searchQuery
            .debounce(150L)
            .distinctUntilChanged()
            .onEach { q ->
                _isSearching.value = true
                _searchResults.value = withContext(Dispatchers.Default) {
                    repository.searchDocuments(q)
                }
                _isSearching.value = false
            }
            .launchIn(viewModelScope)
    }

    fun completeOnboarding() {
        viewModelScope.launch { preferences.setOnboardingCompleted(true) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setScreenshotProtection(enabled: Boolean) {
        viewModelScope.launch { preferences.setScreenshotProtection(enabled) }
    }

    fun markCameraExplained() {
        viewModelScope.launch { preferences.setCameraPermissionExplained(true) }
    }

    fun startImportFromUri(uri: Uri) {
        viewModelScope.launch {
            _processingState.value = ProcessingUiState.Running(ProcessingStep.ReadingFile)
            try {
                val prepared = repository.prepareImportFromUri(uri) { step ->
                    _processingState.value = ProcessingUiState.Running(step)
                }
                if (prepared.duplicateCandidate != null) {
                    _processingState.value = ProcessingUiState.DuplicateFound(prepared)
                } else if (prepared.classification.confidence < 0.55f) {
                    _processingState.value = ProcessingUiState.NeedsConfirmation(prepared)
                } else {
                    _processingState.value = ProcessingUiState.Running(ProcessingStep.EncryptingAndSaving)
                    val saved = repository.commitImport(prepared)
                    _processingState.value = ProcessingUiState.Completed(saved.id, saved.title)
                }
            } catch (e: Exception) {
                _processingState.value = ProcessingUiState.Error(
                    e.message ?: "Could not process document"
                )
            }
        }
    }

    fun startImportFromBytes(bytes: ByteArray, fileName: String, mimeType: String) {
        viewModelScope.launch {
            _processingState.value = ProcessingUiState.Running(ProcessingStep.ReadingFile)
            try {
                val prepared = repository.prepareImportFromBytes(bytes, fileName, mimeType) { step ->
                    _processingState.value = ProcessingUiState.Running(step)
                }
                if (prepared.duplicateCandidate != null) {
                    _processingState.value = ProcessingUiState.DuplicateFound(prepared)
                } else if (prepared.classification.confidence < 0.55f) {
                    _processingState.value = ProcessingUiState.NeedsConfirmation(prepared)
                } else {
                    _processingState.value = ProcessingUiState.Running(ProcessingStep.EncryptingAndSaving)
                    val saved = repository.commitImport(prepared)
                    _processingState.value = ProcessingUiState.Completed(saved.id, saved.title)
                }
            } catch (e: Exception) {
                _processingState.value = ProcessingUiState.Error(
                    e.message ?: "Could not process captured document"
                )
            }
        }
    }

    fun confirmAndSave(prepared: PreparedImport, finalTitle: String, categoryId: String) {
        viewModelScope.launch {
            _processingState.value = ProcessingUiState.Running(ProcessingStep.EncryptingAndSaving)
            try {
                val saved = repository.commitImport(
                    prepared = prepared,
                    finalTitle = finalTitle,
                    categoryId = categoryId,
                    subcategoryName = ""
                )
                _processingState.value = ProcessingUiState.Completed(saved.id, saved.title)
            } catch (e: Exception) {
                _processingState.value = ProcessingUiState.Error(e.message ?: "Save failed")
            }
        }
    }

    fun resolveDuplicateKeepBoth(prepared: PreparedImport) {
        viewModelScope.launch {
            _processingState.value = ProcessingUiState.Running(ProcessingStep.EncryptingAndSaving)
            val saved = repository.commitImport(prepared)
            _processingState.value = ProcessingUiState.Completed(saved.id, saved.title)
        }
    }

    fun resolveDuplicateReplace(prepared: PreparedImport, existingId: String) {
        viewModelScope.launch {
            _processingState.value = ProcessingUiState.Running(ProcessingStep.EncryptingAndSaving)
            val saved = repository.commitImport(prepared, replaceDocumentId = existingId)
            _processingState.value = ProcessingUiState.Completed(saved.id, saved.title)
        }
    }

    fun resetProcessingState() {
        _processingState.value = ProcessingUiState.Idle
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleFavorite(docId: String, current: Boolean) {
        viewModelScope.launch { repository.toggleFavorite(docId, !current) }
    }

    fun renameDocument(docId: String, newTitle: String) {
        viewModelScope.launch { repository.renameDocument(docId, newTitle) }
    }

    fun updateDocumentCategory(docId: String, categoryId: String, subcategoryId: String?) {
        viewModelScope.launch { repository.updateDocumentCategory(docId, categoryId, subcategoryId) }
    }

    fun deleteDocument(docId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteDocument(docId)
            onDeleted()
        }
    }

    fun createCustomCategory(name: String) {
        viewModelScope.launch {
            if (name.isNotBlank()) repository.createCustomCategory(name)
        }
    }

    fun createCustomSubcategory(categoryId: String, name: String) {
        viewModelScope.launch {
            if (name.isNotBlank()) repository.createCustomSubcategory(categoryId, name)
        }
    }

    fun deleteCustomCategory(categoryId: String) {
        viewModelScope.launch { repository.deleteCustomCategory(categoryId) }
    }

    suspend fun createBackup(uri: Uri, passphrase: CharArray, selectedIds: Set<String>? = null): BackupExportResult {
        return backupManager.createEncryptedBackup(uri, passphrase, selectedIds)
    }

    suspend fun restoreBackup(uri: Uri, passphrase: CharArray): BackupRestoreResult {
        return backupManager.restoreEncryptedBackup(uri, passphrase)
    }

    suspend fun exportSingleDocument(docId: String, destinationUri: Uri) {
        backupManager.exportSingleDocument(docId, destinationUri)
    }
}
