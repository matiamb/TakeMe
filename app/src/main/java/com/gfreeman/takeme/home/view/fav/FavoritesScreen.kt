package com.gfreeman.takeme.home.view.fav

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gfreeman.takeme.R
import com.gfreeman.takeme.home.model.favs.FavoriteItem
import com.gfreeman.takeme.home.model.map.Place
import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.model.map.formatPlaceDisplayName
import com.gfreeman.takeme.home.viewmodel.favs.FavoriteFilter
import com.gfreeman.takeme.home.viewmodel.favs.FavoritesUiState
import com.gfreeman.takeme.home.viewmodel.favs.FavoritesViewModel
import com.gfreeman.takeme.ui.theme.TakeMeTheme

/**
 * FavoritesScreen Composable.
 *
 * WHY LAZYCOLUMN OVER RECYCLERVIEW:
 * 1. No ViewHolders or Adapters needed—Compose automatically recycles & composes items efficiently.
 * 2. Declarative: List updates automatically when the uiState changes.
 */
@Composable
fun FavoritesScreen(
    viewModel: FavoritesViewModel,
    onFavoriteClick: (FavoriteItem) -> Unit
) {
    // Collect StateFlow as Compose State with Lifecycle awareness (stops observing when UI is stopped)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    FavoritesContent(
        uiState = uiState,
        onFavoriteClick = onFavoriteClick,
        onDeleteClick = { favorite: FavoriteItem -> viewModel.deleteFavorite(favorite) },
        onFilterSelected = { filter -> viewModel.selectFilter(filter) }
    )
}

@Composable
fun FavoritesContent(
    uiState: FavoritesUiState,
    onFavoriteClick: (FavoriteItem) -> Unit,
    onDeleteClick: (FavoriteItem) -> Unit,
    onFilterSelected: (FavoriteFilter) -> Unit
) {
    when {
        uiState.isLoading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        uiState.allFavorites.isEmpty() -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.favorites_empty_message),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        else -> {
            Column(modifier = Modifier.fillMaxSize()) {
                FavoriteFilterRow(
                    selectedFilter = uiState.selectedFilter,
                    onFilterSelected = onFilterSelected
                )

                if (uiState.filteredFavorites.isEmpty()) {
                    val emptyMessageRes = when (uiState.selectedFilter) {
                        FavoriteFilter.ALL -> R.string.favorites_empty_message
                        FavoriteFilter.DESTINATIONS -> R.string.favorites_empty_destinations_message
                        FavoriteFilter.ROUTES -> R.string.favorites_empty_routes_message
                    }
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(emptyMessageRes),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    // LazyColumn is the Compose equivalent of RecyclerView
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = uiState.filteredFavorites,
                            key = { favorite -> favorite.id }
                        ) { favorite ->
                            when (favorite) {
                                is FavoriteItem.Route -> {
                                    FavoriteRouteCard(
                                        route = favorite,
                                        onClick = { onFavoriteClick(favorite) },
                                        onDeleteClick = { onDeleteClick(favorite) }
                                    )
                                }
                                is FavoriteItem.Destination -> {
                                    FavoriteDestinationCard(
                                        destination = favorite,
                                        onClick = { onFavoriteClick(favorite) },
                                        onDeleteClick = { onDeleteClick(favorite) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteFilterRow(
    selectedFilter: FavoriteFilter,
    onFilterSelected: (FavoriteFilter) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selectedFilter == FavoriteFilter.ALL,
            onClick = { onFilterSelected(FavoriteFilter.ALL) },
            label = { Text(stringResource(R.string.favorites_filter_all)) }
        )
        FilterChip(
            selected = selectedFilter == FavoriteFilter.DESTINATIONS,
            onClick = { onFilterSelected(FavoriteFilter.DESTINATIONS) },
            label = { Text(stringResource(R.string.favorites_filter_destinations)) }
        )
        FilterChip(
            selected = selectedFilter == FavoriteFilter.ROUTES,
            onClick = { onFilterSelected(FavoriteFilter.ROUTES) },
            label = { Text(stringResource(R.string.favorites_filter_routes)) }
        )
    }
}

/**
 * Reusable Card component replacing card_save_fav_route.xml.
 */
@Composable
fun FavoriteRouteCard(
    route: FavoriteItem.Route,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                // Start Location
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Place,
                        contentDescription = stringResource(R.string.favorites_start_location_cd),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = route.startPlace.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Destination Location
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = stringResource(R.string.favorites_destination_cd),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatPlaceDisplayName(route.destinationPlace.displayName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (route.date.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = route.date,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            // Favorite/Delete Button
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = stringResource(R.string.favorites_remove_cd),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun FavoriteDestinationCard(
    destination: FavoriteItem.Destination,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = stringResource(R.string.favorites_destination_cd),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatPlaceDisplayName(destination.destinationPlace.displayName),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_my_location_24),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.favorites_from_current_location),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (destination.date.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = destination.date,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = stringResource(R.string.favorites_remove_cd),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FavoriteDestinationCardPreview() {
    TakeMeTheme {
        FavoriteDestinationCard(
            destination = FavoriteItem.Destination(
                id = "preview-destination-1",
                destinationPlace = Place(
                    displayName = "Obelisco, Av. 9 de Julio, Buenos Aires, Argentina",
                    point = Point(latitude = -34.6037, longitude = -58.3816)
                ),
                date = "30-12-2026"
            ),
            onClick = {},
            onDeleteClick = {}
        )
    }
}
