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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.vision.tv.data.model.Channel
import com.vision.tv.data.model.TmdbCatalogEntity
import com.vision.tv.ui.home.HomeViewModel
import com.vision.tv.ui.theme.VisionColors

enum class AuraSection(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Rounded.Home),
    LIVE("En Vivo AR", Icons.Rounded.LiveTv),
    MOVIES("Películas", Icons.Rounded.Movie),
    SERIES("Series", Icons.Rounded.Tv),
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
    var selectedMedia by remember { mutableStateOf<TmdbCatalogEntity?>(null) }

    val filteredChannels = remember(state.channels, activeSection, state.favoriteIds, query) {
        val base = when (activeSection) {
            AuraSection.HOME, AuraSection.LIVE -> state.channels
            AuraSection.NEWS -> state.channels.filter { it.matchesCategory("news", "noticia") }
            AuraSection.SPORTS -> state.channels.filter { it.matchesCategory("sport", "deporte") }
            AuraSection.FAVORITES -> state.channels.filter { state.favoriteIds.contains(it.id) }
            AuraSection.MOVIES -> state.channels.filter { it.matchesCategory("movie", "cine", "película", "pelicula") }
            AuraSection.SERIES -> state.channels.filter { it.matchesCategory("series", "entertainment", "novela", "comedy") }
        }
        if (query.isBlank()) base else base.filter {
            it.name.contains(query, ignoreCase = true) || it.group.orEmpty().contains(query, ignoreCase = true)
        }
    }

    val filteredMovies = remember(state.movies, query) {
        if (query.isBlank()) state.movies else state.movies.filter {
            it.title.contains(query, ignoreCase = true) || it.overview.contains(query, ignoreCase = true)
        }
    }

    val filteredSeries = remember(state.series, query) {
        if (query.isBlank()) state.series else state.series.filter {
            it.title.contains(query, ignoreCase = true) || it.overview.contains(query, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VisionColors.Background)
    ) {
        // Header compacto compatible con celular y TV
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(VisionColors.Primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LiveTv,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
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
                        text = "${state.channels.size} canales · ${state.movies.size + state.series.size} títulos",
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

        // Buscador ancho completo adaptable
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = { viewModel.updateSearchQuery(it) },
            placeholder = {
                Text(
                    "Buscar canales, películas o series...",
                    color = VisionColors.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = VisionColors.Gold) },
            trailingIcon = if (state.searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Limpiar", tint = VisionColors.TextSecondary)
                    }
                }
            } else null,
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

        Spacer(modifier = Modifier.height(10.dp))

        // Pestañas horizontales (perfectas en celular y TV)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AuraSection.entries) { section ->
                val selected = activeSection == section
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.selectSection(section.name) },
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

        Spacer(modifier = Modifier.height(10.dp))

        // Contenido principal
        when {
            state.isLoading && state.channels.isEmpty() && state.movies.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = VisionColors.Gold)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Cargando canales y estrenos...", color = VisionColors.TextSecondary, fontSize = 14.sp)
                    }
                }
            }

            activeSection == AuraSection.HOME -> {
                HomeOverviewContent(
                    channels = filteredChannels,
                    movies = filteredMovies,
                    series = filteredSeries,
                    favoriteIds = state.favoriteIds,
                    error = state.error,
                    onChannelPlay = { idx -> onChannelClick(filteredChannels, idx) },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onSelectMedia = { selectedMedia = it },
                    onSeeAllChannels = { viewModel.selectSection(AuraSection.LIVE.name) },
                    onSeeAllMovies = { viewModel.selectSection(AuraSection.MOVIES.name) },
                    onSeeAllSeries = { viewModel.selectSection(AuraSection.SERIES.name) },
                    onRetry = { viewModel.refreshCatalog(forceRefresh = true) }
                )
            }

            activeSection == AuraSection.MOVIES -> {
                if (filteredMovies.isEmpty()) {
                    EmptySectionState(
                        message = "Aún no hay películas cargadas. Verificá tu conexión y tocá Actualizar.",
                        onRetry = { viewModel.refreshCatalog(forceRefresh = true) }
                    )
                } else {
                    TmdbGridSection(items = filteredMovies, onSelect = { selectedMedia = it })
                }
            }

            activeSection == AuraSection.SERIES -> {
                if (filteredSeries.isEmpty()) {
                    EmptySectionState(
                        message = "Aún no hay series cargadas. Verificá tu conexión y tocá Actualizar.",
                        onRetry = { viewModel.refreshCatalog(forceRefresh = true) }
                    )
                } else {
                    TmdbGridSection(items = filteredSeries, onSelect = { selectedMedia = it })
                }
            }

            else -> {
                if (filteredChannels.isEmpty()) {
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
                        itemsIndexed(filteredChannels) { index, channel ->
                            ChannelCard(
                                channel = channel,
                                isFavorite = state.favoriteIds.contains(channel.id),
                                onClick = { onChannelClick(filteredChannels, index) },
                                onToggleFavorite = { viewModel.toggleFavorite(channel.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedMedia?.let { item ->
        MediaDetailsDialog(
            item = item,
            onDismiss = { selectedMedia = null }
        )
    }
}

@Composable
private fun HomeOverviewContent(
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
            item {
                EmptySectionState(message = error, onRetry = onRetry)
            }
        }

        // Hero destacado real (TMDB backdrop)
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
                            RatingBadgeRow(heroItem)
                        }
                    }
                }
            }
        }

        // Canales en vivo de Argentina (1 toque para reproducir)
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

        // Películas reales (TMDB + IMDb OMDb)
        if (movies.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Películas Populares",
                    actionLabel = "Ver todas",
                    onAction = onSeeAllMovies
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(movies) { movie ->
                        MediaPosterCard(
                            item = movie,
                            onClick = { onSelectMedia(movie) },
                            modifier = Modifier.width(136.dp)
                        )
                    }
                }
            }
        }

        // Series reales (TMDB + IMDb OMDb)
        if (series.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Series Destacadas",
                    actionLabel = "Ver todas",
                    onAction = onSeeAllSeries
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(series) { show ->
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
                                .background(VisionColors.Accent)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "EN VIVO",
                            color = VisionColors.Accent,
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
private fun TmdbGridSection(items: List<TmdbCatalogEntity>, onSelect: (TmdbCatalogEntity) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 124.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items) { media ->
            MediaPosterCard(item = media, onClick = { onSelect(media) })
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
                        imageVector = Icons.Rounded.Movie,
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
private fun RatingBadgeRow(item: TmdbCatalogEntity) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (item.voteAverage > 0.0) {
            Text(
                text = "TMDB ★ ${String.format("%.1f", item.voteAverage)}",
                color = VisionColors.Gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (!item.imdbRating.isNullOrBlank()) {
            Text(
                text = "IMDb ${item.imdbRating}",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        val year = item.releaseDate?.take(4)
        if (!year.isNullOrBlank()) {
            Text(text = year, color = Color.LightGray, fontSize = 11.sp)
        }
    }
}

@Composable
private fun MediaDetailsDialog(item: TmdbCatalogEntity, onDismiss: () -> Unit) {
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
                        .height(200.dp)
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
                    RatingBadgeRow(item)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = item.overview.ifBlank { "Sin sinopsis disponible en español." },
                        color = Color.LightGray,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Disponible en plataformas de streaming en Argentina (catálogo oficial TMDB / OMDb).",
                        color = VisionColors.TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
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
