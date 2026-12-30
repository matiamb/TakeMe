package com.gfreeman.takeme.home.view.map

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.gfreeman.takeme.R
import com.gfreeman.takeme.home.model.map.Place
import com.gfreeman.takeme.home.viewmodel.map.ArrivedToDestinationUiState
import com.gfreeman.takeme.home.viewmodel.map.ArrivedToDestinationViewModel

/**
 * ArrivedToDestinationScreen Composable.
 *
 * LOTTIE COMPOSE & ALERTDIALOG:
 * Demonstrates lottie-compose for vector animations and Compose AlertDialog for dialog prompts.
 */
@Composable
fun ArrivedToDestinationScreen(
    viewModel: ArrivedToDestinationViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Observe info or error messages
    LaunchedEffect(uiState.userMessageRes, uiState.errorMessageRes) {
        uiState.userMessageRes?.let { msgRes ->
            Toast.makeText(context, msgRes, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
        uiState.errorMessageRes?.let { msgRes ->
            Toast.makeText(context, msgRes, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
    }

    if (uiState.showNameDialog) {
        SaveFavoriteDialog(
            onDismissDialog = { viewModel.dismissDialog() },
            onSaveFavorite = { viewModel.saveFavoriteWithCustomName() },
            onStartNameChanged = { startInput ->
                viewModel.onStartPointNameChanged(startInput)
            },
            onFinishNameChanged = {finishInput ->
                viewModel.onDestinationNameChanged(finishInput)
            },
            uiState = uiState
        )
    }

    Scaffold { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Lottie Celebration Animation
            val composition by rememberLottieComposition(
                LottieCompositionSpec.RawRes(R.raw.arrived_destination)
            )
            LottieAnimation(
                composition = composition,
                iterations = LottieConstants.IterateForever,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Congratulations Title
            Text(
                text = stringResource(R.string.arrived_congratulations_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Route Summary Card
            ArrivedRouteCard(
                startPlace = uiState.startPlace,
                finishPlace = uiState.finishPlace,
                isFavorite = uiState.isFavorite,
                isSavingFavorite = uiState.isSavingFavorite,
                onFavoriteToggle = { viewModel.toggleFavoriteClick() }
            )
        }
    }
}

/**
 * Route Card component showing starting & destination locations.
 */
@Composable
fun ArrivedRouteCard(
    startPlace: Place?,
    finishPlace: Place?,
    isFavorite: Boolean,
    isSavingFavorite: Boolean,
    onFavoriteToggle: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                // Start Location
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Place,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val defaultStartLocation = stringResource(R.string.arrived_default_start_location)
                    Text(
                        text = startPlace?.displayName?.ifEmpty { defaultStartLocation } ?: defaultStartLocation,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Destination Location
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = finishPlace?.displayName?.split(",")?.take(3)?.joinToString(",")
                            ?: stringResource(R.string.arrived_default_destination),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Favorite Toggle Button
            IconButton(
                onClick = onFavoriteToggle,
                enabled = !isSavingFavorite
            ) {
                if (isSavingFavorite) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = stringResource(R.string.arrived_save_favorite_cd),
                        tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}
@Composable
fun SaveFavoriteDialog(
    onDismissDialog: () -> Unit,
    onSaveFavorite: () -> Unit,
    onStartNameChanged: (String) -> Unit,
    onFinishNameChanged: (String) -> Unit,
    uiState: ArrivedToDestinationUiState
){
    AlertDialog(
        onDismissRequest = onDismissDialog,
        title = { Text(stringResource(R.string.arrived_save_dialog_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = uiState.startPointNameInput,
                    onValueChange = { onStartNameChanged(it) },
                    label = { Text(stringResource(R.string.arrived_save_dialog_start_label)) },
                    placeholder = {
                        Text(
                            text = uiState.startPlace?.displayName ?: ""
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = uiState.destinationNameInput,
                    onValueChange = { onFinishNameChanged(it) },
                    label = { Text(stringResource(R.string.arrived_save_dialog_destination_label)) },
                    placeholder = {
                        Text(
                            text = formatPlaceInput(uiState.finishPlace?.displayName),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

        },
        confirmButton = {
            TextButton(onClick = onSaveFavorite) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissDialog) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
private fun formatPlaceInput(displayName: String?): String =
    displayName
        ?.split(",")
        ?.take(3)
        ?.joinToString(",")
        ?.trim()
        .orEmpty()
