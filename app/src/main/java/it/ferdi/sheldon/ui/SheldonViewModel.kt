package it.ferdi.sheldon.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.ferdi.sheldon.data.DuplicateGroup
import it.ferdi.sheldon.data.DuplicateScanner
import it.ferdi.sheldon.data.ImageCategory
import it.ferdi.sheldon.data.MediaItem
import it.ferdi.sheldon.data.SemanticImageSearchEngine
import it.ferdi.sheldon.data.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SemanticMediaResult(val item: MediaItem, val score: Float)

data class SheldonState(
    val items: List<MediaItem> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val activeCategory: ImageCategory? = null,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val hasAccess: Boolean = false,
    val hasFullAccess: Boolean = false,
    val message: String? = null,
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val isAnalyzingDuplicates: Boolean = false,
    val hasAnalyzedDuplicates: Boolean = false,
    val semanticQuery: String = "",
    val semanticResults: List<SemanticMediaResult> = emptyList(),
    val isSemanticSearching: Boolean = false,
    val semanticProgress: Float? = null,
    val semanticPhase: String = "",
    val semanticMessage: String? = null,
    val semanticCompleted: Int = 0,
    val semanticTotal: Int = 0
)

class SheldonViewModel : ViewModel() {
    private val repository = MediaRepository()
    private val duplicateScanner = DuplicateScanner()
    private val semanticSearchEngine = SemanticImageSearchEngine()

    var state by mutableStateOf(SheldonState())
        private set

    fun updatePermission(hasAccess: Boolean, hasFullAccess: Boolean) {
        state = state.copy(
            hasAccess = hasAccess,
            hasFullAccess = hasFullAccess
        )
    }

    fun refresh(context: Context, hasFullAccess: Boolean) {
        state = state.copy(
            isLoading = true,
            hasFullAccess = hasFullAccess,
            message = null,
            duplicateGroups = emptyList(),
            hasAnalyzedDuplicates = false,
            semanticResults = emptyList(),
            semanticMessage = null
        )
        viewModelScope.launch {
            runCatching {
                val images = repository.loadImages(context.applicationContext)
                applySavedCorrections(context.applicationContext, images)
            }.onSuccess { images ->
                state = state.copy(
                    items = images,
                    selectedIds = emptySet(),
                    isLoading = false,
                    hasAccess = true,
                    hasFullAccess = hasFullAccess,
                    message = null,
                    duplicateGroups = emptyList(),
                    hasAnalyzedDuplicates = false,
                    semanticResults = emptyList()
                )
            }.onFailure { error ->
                state = state.copy(
                    isLoading = false,
                    message = error.message ?: "Impossibile leggere la galleria."
                )
            }
        }
    }

    fun analyzeDuplicates(context: Context) {
        val imagesSnapshot = state.items
        if (state.isAnalyzingDuplicates || imagesSnapshot.isEmpty()) return
        state = state.copy(isAnalyzingDuplicates = true, message = null)
        viewModelScope.launch {
            runCatching {
                duplicateScanner.scan(context.applicationContext, imagesSnapshot)
            }.onSuccess { groups ->
                state = state.copy(
                    duplicateGroups = groups,
                    isAnalyzingDuplicates = false,
                    hasAnalyzedDuplicates = true,
                    message = if (groups.isEmpty()) {
                        "Analisi completata: non ho trovato gruppi di copie identiche o immagini molto simili."
                    } else {
                        "Analisi completata: ${groups.size} gruppi da controllare. Nessun file è stato modificato."
                    }
                )
            }.onFailure { error ->
                state = state.copy(
                    isAnalyzingDuplicates = false,
                    message = error.message ?: "Non è stato possibile analizzare le immagini."
                )
            }
        }
    }
    fun setSemanticQuery(value: String) {
        state = state.copy(semanticQuery = value)
    }

