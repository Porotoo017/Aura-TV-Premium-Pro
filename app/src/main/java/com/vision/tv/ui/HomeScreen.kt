package com.vision.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.vision.tv.data.model.Channel
import com.vision.tv.data.model.TmdbCatalogEntity
import com.vision.tv.data.remote.ArchiveItem
import com.vision.tv.data.remote.WatchProvider
import com.vision.tv.ui.home.HomeViewModel
import com.vision.tv.ui.sports.SportsScreen
import com.vision.tv.ui.theme.VisionColors

enum class AuraSection(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Rounded.Home),
    ARCHIVE_MOVIES("Cine Gratis", Icons.Rounded.Movie),
    ARCHIVE_SERIES("Series Completas", Icons.Rounded.Tv),
    LIVE("En Vivo AR", Icons.Rounded.LiveTv),
    MOVIES("Estrenos / Plataformas", Icons.Rounded.Movie),
    SERIES("Series / Plataformas", Icons.Rounded.Tv),
    NEWS("Noticias", Icons.Rounded.Newspaper),
    SPORTS("Deportes", Icons.Rounded.SportsSoccer),
    FAVORITES("Favoritos", Icons.Rounded.Favorite)
}

private fun Channel.matchesCategory(vararg keys: String): Boolean {
    val g = group.orEmpty().lowercase()
    return keys.any { g.contains(it) }
}

