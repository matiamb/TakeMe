package com.gfreeman.takeme.home.viewmodel.favs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gfreeman.takeme.home.model.favs.FavoriteItem
import com.gfreeman.takeme.home.model.favs.FavoriteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class FavoriteFilter {
    ALL,
    DESTINATIONS,
    ROUTES
}

/**
 * UI State representing the state of the Favorites Screen.
 * In Compose, UI is driven by immutable State data classes.
 */
data class FavoritesUiState(
    val isLoading: Boolean = true,
    val allFavorites: List<FavoriteItem> = emptyList(),
    val selectedFilter: FavoriteFilter = FavoriteFilter.ALL
) {
    val filteredFavorites: List<FavoriteItem>
        get() = when (selectedFilter) {
            FavoriteFilter.ALL -> allFavorites
            FavoriteFilter.DESTINATIONS -> allFavorites.filterIsInstance<FavoriteItem.Destination>()
            FavoriteFilter.ROUTES -> allFavorites.filterIsInstance<FavoriteItem.Route>()
        }
}

/**
 * HiltViewModel for Favorites.
 *
 * WHY HILT & MVVM:
 * 1. @HiltViewModel injects FavoriteRepository automatically without needing Application Context in constructor.
 * 2. Extends clean ViewModel instead of AndroidViewModel.
 * 3. Reactive StateFlow emitted to Compose UI.
 */
@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val repository: FavoriteRepository
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(FavoriteFilter.ALL)

    val uiState: StateFlow<FavoritesUiState> = combine(
        repository.observeFavorites(),
        selectedFilter
    ) { favorites, filter ->
        FavoritesUiState(
            isLoading = false,
            allFavorites = favorites,
            selectedFilter = filter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = FavoritesUiState(isLoading = true)
    )

    fun selectFilter(filter: FavoriteFilter) {
        selectedFilter.value = filter
    }

    /**
     * Deletes a favorite item from Repository and updates the UI state.
     */
    fun deleteFavorite(favorite: FavoriteItem) {
        viewModelScope.launch {
            repository.deleteFavorite(favorite.id)
        }
    }
}
