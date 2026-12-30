package com.gfreeman.takeme.home.viewmodel.map

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gfreeman.takeme.R
import com.gfreeman.takeme.home.model.favs.FavoriteRepository
import com.gfreeman.takeme.home.model.favs.FavoriteRoute
import com.gfreeman.takeme.home.model.favs.ResultError
import com.gfreeman.takeme.home.model.favs.ResultOk
import com.gfreeman.takeme.home.model.map.Place
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * Immutable UI State for ArrivedToDestinationScreen.
 */
data class ArrivedToDestinationUiState(
    val startPlace: Place? = null,
    val finishPlace: Place? = null,
    val isFavorite: Boolean = false,
    val isSavingFavorite: Boolean = false,
    val showNameDialog: Boolean = false,
    val startPointNameInput: String = "",
    val destinationNameInput: String = "",
    @StringRes val userMessageRes: Int? = null,
    @StringRes val errorMessageRes: Int? = null
)

/**
 * HiltViewModel for ArrivedToDestinationScreen.
 */
@HiltViewModel
class ArrivedToDestinationViewModel @Inject constructor(
    private val favoriteRepository: FavoriteRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ArrivedToDestinationUiState())
    val uiState: StateFlow<ArrivedToDestinationUiState> = _uiState.asStateFlow()
    private var savedFavoriteId: String? = null

    fun setPlaces(start: Place?, finish: Place?) {
        savedFavoriteId = null
        _uiState.update {
            it.copy(
                startPlace = start,
                finishPlace = finish,
                isFavorite = false,
                isSavingFavorite = false,
                startPointNameInput = "",
                destinationNameInput = ""
            )
        }
    }

    fun onStartPointNameChanged(name: String) {
        _uiState.update { it.copy(startPointNameInput = name) }
    }

    fun toggleFavoriteClick() {
        if (_uiState.value.isSavingFavorite) return
        val currentStart = _uiState.value.startPlace
        val currentFinish = _uiState.value.finishPlace
        val newFavState = !_uiState.value.isFavorite

        if (currentStart == null || currentFinish == null) {
            _uiState.update { it.copy(errorMessageRes = R.string.arrived_error_missing_places) }
            return
        }

        if (newFavState) {
            _uiState.update {
                it.copy(
                    showNameDialog = true,
                    startPointNameInput = "",
                    destinationNameInput = ""
                )
            }
            return
        }

        saveOrDeleteFavorite(currentStart, currentFinish, newFavState)
    }

    fun saveFavoriteWithCustomName() {
        if (_uiState.value.isSavingFavorite) return
        val customStartName = _uiState.value.startPointNameInput.trim()
        val customFinishName = _uiState.value.destinationNameInput.trim()
        val currentStart = _uiState.value.startPlace
        val currentFinish = _uiState.value.finishPlace

        if (currentStart == null || currentFinish == null) return

        val updatedStart = currentStart.copy(
            displayName = customStartName.ifEmpty { currentStart.displayName }
        )
        val updatedFinish = currentFinish.copy(
            displayName = customFinishName.ifEmpty { currentFinish.displayName }
        )

        _uiState.update {
            it.copy(
                startPlace = updatedStart,
                finishPlace = updatedFinish,
                showNameDialog = false
            )
        }
        saveOrDeleteFavorite(updatedStart, updatedFinish, true)
    }

    fun dismissDialog() {
        _uiState.update { it.copy(showNameDialog = false, isFavorite = false) }
    }

    private fun saveOrDeleteFavorite(start: Place, finish: Place, isFav: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingFavorite = true) }
            try {
                if (isFav) {
                    val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
                    val currentDate = dateFormat.format(Date())
                    val resultId = favoriteRepository.saveFavoriteRoute(
                        FavoriteRoute(
                            startPlace = start,
                            destinationPlace = finish,
                            date = currentDate
                        )
                    )
                    if (resultId != null) {
                        savedFavoriteId = resultId
                        _uiState.update {
                            it.copy(
                                isFavorite = true,
                                userMessageRes = R.string.arrived_favorite_saved_message
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isFavorite = false,
                                errorMessageRes = R.string.arrived_error_save_favorite
                            )
                        }
                    }
                } else {
                    val idToDelete = savedFavoriteId ?: return@launch
                    val result = favoriteRepository.deleteFavoriteRoute(idToDelete)
                    if (result == ResultOk) {
                        savedFavoriteId = null
                        _uiState.update {
                            it.copy(
                                isFavorite = false,
                                userMessageRes = R.string.arrived_favorite_removed_message
                            )
                        }
                    } else if (result == ResultError) {
                        _uiState.update {
                            it.copy(
                                isFavorite = true,
                                errorMessageRes = R.string.arrived_error_remove_favorite
                            )
                        }
                    }
                }
            } finally {
                _uiState.update { it.copy(isSavingFavorite = false) }
            }
        }
    }
    fun clearMessages() {
        _uiState.update { it.copy(userMessageRes = null, errorMessageRes = null) }
    }
    fun onDestinationNameChanged(name: String) {
        _uiState.update { it.copy(destinationNameInput = name) }
    }
}
