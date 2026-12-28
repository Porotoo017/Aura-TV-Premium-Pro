package com.vision.tv.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.vision.tv.R
import com.vision.tv.data.model.Channel
import com.vision.tv.ui.home.HomeViewModel
import com.vision.tv.ui.theme.VisionColors
import kotlinx.coroutines.delay

private enum class MagisSection(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Rounded.Home),
    ARGENTINA("TV Argentina", Icons.Rounded.Tv),
    SPORTS("Deportes", Icons.Rounded.SportsSoccer),
    NEWS("Noticias", Icons.Rounded.Newspaper),
    MOVIES("Películas", Icons.Rounded.Movie),
    SERIES("Series", Icons.Rounded.LiveTv),
    DOCS("Documentales", Icons.Rounded.Public),
    KIDS("Dibujos", Icons.Rounded.ChildCare),
    ANIME("Animé", Icons.Rounded.AutoAwesome),
    FAVORITES("Favoritos", Icons.Rounded.Favorite)
}

private val MOBILE_BOTTOM_SECTIONS = listOf(
    MagisSection.HOME,
    MagisSection.SPORTS,
    MagisSection.MOVIES,
    MagisSection.SERIES,
    MagisSection.FAVORITES
)

private data class HeroSlide(
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val tags: List<String>,
    val imageRes: Int,
    val targetSection: MagisSection,
    val isLive: Boolean
)

private val HERO_SLIDES = listOf(
    HeroSlide(
        eyebrow = "ESTRENOS & CLÁSICOS EN ESPAÑOL",
        title = "Cine Sin Límites en Alta Definición",
        subtitle = "Películas completas en audio latino, acción, suspenso y canales de cine 24/7 listos al instante.",
        tags = listOf("FHD 1080p", "AUDIO LATINO", "ON DEMAND"),
        imageRes = R.drawable.hero_cinema,
        targetSection = MagisSection.MOVIES,
        isLive = false
    ),
    HeroSlide(
        eyebrow = "TRANSMISIÓN EN DIRECTO",
        title = "Fútbol y Deportes de Primer Nivel",
        subtitle = "Señales deportivas con cambio rápido, baja latencia y cobertura de torneos internacionales.",
        tags = listOf("EN VIVO", "BAJA LATENCIA", "HD"),
        imageRes = R.drawable.hero_sports,
        targetSection = MagisSection.SPORTS,
        isLive = true
    ),
    HeroSlide(
        eyebrow = "SERIES & CIENCIA FICCIÓN",
        title = "Maratones de Series y Acción",
        subtitle = "Drama, thriller y ciencia ficción en español con portadas cinematográficas y calidad bloqueada en HD.",
        tags = listOf("SERIES HD", "ESPAÑOL", "ESTRENOS"),
        imageRes = R.drawable.hero_scifi,
        targetSection = MagisSection.SERIES,
        isLive = false
    ),
    HeroSlide(
        eyebrow = "EXPLORACIÓN & CIENCIA",
        title = "Documentales del Mundo en 1080p",
        subtitle = "BBC Earth, BBC Historia, Curiosity y DW Documental reunidos en una sala editorial sin ruido.",
        tags = listOf("NATURALEZA", "HISTORIA", "FULL HD"),
        imageRes = R.drawable.hero_docs,
        targetSection = MagisSection.DOCS,
        isLive = false
    ),
    HeroSlide(
        eyebrow = "ANIMÉ & FAMILIA",
        title = "Animé Clásico y Dibujos 24hs",
        subtitle = "Anime Visión, clásicos doblados al español latino y entretenimiento seguro para toda la familia.",
        tags = listOf("DOBLADO", "24/7", "FAMILIA"),
        imageRes = R.drawable.hero_anime,
        targetSection = MagisSection.ANIME,
        isLive = false
    )
)

