package it.ferdi.sheldon.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.ferdi.sheldon.data.ImageCategory
import it.ferdi.sheldon.data.MediaItem
import it.ferdi.sheldon.data.MediaRepository
import kotlinx.coroutines.launch

data class SheldonState(
    val items: List<MediaItem> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val activeCategory: ImageCategory? = null,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val hasAccess: Boolean = false,
    val hasFullAccess: Boolean = false,
    val message: String? = null
)

class SheldonViewModel : ViewModel() {
    private val repository = MediaRepository()

    var state by mutableStateOf(SheldonState())
        private set

    fun updatePermission(hasAccess: Boolean, hasFullAccess: Boolean) {
        state = state.copy(
            hasAccess = hasAccess,
            hasFullAccess = hasFullAccess
        )
    }

    fun refresh(context: Context, hasFullAccess: Boolean) {
        state = state.copy(isLoading = true, hasFullAccess = hasFullAccess, message = null)
        viewModelScope.launch {
            runCatching {
                repository.loadImages(context.applicationContext)
            }.onSuccess { images ->
                state = state.copy(
                    items = images,
                    selectedIds = emptySet(),
                    isLoading = false,
                    hasAccess = true,
                    hasFullAccess = hasFullAccess,
                    message = null
                )
            }.onFailure { error ->
                state = state.copy(
                    isLoading = false,
                    message = error.message ?: "Impossibile leggere la galleria."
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
}