@Composable
fun HomeScreen(
    onChannelClick: (List<Channel>, Int) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel
) {
    val state by viewModel.state.collectAsState()
    val activeSection = remember(state.activeSectionName) {
        AuraSection.entries.firstOrNull { it.name == state.activeSectionName } ?: AuraSection.HOME
    }
    val query = state.searchQuery.trim()
    val isGlobalSearchActive = query.length >= 2
    val isSportsCompact = activeSection == AuraSection.SPORTS
    var selectedMedia by remember { mutableStateOf<TmdbCatalogEntity?>(null) }

    val matchingChannels = remember(state.channels, query) {
        if (query.isBlank()) state.channels else state.channels.filter {
            it.name.contains(query, ignoreCase = true) || it.group.orEmpty().contains(query, ignoreCase = true)
        }
    }

    val sectionChannels = remember(matchingChannels, activeSection, state.favoriteIds) {
        when (activeSection) {
            AuraSection.HOME, AuraSection.LIVE -> matchingChannels
            AuraSection.ARCHIVE_MOVIES, AuraSection.ARCHIVE_SERIES -> emptyList()
            AuraSection.NEWS -> matchingChannels.filter { it.matchesCategory("news", "noticia") }
            AuraSection.SPORTS -> matchingChannels.filter { it.matchesCategory("sport", "deporte") }
            AuraSection.FAVORITES -> matchingChannels.filter { state.favoriteIds.contains(it.id) }
            AuraSection.MOVIES -> matchingChannels.filter { it.matchesCategory("movie", "cine", "película", "pelicula") }
            AuraSection.SERIES -> matchingChannels.filter { it.matchesCategory("series", "entertainment", "streaming", "cultura", "infantil") }
        }
    }

    val combinedSearchTitles = remember(state.searchResults, state.movies, state.series, query) {
        if (!isGlobalSearchActive) {
            emptyList()
        } else {
            val localMatches = (state.movies + state.series).filter {
                it.title.contains(query, ignoreCase = true) || it.overview.contains(query, ignoreCase = true)
            }
            (state.searchResults + localMatches).distinctBy { "${it.mediaType}_${it.id}" }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VisionColors.Background)
    ) {
        // Header compacto
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (isSportsCompact) 4.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(if (isSportsCompact) 30.dp else 36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(VisionColors.Primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LiveTv,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(if (isSportsCompact) 17.dp else 20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "AURA TV",
                        color = VisionColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = "${state.channels.size} canales · ${state.movies.size} pelis · ${state.series.size} series",
                        color = VisionColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.refreshCatalog(forceRefresh = true) }) {
                    if (state.isPreloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = VisionColors.Gold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Actualizar",
                            tint = VisionColors.TextPrimary
                        )
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Ajustes",
                        tint = VisionColors.TextPrimary
                    )
                }
            }
        }

        // Buscador global en vivo (TODOS los títulos de TMDB + canales AR; compacto en Deportes)
        if (isSportsCompact) {
            var searchFocused by remember { mutableStateOf(false) }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (searchFocused) VisionColors.SurfaceElevated else VisionColors.Surface,
                border = BorderStroke(1.dp, if (searchFocused) VisionColors.Gold else VisionColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(34.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = VisionColors.Gold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (state.searchQuery.isEmpty()) {
                            Text(
                                text = "Buscar partido, equipo o liga...",
                                color = VisionColors.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = state.searchQuery,
                            onValueChange = { viewModel.updateSearchQuery(it) },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
                            cursorBrush = SolidColor(VisionColors.Gold),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { searchFocused = it.isFocused }
                        )
                    }
                    if (state.searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Limpiar",
                            tint = VisionColors.TextSecondary,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { viewModel.updateSearchQuery("") }
                        )
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { viewModel.updateSearchQuery(it) },
                placeholder = {
                    Text(
                        "Buscar cualquier película, serie o canal...",
                        color = VisionColors.TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = VisionColors.Gold) },
                trailingIcon = when {
                    state.isSearching -> {
                        {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = VisionColors.Gold
                            )
                        }
                    }
                    state.searchQuery.isNotEmpty() -> {
                        {
                            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Limpiar", tint = VisionColors.TextSecondary)
                            }
                        }
                    }
                    else -> null
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VisionColors.Gold,
                    unfocusedBorderColor = VisionColors.Border,
                    focusedContainerColor = VisionColors.SurfaceElevated,
                    unfocusedContainerColor = VisionColors.Surface,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )
        }

        Spacer(modifier = Modifier.height(if (isSportsCompact) 4.dp else 10.dp))

        // Pestañas horizontales
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AuraSection.entries) { section ->
                val selected = !isGlobalSearchActive && activeSection == section
                FilterChip(
                    selected = selected,
                    onClick = {
                        viewModel.updateSearchQuery("")
                        viewModel.selectSection(section.name)
                    },
                    label = {
                        Text(
                            text = section.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = section.icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VisionColors.Primary,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White,
                        containerColor = VisionColors.SurfaceCard,
                        labelColor = VisionColors.TextSecondary,
                        iconColor = VisionColors.TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = if (selected) VisionColors.Primary else VisionColors.Border
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(if (isSportsCompact) 2.dp else 10.dp))

        // Contenido principal
        when {
            isGlobalSearchActive && activeSection != AuraSection.ARCHIVE_MOVIES && activeSection != AuraSection.ARCHIVE_SERIES && activeSection != AuraSection.SPORTS -> {
                val combinedArchive = (state.archiveSearchMovies + state.archiveSearchSeries).distinctBy { it.identifier }
                GlobalSearchResultsView(
                    query = query,
                    isSearching = state.isSearching,
                    channels = matchingChannels,
                    archiveItems = combinedArchive,
                    titles = combinedSearchTitles,
                    favoriteIds = state.favoriteIds,
                    onChannelPlay = { idx -> onChannelClick(matchingChannels, idx) },
                    onArchiveClick = { item ->
                        viewModel.playArchiveItem(item, "Internet Archive") { ch ->
                            onChannelClick(listOf(ch), 0)
                        }
                    },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onSelectMedia = { selectedMedia = it }
                )
            }

            state.isLoading && state.channels.isEmpty() && state.movies.isEmpty() && state.archiveMovies.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = VisionColors.Gold)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Cargando canales, películas y series...", color = VisionColors.TextSecondary, fontSize = 14.sp)
                    }
                }
            }

            activeSection == AuraSection.HOME -> {
                HomeOverviewContent(
                    archiveMovies = state.archiveMovies,
                    archiveSeries = state.archiveSeries,
                    onArchiveMovieClick = { item ->
                        viewModel.playArchiveItem(item, "Cine Gratis") { ch ->
                            onChannelClick(listOf(ch), 0)
                        }
                    },
                    onArchiveSeriesClick = { item ->
                        viewModel.playArchiveItem(item, "Series Completas") { ch ->
                            onChannelClick(listOf(ch), 0)
                        }
                    },
                    onSeeAllArchiveMovies = { viewModel.selectSection(AuraSection.ARCHIVE_MOVIES.name) },
                    onSeeAllArchiveSeries = { viewModel.selectSection(AuraSection.ARCHIVE_SERIES.name) },
                    channels = sectionChannels,
                    movies = state.movies,
                    series = state.series,
                    favoriteIds = state.favoriteIds,
                    error = state.error,
                    onChannelPlay = { idx -> onChannelClick(sectionChannels, idx) },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onSelectMedia = { selectedMedia = it },
                    onSeeAllChannels = { viewModel.selectSection(AuraSection.LIVE.name) },
                    onSeeAllMovies = { viewModel.selectSection(AuraSection.MOVIES.name) },
                    onSeeAllSeries = { viewModel.selectSection(AuraSection.SERIES.name) },
                    onRetry = { viewModel.refreshCatalog(forceRefresh = true) }
                )
            }

            activeSection == AuraSection.ARCHIVE_MOVIES -> {
                val displayMovies = if (isGlobalSearchActive) state.archiveSearchMovies else state.archiveMovies
                if ((isGlobalSearchActive && state.isSearching) || (!isGlobalSearchActive && state.isLoadingArchiveMovies && displayMovies.isEmpty())) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = VisionColors.Gold)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                if (isGlobalSearchActive) "Buscando '$query' en Internet Archive..."
                                else "Cargando películas completas de Internet Archive...",
                                color = VisionColors.TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else if (displayMovies.isEmpty()) {
                    EmptySectionState(
                        message = if (isGlobalSearchActive) {
                            "No encontramos películas gratis en Internet Archive para '$query'."
                        } else {
                            "No se pudieron cargar películas de Internet Archive. Tocá Actualizar para reintentar."
                        },
                        onRetry = {
                            if (isGlobalSearchActive) viewModel.updateSearchQuery(query)
                            else viewModel.refreshCatalog(forceRefresh = true)
                        }
                    )
                } else {
                    ArchiveGridSection(
                        headerText = if (isGlobalSearchActive) {
                            "Cine Gratis · Internet Archive: '$query' (${displayMovies.size})"
                        } else {
                            "Cine Gratis · Internet Archive (${displayMovies.size})"
                        },
                        items = displayMovies,
                        isLoadingMore = !isGlobalSearchActive && state.isLoadingMoreArchiveMovies,
                        showLoadMore = !isGlobalSearchActive,
                        onLoadMore = { viewModel.loadMoreArchiveMovies() },
                        onSelect = { item ->
                            viewModel.playArchiveItem(item, "Cine Gratis") { ch ->
                                onChannelClick(listOf(ch), 0)
                            }
                        }
                    )
                }
            }

            activeSection == AuraSection.ARCHIVE_SERIES -> {
                val displaySeries = if (isGlobalSearchActive) state.archiveSearchSeries else state.archiveSeries
                if ((isGlobalSearchActive && state.isSearching) || (!isGlobalSearchActive && state.isLoadingArchiveSeries && displaySeries.isEmpty())) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = VisionColors.Gold)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                if (isGlobalSearchActive) "Buscando '$query' en Internet Archive..."
                                else "Cargando series completas de Internet Archive...",
                                color = VisionColors.TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else if (displaySeries.isEmpty()) {
                    EmptySectionState(
                        message = if (isGlobalSearchActive) {
                            "No encontramos series gratis en Internet Archive para '$query'."
                        } else {
                            "No se pudieron cargar series de Internet Archive. Tocá Actualizar para reintentar."
                        },
                        onRetry = {
                            if (isGlobalSearchActive) viewModel.updateSearchQuery(query)
                            else viewModel.refreshCatalog(forceRefresh = true)
                        }
                    )
                } else {
                    ArchiveGridSection(
                        headerText = if (isGlobalSearchActive) {
                            "Series Completas · Internet Archive: '$query' (${displaySeries.size})"
                        } else {
                            "Series Completas · Internet Archive (${displaySeries.size})"
                        },
                        items = displaySeries,
                        isLoadingMore = !isGlobalSearchActive && state.isLoadingMoreArchiveSeries,
                        showLoadMore = !isGlobalSearchActive,
                        onLoadMore = { viewModel.loadMoreArchiveSeries() },
                        onSelect = { item ->
                            viewModel.playArchiveItem(item, "Series Completas") { ch ->
                                onChannelClick(listOf(ch), 0)
                            }
                        }
                    )
                }
            }

            activeSection == AuraSection.MOVIES -> {
                if (state.movies.isEmpty()) {
                    EmptySectionState(
                        message = "Aún no hay películas cargadas. Verificá tu conexión y tocá Actualizar.",
                        onRetry = { viewModel.refreshCatalog(forceRefresh = true) }
                    )
                } else {
                    TmdbGridSection(
                        headerText = "Estrenos / Plataformas (info) · ${state.movies.size} títulos",
                        items = state.movies,
                        isLoadingMore = state.isLoadingMoreMovies,
                        onLoadMore = { viewModel.loadMoreMovies() },
                        onSelect = { selectedMedia = it }
                    )
                }
            }

            activeSection == AuraSection.SERIES -> {
                if (state.series.isEmpty()) {
                    EmptySectionState(
                        message = "Aún no hay series cargadas. Verificá tu conexión y tocá Actualizar.",
                        onRetry = { viewModel.refreshCatalog(forceRefresh = true) }
                    )
                } else {
                    TmdbGridSection(
                        headerText = "Series / Plataformas (info) · ${state.series.size} títulos",
                        items = state.series,
                        isLoadingMore = state.isLoadingMoreSeries,
                        onLoadMore = { viewModel.loadMoreSeries() },
                        onSelect = { selectedMedia = it }
                    )
                }
            }

            activeSection == AuraSection.SPORTS -> {
                SportsScreen(
                    events = state.sportsEvents,
                    isLoading = state.isLoadingSports,
                    error = state.sportsError,
                    disclaimerAccepted = state.sportsDisclaimerAccepted,
                    allChannels = state.channels,
                    customSportsChannels = state.sportsCustomChannels,
                    searchQuery = query,
                    serverHealthVersion = state.sportsServerHealthVersion,
                    matchChannels = { ev -> viewModel.matchingLiveChannelsForSport(ev) },
                    getOrderedSources = { ev -> viewModel.orderedSourcesForSport(ev) },
                    getServerHealth = { eventId, url -> viewModel.serverHealthForSport(eventId, url) },
                    getLastWorkingUrl = { eventId -> viewModel.lastWorkingServerUrlForSport(eventId) },
                    areAllServersFailed = { ev -> viewModel.allServersFailedForSport(ev) },
                    onAcceptDisclaimer = { viewModel.acceptSportsDisclaimer() },
                    onRefresh = { viewModel.loadSportsEvents(forceRefresh = true) },
                    onPlayChannel = onChannelClick,
                    onOpenSettings = onOpenSettings
                )
            }

            else -> {
                if (sectionChannels.isEmpty()) {
                    EmptySectionState(
                        message = if (activeSection == AuraSection.FAVORITES) {
                            "Todavía no agregaste canales favoritos."
                        } else {
                            "No se encontraron canales en esta categoría."
                        },
                        onRetry = { viewModel.refreshCatalog(forceRefresh = true) }
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 148.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(sectionChannels) { index, channel ->
                            ChannelCard(
                                channel = channel,
                                isFavorite = state.favoriteIds.contains(channel.id),
                                onClick = { onChannelClick(sectionChannels, index) },
                                onToggleFavorite = { viewModel.toggleFavorite(channel.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedMedia?.let { item ->
        LaunchedEffect(item.id, item.mediaType) {
            viewModel.loadMediaDetails(item)
        }
        MediaDetailsDialog(
            item = item,
            imdbRating = state.selectedImdbRating ?: item.imdbRating,
            providersAr = state.selectedProvidersAr,
            isLoadingDetails = state.isLoadingDetails,
            onSearchFreeInArchive = {
                val providersSnapshot = state.selectedProvidersAr
                selectedMedia = null
                viewModel.clearSelectedMediaDetails()
                viewModel.searchAndPlayInArchive(item, providersSnapshot) { ch ->
                    onChannelClick(listOf(ch), 0)
                }
            },
            onDismiss = {
                selectedMedia = null
                viewModel.clearSelectedMediaDetails()
            }
        )
    }

    if (state.isResolvingStream) {
        Dialog(onDismissRequest = {}) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VisionColors.Surface,
                border = BorderStroke(1.dp, VisionColors.Border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(color = VisionColors.Gold, modifier = Modifier.size(26.dp))
                    Text(
                        text = "Buscando versión gratis en Internet Archive...",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    state.streamError?.let { msg ->
        AlertDialog(
            onDismissRequest = { viewModel.clearStreamError() },
            containerColor = VisionColors.Surface,
            title = {
                Text(state.streamErrorTitle, color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(msg, color = VisionColors.TextSecondary, fontSize = 13.sp)
            },
            confirmButton = {
                TextButton(onClick = { viewModel.clearStreamError() }) {
                    Text("Entendido", color = VisionColors.Gold, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun GlobalSearchResultsView(
    query: String,
    isSearching: Boolean,
    channels: List<Channel>,
    archiveItems: List<ArchiveItem>,
    titles: List<TmdbCatalogEntity>,
    favoriteIds: Set<String>,
    onChannelPlay: (Int) -> Unit,
    onArchiveClick: (ArchiveItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSelectMedia: (TmdbCatalogEntity) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 122.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (channels.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "Canales en vivo (${channels.size})",
                    color = VisionColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(channels.take(20)) { idx, ch ->
                        ChannelCard(
                            channel = ch,
                            isFavorite = favoriteIds.contains(ch.id),
                            onClick = { onChannelPlay(idx) },
                            onToggleFavorite = { onToggleFavorite(ch.id) },
                            modifier = Modifier.width(150.dp)
                        )
                    }
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Películas y series para '$query' (${titles.size})",
                    color = VisionColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = VisionColors.Gold
                    )
                }
            }
        }

        if (titles.isEmpty() && !isSearching) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (channels.isEmpty()) "No encontramos resultados para '$query'." else "Sin películas ni series con ese título.",
                        color = VisionColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            items(titles) { media ->
                MediaPosterCard(item = media, onClick = { onSelectMedia(media) })
            }
        }
    }
}

@Composable
private fun HomeOverviewContent(
    archiveMovies: List<ArchiveItem>,
    archiveSeries: List<ArchiveItem>,
    onArchiveMovieClick: (ArchiveItem) -> Unit,
    onArchiveSeriesClick: (ArchiveItem) -> Unit,
    onSeeAllArchiveMovies: () -> Unit,
    onSeeAllArchiveSeries: () -> Unit,
    channels: List<Channel>,
    movies: List<TmdbCatalogEntity>,
    series: List<TmdbCatalogEntity>,
    favoriteIds: Set<String>,
    error: String?,
    onChannelPlay: (Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSelectMedia: (TmdbCatalogEntity) -> Unit,
    onSeeAllChannels: () -> Unit,
    onSeeAllMovies: () -> Unit,
    onSeeAllSeries: () -> Unit,
    onRetry: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        if (error != null && channels.isEmpty() && movies.isEmpty()) {
            item { EmptySectionState(message = error, onRetry = onRetry) }
        }

        val heroItem = movies.firstOrNull { !it.backdropUrl.isNullOrBlank() }
            ?: series.firstOrNull { !it.backdropUrl.isNullOrBlank() }
        if (heroItem != null) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(210.dp)
                        .clickable { onSelectMedia(heroItem) },
                    shape = RoundedCornerShape(18.dp),
                    color = VisionColors.SurfaceCard,
                    border = BorderStroke(1.dp, VisionColors.Border)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = heroItem.backdropUrl ?: heroItem.posterUrl,
                            contentDescription = heroItem.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "DESTACADO EN STREAMING",
                                color = VisionColors.Gold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = heroItem.title,
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (heroItem.overview.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = heroItem.overview,
                                    color = Color.LightGray,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            RatingBadgeRow(heroItem, heroItem.imdbRating)
                        }
                    }
                }
            }
        }

        if (channels.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "En Vivo · Argentina (${channels.size})",
                    actionLabel = "Ver todos",
                    onAction = onSeeAllChannels
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(channels.take(24)) { index, ch ->
                        ChannelCard(
                            channel = ch,
                            isFavorite = favoriteIds.contains(ch.id),
                            onClick = { onChannelPlay(index) },
                            onToggleFavorite = { onToggleFavorite(ch.id) },
                            modifier = Modifier.width(150.dp)
                        )
                    }
                }
            }
        }

        if (archiveMovies.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Cine Gratis · Internet Archive (${archiveMovies.size})",
                    actionLabel = "Ver todas",
                    onAction = onSeeAllArchiveMovies
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(archiveMovies.take(20)) { movie ->
                        ArchivePosterCard(
                            item = movie,
                            onClick = { onArchiveMovieClick(movie) },
                            modifier = Modifier.width(146.dp)
                        )
                    }
                }
            }
        }

        if (archiveSeries.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Series Completas · Internet Archive (${archiveSeries.size})",
                    actionLabel = "Ver todas",
                    onAction = onSeeAllArchiveSeries
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(archiveSeries.take(20)) { show ->
                        ArchivePosterCard(
                            item = show,
                            onClick = { onArchiveSeriesClick(show) },
                            modifier = Modifier.width(146.dp)
                        )
                    }
                }
            }
        }

        if (movies.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Estrenos / Plataformas (${movies.size})",
                    actionLabel = "Ver todas",
                    onAction = onSeeAllMovies
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(movies.take(30)) { movie ->
                        MediaPosterCard(
                            item = movie,
                            onClick = { onSelectMedia(movie) },
                            modifier = Modifier.width(136.dp)
                        )
                    }
                }
            }
        }

        if (series.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Series / Plataformas (${series.size})",
                    actionLabel = "Ver todas",
                    onAction = onSeeAllSeries
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(series.take(30)) { show ->
                        MediaPosterCard(
                            item = show,
                            onClick = { onSelectMedia(show) },
                            modifier = Modifier.width(136.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, actionLabel: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = VisionColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = actionLabel,
            color = VisionColors.Gold,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onAction)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ChannelCard(
    channel: Channel,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(126.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = VisionColors.SurfaceCard,
        border = BorderStroke(1.dp, VisionColors.Border)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (channel.sourceType.equals("youtube", ignoreCase = true) || channel.url.contains("youtube.com", ignoreCase = true)) VisionColors.Gold else VisionColors.Accent)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (channel.sourceType.equals("youtube", ignoreCase = true) || channel.url.contains("youtube.com", ignoreCase = true)) "YT VIVO" else "HD VIVO",
                            color = if (channel.sourceType.equals("youtube", ignoreCase = true) || channel.url.contains("youtube.com", ignoreCase = true)) VisionColors.Gold else VisionColors.Accent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.StarOutline,
                        contentDescription = "Favorito",
                        tint = if (isFavorite) VisionColors.Primary else VisionColors.TextSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onToggleFavorite)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (!channel.logoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = channel.logoUrl,
                            contentDescription = channel.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.LiveTv,
                            contentDescription = null,
                            tint = VisionColors.TextSecondary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Column {
                    Text(
                        text = channel.name,
                        color = VisionColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = channel.group?.replaceFirstChar { it.uppercase() } ?: "General",
                        color = VisionColors.TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ArchiveGridSection(
    headerText: String,
    items: List<ArchiveItem>,
    isLoadingMore: Boolean,
    showLoadMore: Boolean = true,
    onLoadMore: () -> Unit,
    onSelect: (ArchiveItem) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 148.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = headerText,
                color = VisionColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
        items(items) { arch ->
            ArchivePosterCard(item = arch, onClick = { onSelect(arch) })
        }
        if (showLoadMore) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = onLoadMore,
                        enabled = !isLoadingMore,
                        colors = ButtonDefaults.buttonColors(containerColor = VisionColors.SurfaceElevated),
                        border = BorderStroke(1.dp, VisionColors.Gold.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isLoadingMore) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = VisionColors.Gold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Cargando más...", color = VisionColors.Gold, fontSize = 13.sp)
                        } else {
                            Text("Cargar más títulos", color = VisionColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchivePosterCard(
    item: ArchiveItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = VisionColors.SurfaceCard,
        border = BorderStroke(1.dp, VisionColors.Border)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.74f)
                    .background(VisionColors.SurfaceElevated)
            ) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(VisionColors.Primary.copy(alpha = 0.9f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "MP4",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                item.displayYear?.let { yr ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = yr,
                            color = VisionColors.Gold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.displayTitle,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 15.sp
                )
                if (item.displayDescription.isNotBlank()) {
                    Text(
                        text = item.displayDescription,
                        color = VisionColors.TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun TmdbGridSection(
    headerText: String,
    items: List<TmdbCatalogEntity>,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onSelect: (TmdbCatalogEntity) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 122.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = headerText,
                color = VisionColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
        items(items) { media ->
            MediaPosterCard(item = media, onClick = { onSelect(media) })
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Button(
                    onClick = onLoadMore,
                    enabled = !isLoadingMore,
                    colors = ButtonDefaults.buttonColors(containerColor = VisionColors.SurfaceElevated),
                    border = BorderStroke(1.dp, VisionColors.Gold.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isLoadingMore) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = VisionColors.Gold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cargando más...", color = VisionColors.Gold, fontSize = 13.sp)
                    } else {
                        Text("Cargar más títulos", color = VisionColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaPosterCard(
    item: TmdbCatalogEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = VisionColors.SurfaceCard,
        border = BorderStroke(1.dp, VisionColors.Border)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(VisionColors.SurfaceElevated)
            ) {
                if (!item.posterUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.posterUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (item.mediaType == "tv") Icons.Rounded.Tv else Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = VisionColors.TextSecondary,
                        modifier = Modifier.align(Alignment.Center).size(32.dp)
                    )
                }
                if (item.voteAverage > 0.0) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = VisionColors.Gold, modifier = Modifier.size(11.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = String.format("%.1f", item.voteAverage),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Surface(
                    color = if (item.mediaType == "tv") VisionColors.Primary.copy(alpha = 0.88f) else Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                ) {
                    Text(
                        text = if (item.mediaType == "tv") "SERIE" else "PELI",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(8.dp)) {
                Text(
                    text = item.title,
                    color = VisionColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val year = item.releaseDate?.take(4).orEmpty()
                val imdbText = item.imdbRating?.let { " · IMDb $it" }.orEmpty()
                if (year.isNotBlank() || imdbText.isNotBlank()) {
                    Text(
                        text = "$year$imdbText",
                        color = VisionColors.Gold,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun RatingBadgeRow(item: TmdbCatalogEntity, imdbRating: String?) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (item.voteAverage > 0.0) {
            Text(
                text = "TMDB ★ ${String.format("%.1f", item.voteAverage)}",
                color = VisionColors.Gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (!imdbRating.isNullOrBlank()) {
            Text(
                text = "IMDb $imdbRating",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        val year = item.releaseDate?.take(4)
        if (!year.isNullOrBlank()) {
            Text(text = year, color = Color.LightGray, fontSize = 11.sp)
        }
        Text(
            text = if (item.mediaType == "tv") "Serie" else "Película",
            color = VisionColors.TextSecondary,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun MediaDetailsDialog(
    item: TmdbCatalogEntity,
    imdbRating: String?,
    providersAr: List<WatchProvider>,
    isLoadingDetails: Boolean,
    onSearchFreeInArchive: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(20.dp)),
            color = VisionColors.Surface,
            border = BorderStroke(1.dp, VisionColors.Border)
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .background(VisionColors.SurfaceElevated)
                ) {
                    AsyncImage(
                        model = item.backdropUrl ?: item.posterUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.25f), VisionColors.Surface)
                                )
                            )
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = Color.White)
                    }
                }

                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = item.title,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    RatingBadgeRow(item, imdbRating)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = item.overview.ifBlank { "Sin sinopsis disponible en español." },
                        color = Color.LightGray,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    if (isLoadingDetails) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = VisionColors.Gold)
                            Text("Consultando plataformas oficiales en Argentina...", color = VisionColors.TextSecondary, fontSize = 11.sp)
                        }
                    } else if (providersAr.isNotEmpty()) {
                        Text("Disponible en (plataformas oficiales):", color = VisionColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(providersAr) { p ->
                                Surface(
                                    color = VisionColors.SurfaceCard,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, VisionColors.Border)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (!p.fullLogoUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = p.fullLogoUrl,
                                                contentDescription = p.providerName,
                                                modifier = Modifier.size(22.dp).clip(RoundedCornerShape(5.dp))
                                            )
                                        }
                                        Text(p.providerName, color = Color.White, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Ficha informativa de TMDB/OMDb. Para ver películas completas gratis usá las pestañas Cine Gratis y Series Completas.",
                            color = VisionColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSearchFreeInArchive,
                            enabled = !isLoadingDetails,
                            colors = ButtonDefaults.buttonColors(containerColor = VisionColors.Primary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Buscar versión gratis en Internet Archive",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(10.dp)) {
                                Text("Cerrar", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySectionState(message: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.LiveTv,
                contentDescription = null,
                tint = VisionColors.TextSecondary,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = message,
                color = VisionColors.TextSecondary,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = VisionColors.Primary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Actualizar", fontWeight = FontWeight.Bold)
            }
        }
    }
}