@Composable
fun HomeScreen(
    onChannelClick: (List<Channel>, Int) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel
) {
    val state by viewModel.state.collectAsState()
    val activeSection = remember(state.activeSectionName) {
        MagisSection.entries.firstOrNull { it.name == state.activeSectionName } ?: MagisSection.HOME
    }
    val searchQuery = state.searchQuery
    var detailsTarget by remember { mutableStateOf<Pair<List<Channel>, Int>?>(null) }

    val argentinaMain = remember(state.channels) {
        state.channels.filter {
            val g = it.group.orEmpty()
            g.equals("Argentina", ignoreCase = true) || g.equals("Música", ignoreCase = true)
        }
    }
    val sportsChannels = remember(state.channels) {
        state.channels.filter { it.group.equals("Deportes", ignoreCase = true) }
    }
    val newsChannels = remember(state.channels) {
        state.channels.filter { it.group.equals("Noticias", ignoreCase = true) }
    }
    val movieChannels = remember(state.channels) {
        state.channels.filter {
            val g = it.group.orEmpty()
            g.equals("Películas VOD", ignoreCase = true) ||
                g.equals("Películas", ignoreCase = true) ||
                g.equals("Cine", ignoreCase = true)
        }.sortedByDescending { it.group.equals("Películas VOD", ignoreCase = true) }
    }
    val seriesChannels = remember(state.channels) {
        state.channels.filter {
            val g = it.group.orEmpty()
            g.equals("Series VOD", ignoreCase = true) ||
                g.equals("Series", ignoreCase = true) ||
                g.equals("Novelas", ignoreCase = true) ||
                g.equals("Comedia", ignoreCase = true)
        }.sortedByDescending { it.group.equals("Series VOD", ignoreCase = true) }
    }
    val docsChannels = remember(state.channels) {
        state.channels.filter {
            val g = it.group.orEmpty()
            g.equals("Documentales VOD", ignoreCase = true) || g.equals("Documentales", ignoreCase = true)
        }.sortedByDescending { it.group.equals("Documentales VOD", ignoreCase = true) }
    }
    val kidsChannels = remember(state.channels) {
        state.channels.filter {
            val g = it.group.orEmpty()
            g.equals("Dibujos VOD", ignoreCase = true) || g.equals("Dibujos Animados", ignoreCase = true)
        }.sortedByDescending { it.group.equals("Dibujos VOD", ignoreCase = true) }
    }
    val animeChannels = remember(state.channels) {
        state.channels.filter {
            val g = it.group.orEmpty()
            g.equals("Animé VOD", ignoreCase = true) || g.equals("Animé", ignoreCase = true)
        }.sortedByDescending { it.group.equals("Animé VOD", ignoreCase = true) }
    }
    val favoriteChannels = remember(state.channels, state.favoriteIds) {
        state.channels.filter { state.favoriteIds.contains(it.id) }
    }

    val filteredMovies = remember(movieChannels, state.movieFilter) {
        when (state.movieFilter) {
            "A la carta" -> movieChannels.filter { it.group.equals("Películas VOD", ignoreCase = true) }
            "Canales 24hs" -> movieChannels.filterNot { it.group.equals("Películas VOD", ignoreCase = true) }
            else -> movieChannels
        }
    }
    val filteredSeries = remember(seriesChannels, state.seriesFilter) {
        when (state.seriesFilter) {
            "A la carta" -> seriesChannels.filter { it.group.equals("Series VOD", ignoreCase = true) }
            "Canales 24hs" -> seriesChannels.filterNot { it.group.equals("Series VOD", ignoreCase = true) }
            else -> seriesChannels
        }
    }
    val filteredDocs = remember(docsChannels, state.docsFilter) {
        when (state.docsFilter) {
            "Documentales VOD" -> docsChannels.filter { it.group.equals("Documentales VOD", ignoreCase = true) }
            "Canales 24hs" -> docsChannels.filterNot { it.group.equals("Documentales VOD", ignoreCase = true) }
            else -> docsChannels
        }
    }
    val filteredKids = remember(kidsChannels, state.kidsFilter) {
        when (state.kidsFilter) {
            "Episodios VOD" -> kidsChannels.filter { it.group.equals("Dibujos VOD", ignoreCase = true) }
            "Canales 24hs" -> kidsChannels.filterNot { it.group.equals("Dibujos VOD", ignoreCase = true) }
            else -> kidsChannels
        }
    }
    val filteredAnime = remember(animeChannels, state.animeFilter) {
        when (state.animeFilter) {
            "Episodios VOD" -> animeChannels.filter { it.group.equals("Animé VOD", ignoreCase = true) }
            "Canales 24hs" -> animeChannels.filterNot { it.group.equals("Animé VOD", ignoreCase = true) }
            else -> animeChannels
        }
    }

    val displayedSectionList = remember(
        activeSection,
        searchQuery,
        state.channels,
        argentinaMain,
        sportsChannels,
        newsChannels,
        filteredMovies,
        filteredSeries,
        filteredDocs,
        filteredKids,
        filteredAnime,
        favoriteChannels
    ) {
        val base = when (activeSection) {
            MagisSection.HOME -> state.channels
            MagisSection.ARGENTINA -> argentinaMain
            MagisSection.SPORTS -> sportsChannels
            MagisSection.NEWS -> newsChannels
            MagisSection.MOVIES -> filteredMovies
            MagisSection.SERIES -> filteredSeries
            MagisSection.DOCS -> filteredDocs
            MagisSection.KIDS -> filteredKids
            MagisSection.ANIME -> filteredAnime
            MagisSection.FAVORITES -> favoriteChannels
        }
        if (searchQuery.isBlank()) base else base.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.group.orEmpty().contains(searchQuery, ignoreCase = true)
        }
    }

    var selectedHeroIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(7000)
            selectedHeroIndex = (selectedHeroIndex + 1) % HERO_SLIDES.size
        }
    }
    val currentHero = HERO_SLIDES[selectedHeroIndex]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VisionColors.Background)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Sidebar navegación TV
            Surface(
                modifier = Modifier
                    .width(100.dp)
                    .fillMaxHeight(),
                color = VisionColors.Surface.copy(alpha = 0.95f),
                tonalElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(VisionColors.Accent.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LiveTv,
                                contentDescription = "Logo",
                                tint = VisionColors.Accent,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "AURA TV",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        MagisSection.entries.forEach { section ->
                            val isSelected = activeSection == section
                            val interactionSource = remember { MutableInteractionSource() }
                            val isFocused by interactionSource.collectIsFocusedAsState()

                            val bgAlpha = when {
                                isSelected -> 0.25f
                                isFocused -> 0.15f
                                else -> 0f
                            }
                            val contentColor = if (isSelected || isFocused) VisionColors.Accent else Color.LightGray

                            Box(
                                modifier = Modifier
                                    .size(72.dp, 56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(VisionColors.Accent.copy(alpha = bgAlpha))
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null
                                    ) {
                                        viewModel.selectSection(section.name)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = section.icon,
                                        contentDescription = section.label,
                                        tint = contentColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = section.label,
                                        color = contentColor,
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(VisionColors.SurfaceElevated)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Ajustes",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // Contenido principal
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                // TopBar / Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = activeSection.label,
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Aura TV Premium Pro — Entretenimiento 24/7 en Alta Definición",
                            color = Color.Gray,
                            fontSize = 12.sp
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { viewModel.updateSearchQuery(it) },
                            placeholder = { Text("Buscar canales, películas...", color = Color.Gray, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = VisionColors.Accent) },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.Gray)
                                    }
                                }
                            } else null,
                            singleLine = true,
                            modifier = Modifier.width(280.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VisionColors.Accent,
                                unfocusedBorderColor = VisionColors.SurfaceElevated,
                                focusedContainerColor = VisionColors.Surface,
                                unfocusedContainerColor = VisionColors.Surface,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )
                    }
                }

                // Cuerpo de la vista
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    if (activeSection == MagisSection.HOME && searchQuery.isBlank()) {
                        item {
                            // Hero Banner
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(300.dp)
                                    .padding(horizontal = 24.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(VisionColors.Surface)
                            ) {
                                Image(
                                    painter = painterResource(id = currentHero.imageRes),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color.Black.copy(alpha = 0.9f),
                                                    Color.Black.copy(alpha = 0.5f),
                                                    Color.Transparent
                                                ),
                                                startX = 0f,
                                                endX = 800f
                                            )
                                        )
                                )

                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(32.dp),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        currentHero.tags.forEach { tag ->
                                            Surface(
                                                color = VisionColors.Accent.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(1.dp, VisionColors.Accent.copy(alpha = 0.5f))
                                            ) {
                                                Text(
                                                    text = tag,
                                                    color = VisionColors.Accent,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = currentHero.title,
                                        color = Color.White,
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = currentHero.subtitle,
                                        color = Color.LightGray,
                                        fontSize = 13.sp,
                                        maxLines = 2,
                                        modifier = Modifier.widthIn(max = 550.dp)
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(
                                        onClick = { viewModel.selectSection(currentHero.targetSection.name) },
                                        colors = ButtonDefaults.buttonColors(containerColor = VisionColors.Accent),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.Black)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (currentHero.isLive) "Ver en Directo" else "Explorar Colección",
                                            color = Color.Black,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }

                    // Secciones de Canales y Contenido
                    item {
                        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (searchQuery.isNotBlank()) "Resultados para \"$searchQuery\"" else "Canales y Contenido Disponible (${displayedSectionList.size})",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))

                            if (displayedSectionList.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No se encontraron canales o contenidos en esta sección.",
                                        color = Color.Gray,
                                        fontSize = 14.sp
                                    )
                                }
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 180.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(600.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    itemsIndexed(displayedSectionList) { index, channel ->
                                        val interactionSource = remember { MutableInteractionSource() }
                                        val isFocused by interactionSource.collectIsFocusedAsState()
                                        val isFavorite = state.favoriteIds.contains(channel.id)

                                        val scale by animateFloatAsState(
                                            targetValue = if (isFocused) 1.05f else 1f,
                                            animationSpec = tween(150),
                                            label = "scale"
                                        )

                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(0.8f)
                                                .graphicsLayer {
                                                    scaleX = scale
                                                    scaleY = scale
                                                },
                                            shape = RoundedCornerShape(16.dp),
                                            color = VisionColors.Surface,
                                            border = BorderStroke(
                                                width = if (isFocused) 2.5.dp else 1.dp,
                                                color = if (isFocused) VisionColors.Accent else VisionColors.SurfaceElevated
                                            ),
                                            onClick = {
                                                detailsTarget = Pair(displayedSectionList, index)
                                            }
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize()) {
                                                if (!channel.logoUrl.isNullOrBlank()) {
                                                    AsyncImage(
                                                        model = channel.logoUrl,
                                                        contentDescription = channel.name,
                                                        modifier = Modifier.fillMaxSize(),
                                                        contentScale = ContentScale.Crop
                                                    )
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .background(VisionColors.SurfaceElevated),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.LiveTv,
                                                            contentDescription = null,
                                                            tint = Color.Gray,
                                                            modifier = Modifier.size(48.dp)
                                                        )
                                                    }
                                                }

                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(
                                                            Brush.verticalGradient(
                                                                colors = listOf(
                                                                    Color.Transparent,
                                                                    Color.Black.copy(alpha = 0.85f)
                                                                ),
                                                                startY = 150f
                                                            )
                                                        )
                                                )

                                                Column(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(12.dp)
                                                ) {
                                                    Text(
                                                        text = channel.name,
                                                        color = Color.White,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = channel.group ?: "General",
                                                        color = VisionColors.Accent,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }

                                                IconButton(
                                                    onClick = { viewModel.toggleFavorite(channel.id) },
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(8.dp)
                                                        .size(32.dp)
                                                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                                ) {
                                                    Icon(
                                                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.StarOutline,
                                                        contentDescription = "Favorito",
                                                        tint = if (isFavorite) Color.Red else Color.White,
                                                        modifier = Modifier.size(16.dp)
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
            }
        }

        // Modal de Detalles / Reproducción
        detailsTarget?.let { (list, initialIdx) ->
            val channel = list[initialIdx]
            val isFavorite = state.favoriteIds.contains(channel.id)

            Dialog(
                onDismissRequest = { detailsTarget = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .width(750.dp)
                            .height(450.dp)
                            .clip(RoundedCornerShape(24.dp)),
                        color = VisionColors.Surface,
                        border = BorderStroke(1.dp, VisionColors.SurfaceElevated)
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            // Poster / Logo izq
                            Box(
                                modifier = Modifier
                                    .width(280.dp)
                                    .fillMaxHeight()
                                    .background(VisionColors.SurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!channel.logoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = channel.logoUrl,
                                        contentDescription = channel.name,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.LiveTv,
                                        contentDescription = null,
                                        tint = Color.Gray,
                                        modifier = Modifier.size(64.dp)
                                    )
                                }
                            }

                            // Info der
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(32.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = VisionColors.Accent.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = channel.group ?: "EN VIVO",
                                                color = VisionColors.Accent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }

                                        IconButton(onClick = { detailsTarget = null }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = Color.White)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = channel.name,
                                        color = Color.White,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Señal en Alta Definición con conmutación automática de servidores y respaldo anti-cortes 24/7.",
                                        color = Color.LightGray,
                                        fontSize = 13.sp
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val targetList = list
                                            val targetIdx = initialIdx
                                            detailsTarget = null
                                            onChannelClick(targetList, targetIdx)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = VisionColors.Accent),
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.Black)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(text = "Reproducir Ahora", color = Color.Black, fontWeight = FontWeight.Bold)
                                    }

                                    OutlinedButton(
                                        onClick = { viewModel.toggleFavorite(channel.id) },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, if (isFavorite) Color.Red else VisionColors.SurfaceElevated)
                                    ) {
                                        Icon(
                                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.StarOutline,
                                            contentDescription = null,
                                            tint = if (isFavorite) Color.Red else Color.White
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(text = if (isFavorite) "En Favoritos" else "A Favoritos", color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