    fun searchSemantically(context: Context) {
        val query = state.semanticQuery.trim()
        val imageSnapshot = state.items
        if (query.isBlank() || imageSnapshot.isEmpty() || state.isSemanticSearching) return

        state = state.copy(
            isSemanticSearching = true,
            semanticProgress = null,
            semanticPhase = "start",
            semanticMessage = "Preparazione della ricerca visiva…",
            semanticCompleted = 0,
            semanticTotal = imageSnapshot.size,
            semanticResults = emptyList()
        )

        viewModelScope.launch {
            runCatching {
                semanticSearchEngine.search(context.applicationContext, imageSnapshot, query) { progress ->
                    withContext(Dispatchers.Main.immediate) {
                        state = state.copy(
                            semanticPhase = progress.phase,
                            semanticProgress = progress.progress,
                            semanticMessage = progress.message,
                            semanticCompleted = progress.completed,
                            semanticTotal = progress.total,
                            semanticResults = if (progress.phase == "index" || progress.phase == "complete") {
                                val byId = imageSnapshot.associateBy { it.id }
                                progress.results.mapNotNull { hit ->
                                    byId[hit.mediaId]?.let { item -> SemanticMediaResult(item, hit.score) }
                                }
                            } else state.semanticResults
                        )
                    }
                }
            }.onSuccess { hits ->
                val byId = imageSnapshot.associateBy { it.id }
                val results = hits.mapNotNull { hit ->
                    byId[hit.mediaId]?.let { item -> SemanticMediaResult(item, hit.score) }
                }
                state = state.copy(
                    isSemanticSearching = false,
                    semanticProgress = 1f,
                    semanticPhase = "complete",
                    semanticResults = results,
                    semanticMessage = if (results.isEmpty()) {
                        "Non ho trovato immagini pertinenti a questa richiesta."
                    } else {
                        "Trovate ${results.size} immagini, ordinate per somiglianza visiva. Puoi selezionarle per spostarle o gestirle."
                    }
                )
            }.onFailure { error ->
                state = state.copy(
                    isSemanticSearching = false,
                    semanticProgress = null,
                    semanticPhase = "error",
                    semanticMessage = error.message ?: "La ricerca visiva non è riuscita."
                )
            }
        }
    }
    fun visibleItems(): List<MediaItem> {
        val query = state.searchQuery.trim().lowercase()
        return state.items.filter { item ->
            val categoryMatches = state.activeCategory == null || item.category == state.activeCategory
            val queryMatches = query.isBlank() ||
                item.displayName.lowercase().contains(query) ||
                item.relativePath.lowercase().contains(query) ||
                item.category.label.lowercase().contains(query)
            categoryMatches && queryMatches
        }
    }

    fun selectedItems(): List<MediaItem> {
        return state.items.filter { it.id in state.selectedIds }
    }

    fun setSearch(value: String) {
        state = state.copy(searchQuery = value)
    }

    fun setCategory(category: ImageCategory?) {
        state = state.copy(activeCategory = category)
    }

    fun toggleSelection(id: Long) {
        val updated = state.selectedIds.toMutableSet()
        if (!updated.add(id)) updated.remove(id)
        state = state.copy(selectedIds = updated)
    }

    fun selectVisible() {
        val visibleIds = visibleItems().map { it.id }.toSet()
        val updated = state.selectedIds.toMutableSet()
        if (visibleIds.isNotEmpty() && updated.containsAll(visibleIds)) {
            updated.removeAll(visibleIds)
        } else {
            updated.addAll(visibleIds)
        }
        state = state.copy(selectedIds = updated)
    }

    fun clearSelection() {
        state = state.copy(selectedIds = emptySet())
    }

    fun correctSelected(context: Context, category: ImageCategory) {
        val selected = selectedItems()
        if (selected.isEmpty()) return

        val prefs = context.applicationContext.getSharedPreferences(
            "sheldon_image_classifications",
            Context.MODE_PRIVATE
        )
        prefs.edit().apply {
            selected.forEach { image ->
                putString("category_" + image.id, category.name)
            }
        }.apply()

        val selectedIds = selected.map { it.id }.toSet()
        state = state.copy(
            items = state.items.map { image ->
                if (image.id in selectedIds) {
                    image.copy(
                        category = category,
                        confidence = 100,
                        classificationReason = "Categoria corretta manualmente: Sheldon ricorderà questa scelta."
                    )
                } else image
            },
            selectedIds = emptySet(),
            message = "Categoria aggiornata. La tua correzione è stata salvata sul dispositivo."
        )
    }

    fun moveImages(context: Context, items: List<MediaItem>, folder: String) {
        state = state.copy(isLoading = true)
        viewModelScope.launch {
            val result = repository.moveImages(context.applicationContext, items, folder)
            state = state.copy(
                isLoading = false,
                selectedIds = emptySet(),
                message = "Spostate: " + result.moved + " · Non riuscite: " + result.failed
            )
            refresh(context, state.hasFullAccess)
        }
    }

    override fun onCleared() {
        semanticSearchEngine.close()
        super.onCleared()
    }

    private fun applySavedCorrections(
        context: Context,
        images: List<MediaItem>
    ): List<MediaItem> {
        val prefs = context.getSharedPreferences(
            "sheldon_image_classifications",
            Context.MODE_PRIVATE
        )
        return images.map { image ->
            val saved = prefs.getString("category_" + image.id, null)
            val category = ImageCategory.entries.firstOrNull { it.name == saved }
            if (category == null) image else image.copy(
                category = category,
                confidence = 100,
                classificationReason = "Categoria corretta manualmente."
            )
        }
    }
}
