package com.gfreeman.takeme.home.viewmodel.map

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gfreeman.takeme.R
import com.gfreeman.takeme.home.model.favs.FavoriteItem
import com.gfreeman.takeme.home.model.favs.FavoriteRepository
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

enum class ArrivedFavoriteType {
    ROUTE,
    DESTINATION
}

/**
 * Immutable UI State for ArrivedToDestinationScreen.
 */
data class ArrivedToDestinationUiState(
    val startPlace: Place? = null,
    val finishPlace: Place? = null,
    val isFavorite: Boolean = false,
    val isSavingFavorite: Boolean = false,
    val showNameDialog: Boolean = false,
    val selectedFavoriteType: ArrivedFavoriteType = ArrivedFavoriteType.ROUTE,
    val startPointNameInput: String = "",
    val destinationNameInput: String = "",
    @StringRes val userMessageRes: Int? = null,
    @StringRes val errorMessageRes: Int? = null
) {
    val canSaveFullRoute: Boolean
        get() = startPlace != null
}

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
    private var savedFavoriteType: ArrivedFavoriteType? = null

    fun setPlaces(start: Place?, finish: Place?) {
        savedFavoriteId = null
        savedFavoriteType = null
        val defaultType = if (start != null) {
            ArrivedFavoriteType.ROUTE
        } else {
            ArrivedFavoriteType.DESTINATION
        }
        _uiState.update {
            it.copy(
                startPlace = start,
                finishPlace = finish,
                isFavorite = false,
                isSavingFavorite = false,
                selectedFavoriteType = defaultType,
                startPointNameInput = "",
                destinationNameInput = ""
            )
        }
    }

    fun onStartPointNameChanged(name: String) {
        _uiState.update { it.copy(startPointNameInput = name) }
    }

    fun onFavoriteTypeSelected(type: ArrivedFavoriteType) {
        if (type == ArrivedFavoriteType.ROUTE && _uiState.value.startPlace == null) return
        _uiState.update { it.copy(selectedFavoriteType = type) }
    }

    fun toggleFavoriteClick() {
        if (_uiState.value.isSavingFavorite) return
        val currentStart = _uiState.value.startPlace
        val currentFinish = _uiState.value.finishPlace
        val newFavState = !_uiState.value.isFavorite

        if (newFavState) {
            if (currentFinish == null) {
                _uiState.update { it.copy(errorMessageRes = R.string.arrived_error_missing_places) }
                return
            }
            val defaultType = if (currentStart != null) {
                ArrivedFavoriteType.ROUTE
            } else {
                ArrivedFavoriteType.DESTINATION
            }
            _uiState.update {
                it.copy(
                    showNameDialog = true,
                    selectedFavoriteType = defaultType,
                    startPointNameInput = "",
                    destinationNameInput = ""
                )
            }
            return
        }

        deleteSavedFavorite()
    }

    fun saveFavoriteWithCustomName() {
        val state = _uiState.value
        if (state.isSavingFavorite) return
        val currentFinish = state.finishPlace ?: return
        val updatedFinish = currentFinish.copy(
            displayName = state.destinationNameInput.trim().ifEmpty { currentFinish.displayName }
        )

        val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
        val currentDate = dateFormat.format(Date())

        when (state.selectedFavoriteType) {
            ArrivedFavoriteType.ROUTE -> {
                val currentStart = state.startPlace ?: return
                val updatedStart = currentStart.copy(
                    displayName = state.startPointNameInput.trim().ifEmpty { currentStart.displayName }
                )
                _uiState.update {
                    it.copy(
                        startPlace = updatedStart,
                        finishPlace = updatedFinish,
                        showNameDialog = false
                    )
                }
                saveFavorite(
                    favorite = FavoriteItem.Route(
                        startPlace = updatedStart,
                        destinationPlace = updatedFinish,
                        date = currentDate
                    ),
                    type = ArrivedFavoriteType.ROUTE
                )
            }
            ArrivedFavoriteType.DESTINATION -> {
                _uiState.update {
                    it.copy(
                        finishPlace = updatedFinish,
                        showNameDialog = false
                    )
                }
                saveFavorite(
                    favorite = FavoriteItem.Destination(
                        destinationPlace = updatedFinish,
                        date = currentDate
                    ),
                    type = ArrivedFavoriteType.DESTINATION
                )
            }
        }
    }

    fun dismissDialog() {
        _uiState.update { it.copy(showNameDialog = false, isFavorite = false) }
    }

    private fun saveFavorite(favorite: FavoriteItem, type: ArrivedFavoriteType) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingFavorite = true) }
            try {
                val resultId = favoriteRepository.saveFavorite(favorite)
                if (resultId != null) {
                    savedFavoriteId = resultId
                    savedFavoriteType = type
                    val successMessageRes = when (type) {
                        ArrivedFavoriteType.ROUTE -> R.string.arrived_favorite_saved_message
                        ArrivedFavoriteType.DESTINATION -> R.string.favorite_destination_saved_message
                    }
                    _uiState.update {
                        it.copy(
                            isFavorite = true,
                            userMessageRes = successMessageRes
                        )
                    }
                } else {
                    val errorMessageRes = when (type) {
                        ArrivedFavoriteType.ROUTE -> R.string.arrived_error_save_favorite
                        ArrivedFavoriteType.DESTINATION -> R.string.favorite_destination_save_error
                    }
                    _uiState.update {
                        it.copy(
                            isFavorite = false,
                            errorMessageRes = errorMessageRes
                        )
                    }
                }
            } finally {
                _uiState.update { it.copy(isSavingFavorite = false) }
            }
        }
    }

    private fun deleteSavedFavorite() {
        val idToDelete = savedFavoriteId ?: return
        val typeToDelete = savedFavoriteType ?: ArrivedFavoriteType.ROUTE
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingFavorite = true) }
            try {
                val result = favoriteRepository.deleteFavorite(idToDelete)
                if (result == ResultOk) {
                    savedFavoriteId = null
                    savedFavoriteType = null
                    val removedMessageRes = when (typeToDelete) {
                        ArrivedFavoriteType.ROUTE -> R.string.arrived_favorite_removed_message
                        ArrivedFavoriteType.DESTINATION -> R.string.favorite_destination_removed_message
                    }
                    _uiState.update {
                        it.copy(
                            isFavorite = false,
                            userMessageRes = removedMessageRes
                        )
                    }
                } else if (result == ResultError) {
                    val errorMessageRes = when (typeToDelete) {
                        ArrivedFavoriteType.ROUTE -> R.string.arrived_error_remove_favorite
                        ArrivedFavoriteType.DESTINATION -> R.string.favorite_destination_remove_error
                    }
                    _uiState.update {
                        it.copy(
                            isFavorite = true,
                            errorMessageRes = errorMessageRes
                        )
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
