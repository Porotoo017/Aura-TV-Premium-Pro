package com.vision.tv.ui.sports

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sports
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SportsTennis
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.vision.tv.data.model.Channel
import com.vision.tv.data.remote.OfficialPlatformOption
import com.vision.tv.data.remote.ServerHealth
import com.vision.tv.data.remote.SportSource
import com.vision.tv.data.remote.OfficialSportsPlatforms
import com.vision.tv.data.remote.SportCategory
import com.vision.tv.data.remote.SportEvent
import com.vision.tv.data.remote.SportEventStatus
import com.vision.tv.ui.theme.VisionColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private enum class StatusFilter(val label: String) {
    ALL("Todos"),
    LIVE("En Vivo"),
    UPCOMING("Próximos"),
    FINISHED("Finalizados")
}

private fun SportCategory?.icon(): ImageVector = when (this) {
    null -> Icons.Rounded.Apps
    SportCategory.FOOTBALL -> Icons.Rounded.SportsSoccer
    SportCategory.BASKETBALL -> Icons.Rounded.SportsBasketball
    SportCategory.TENNIS -> Icons.Rounded.SportsTennis
    SportCategory.BOXING -> Icons.Rounded.SportsMma
    SportCategory.OTHER -> Icons.Rounded.Sports
}

@Composable
fun SportsScreen(
    events: List<SportEvent>,
    isLoading: Boolean,
    error: String?,
    disclaimerAccepted: Boolean,
    allChannels: List<Channel>,
    customSportsChannels: List<Channel>,
    searchQuery: String,
    serverHealthVersion: Int,
    matchChannels: (SportEvent) -> List<Channel>,
    getOrderedSources: (SportEvent) -> List<SportSource>,
    getServerHealth: (String, String) -> ServerHealth,
    getLastWorkingUrl: (String) -> String?,
    areAllServersFailed: (SportEvent) -> Boolean,
    onAcceptDisclaimer: () -> Unit,
    onRefresh: () -> Unit,
    onPlayChannel: (List<Channel>, Int) -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var selectedStatus by remember { mutableStateOf(StatusFilter.ALL) }
    var selectedCategory by remember { mutableStateOf<SportCategory?>(null) }
    var selectedEvent by remember { mutableStateOf<SportEvent?>(null) }

    val pulseTransition = rememberInfiniteTransition(label = "live_badge")
    val liveAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_alpha"
    )

    LaunchedEffect(Unit) {
        if (events.isEmpty() && !isLoading) {
            onRefresh()
        }
    }

    val filteredEvents = remember(events, selectedStatus, selectedCategory, searchQuery) {
        val q = searchQuery.trim()
        events.filter { ev ->
            val okStatus = when (selectedStatus) {
                StatusFilter.ALL -> true
                StatusFilter.LIVE -> ev.status == SportEventStatus.LIVE
                StatusFilter.UPCOMING -> ev.status == SportEventStatus.UPCOMING
                StatusFilter.FINISHED -> ev.status == SportEventStatus.FINISHED
            }
            val okCategory = selectedCategory == null || ev.category == selectedCategory
            val okQuery = q.isBlank() ||
                ev.homeTeam.contains(q, ignoreCase = true) ||
                ev.awayTeam.contains(q, ignoreCase = true) ||
                ev.league.contains(q, ignoreCase = true)
            okStatus && okCategory && okQuery
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 270.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(VisionColors.Background)
    ) {
        // Cabecera compacta (scrollea junto con la grilla en Android TV)
        item(key = "sports_header", span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Deportes · ${filteredEvents.size} eventos",
                        color = VisionColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Fútbol de ascenso gratis y legal (requiere app LPF Play)",
                        color = VisionColors.TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LpfPlayCompactButton(onClick = { openLpfPlay(context) })
                    CompactHeaderActionButton(
                        label = "Actualizar",
                        enabled = !isLoading,
                        onClick = onRefresh
                    )
                }
            }
        }

        // Una sola fila compacta de filtros: Estado | Categoría (scrollea con la grilla)
        item(key = "sports_filters", span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(StatusFilter.entries) { filter ->
                    val selected = selectedStatus == filter
                    SportFilterChip(
                        label = filter.label,
                        selected = selected,
                        selectedColor = if (filter == StatusFilter.LIVE) VisionColors.LiveRed else VisionColors.Primary,
                        selectedContentColor = Color.White,
                        onClick = { selectedStatus = filter }
                    )
                }
                item(key = "filter_divider") {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .width(1.dp)
                            .height(20.dp)
                            .background(VisionColors.Border)
                    )
                }
                val categories: List<SportCategory?> = listOf(null) + SportCategory.entries
                items(categories) { cat ->
                    val selected = selectedCategory == cat
                    SportFilterChip(
                        label = cat?.label ?: "Todos",
                        selected = selected,
                        selectedColor = VisionColors.Gold,
                        selectedContentColor = Color.Black,
                        leadingIcon = cat.icon(),
                        onClick = { selectedCategory = cat }
                    )
                }
            }
        }

        when {
            isLoading && events.isEmpty() -> {
                item(key = "sports_loading", span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = VisionColors.Gold)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "Cargando partidos y canales deportivos...",
                                color = VisionColors.TextSecondary,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            filteredEvents.isEmpty() -> {
                item(key = "sports_empty", span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                Icons.Rounded.SportsSoccer,
                                contentDescription = null,
                                tint = VisionColors.Gold,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = error ?: "No hay eventos deportivos para este filtro.",
                                color = VisionColors.TextSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onRefresh,
                                colors = ButtonDefaults.buttonColors(containerColor = VisionColors.Primary)
                            ) {
                                Text("Reintentar", color = Color.White)
                            }
                        }
                    }
                }
            }

            else -> {
                items(filteredEvents, key = { "${it.category.name}_${it.id}" }) { event ->
                    SportEventCard(
                        event = event,
                        liveAlpha = liveAlpha,
                        onClick = {
                            val ordered = getOrderedSources(event)
                            val hasLastOk = getLastWorkingUrl(event.id) != null
                            val allFailed = areAllServersFailed(event)
                            if (ordered.size == 1 && !allFailed && !hasLastOk) {
                                val playable = event.toPlayableChannels(ordered)
                                if (playable.isNotEmpty()) {
                                    onPlayChannel(playable, 0)
                                    return@SportEventCard
                                }
                            }
                            selectedEvent = event
                        }
                    )
                }
            }
        }
    }

    // Aviso legal (Copyright Alert) la primera vez que se abre Deportes
    if (!disclaimerAccepted) {
        AlertDialog(
            onDismissRequest = onAcceptDisclaimer,
            containerColor = VisionColors.Surface,
            titleContentColor = Color.White,
            textContentColor = VisionColors.TextSecondary,
            title = { Text("Copyright Alert", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Copyright Alert: Esta aplicación no transmite ningún canal. Todos los enlaces de streaming son de sitios de terceros disponibles libremente en internet. El contenido es propiedad de sus dueños."
                )
            },
            confirmButton = {
                Button(
                    onClick = onAcceptDisclaimer,
                    colors = ButtonDefaults.buttonColors(containerColor = VisionColors.Gold, contentColor = Color.Black)
                ) {
                    Text("Aceptar", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    selectedEvent?.let { event ->
        val orderedSources = remember(event, serverHealthVersion) { getOrderedSources(event) }
        val lastWorkingUrl = remember(event, serverHealthVersion) { getLastWorkingUrl(event.id) }
        val allFailed = remember(event, serverHealthVersion) { areAllServersFailed(event) }
        val matchingChannels = remember(event, allChannels) { matchChannels(event) }
        val officialOptions = remember(event) { OfficialSportsPlatforms.optionsFor(event) }
        SportServerSelectionDialog(
            event = event,
            orderedSources = orderedSources,
            lastWorkingUrl = lastWorkingUrl,
            allFailed = allFailed,
            getServerHealth = getServerHealth,
            serverHealthVersion = serverHealthVersion,
            matchingChannels = matchingChannels,
            customSportsChannels = customSportsChannels,
            officialOptions = officialOptions,
            onPlayChannel = { list, idx ->
                selectedEvent = null
                onPlayChannel(list, idx)
            },
            onOpenOfficial = { opt -> openOfficialPlatform(context, opt) },
            onOpenSettings = {
                selectedEvent = null
                onOpenSettings()
            },
            onDismiss = { selectedEvent = null }
        )
    }
}

@Composable
private fun SportEventCard(
    event: SportEvent,
    liveAlpha: Float,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val statusColor = when (event.status) {
        SportEventStatus.LIVE -> VisionColors.LiveRed
        SportEventStatus.UPCOMING -> VisionColors.Gold
        SportEventStatus.FINISHED -> VisionColors.TextTertiary
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (focused) VisionColors.SurfaceCardFocused else VisionColors.SurfaceCard,
        border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) VisionColors.BorderFocused else VisionColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${event.category.label} · ${event.league}",
                    color = VisionColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = if (event.status == SportEventStatus.LIVE) VisionColors.LiveRed else statusColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    if (event.status == SportEventStatus.LIVE) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .alpha(liveAlpha)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            Text(
                                text = "LIVE",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else {
                        Text(
                            text = event.time,
                            color = statusColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (event.awayTeam.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TeamBadge(name = event.homeTeam, logoUrl = event.homeLogo, modifier = Modifier.weight(1f))
                    Text(
                        text = event.score ?: "vs",
                        color = if (event.status == SportEventStatus.LIVE) VisionColors.LiveRed else Color.White,
                        fontSize = if (event.score != null) 16.sp else 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    TeamBadge(name = event.awayTeam, logoUrl = event.awayLogo, modifier = Modifier.weight(1f))
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TeamLogo(name = event.homeTeam, logoUrl = event.homeLogo)
                    Text(
                        text = event.homeTeam,
                        color = VisionColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val info = when {
                    event.sources.isNotEmpty() -> "${event.sources.size} servidor${if (event.sources.size == 1) "" else "es"}"
                    event.broadcasts.isNotEmpty() -> "TV oficial: ${event.broadcasts.joinToString(" · ")}"
                    else -> "Solo TV oficial"
                }
                Text(
                    text = info,
                    color = if (event.sources.isNotEmpty()) VisionColors.Accent else VisionColors.Gold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (event.status == SportEventStatus.LIVE && event.time != "EN VIVO") {
                    Text(event.time, color = VisionColors.TextTertiary, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun TeamBadge(
    name: String,
    logoUrl: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        TeamLogo(name = name, logoUrl = logoUrl)
        Text(
            text = name,
            color = VisionColors.TextPrimary,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TeamLogo(name: String, logoUrl: String?) {
    if (!logoUrl.isNullOrBlank()) {
        AsyncImage(
            model = logoUrl,
            contentDescription = name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(VisionColors.SurfaceElevated)
                .padding(4.dp)
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(VisionColors.SurfaceElevated)
        ) {
            Icon(
                imageVector = Icons.Rounded.SportsSoccer,
                contentDescription = name,
                tint = VisionColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private enum class LiveProbeState(val label: String) {
    CHECKING("Verificando..."),
    ONLINE("Disponible"),
    OFFLINE("No responde")
}

private const val PROBE_CACHE_TTL_MS = 2 * 60 * 1000L
private val liveProbeCache = ConcurrentHashMap<String, Pair<Long, LiveProbeState>>()

private val sportProbeClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(3500, TimeUnit.MILLISECONDS)
        .readTimeout(3500, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
}

private suspend fun probeStreamSource(src: SportSource): LiveProbeState {
    val now = System.currentTimeMillis()
    liveProbeCache[src.streamUrl]?.let { (ts, cachedState) ->
        if (now - ts < PROBE_CACHE_TTL_MS && cachedState != LiveProbeState.CHECKING) {
            return cachedState
        }
    }
    return withContext(Dispatchers.IO) {
        val result = try {
            val reqBuilder = Request.Builder()
                .url(src.streamUrl)
                .header(
                    "User-Agent",
                    src.userAgent?.takeIf { it.isNotBlank() }
                        ?: "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
                )
            src.referer?.takeIf { it.isNotBlank() }?.let { ref ->
                reqBuilder.header("Referer", ref)
            }
            sportProbeClient.newCall(reqBuilder.get().build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    LiveProbeState.OFFLINE
                } else {
                    val contentType = resp.header("Content-Type").orEmpty().lowercase()
                    val bodyStream = resp.body?.byteStream()
                    val buf = ByteArray(256)
                    val read = if (bodyStream != null) runCatching { bodyStream.read(buf) }.getOrDefault(0) else 0
                    val sample = if (read > 0) String(buf, 0, read, Charsets.UTF_8).lowercase() else ""
                    val isHtmlError = sample.contains("<!doctype html") || sample.contains("<html")
                    val looksLikeStream = sample.contains("#extm3u") ||
                        contentType.contains("mpegurl") ||
                        contentType.contains("video") ||
                        contentType.contains("mp2t") ||
                        contentType.contains("octet-stream") ||
                        (!isHtmlError && read > 0)
                    if (looksLikeStream) LiveProbeState.ONLINE else LiveProbeState.OFFLINE
                }
            }
        } catch (_: Exception) {
            LiveProbeState.OFFLINE
        }
        liveProbeCache[src.streamUrl] = System.currentTimeMillis() to result
        result
    }
}

@Composable
private fun SportServerSelectionDialog(
    event: SportEvent,
    orderedSources: List<SportSource>,
    lastWorkingUrl: String?,
    allFailed: Boolean,
    getServerHealth: (String, String) -> ServerHealth,
    serverHealthVersion: Int,
    matchingChannels: List<Channel>,
    customSportsChannels: List<Channel>,
    officialOptions: List<OfficialPlatformOption>,
    onPlayChannel: (List<Channel>, Int) -> Unit,
    onOpenOfficial: (OfficialPlatformOption) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    // Sondeo rápido en paralelo para detectar enlaces caídos antes de esperar 15s en el reproductor
    var probeStates by remember(event.id, orderedSources) {
        val init = orderedSources.associate { src ->
            val cached = liveProbeCache[src.streamUrl]?.takeIf { System.currentTimeMillis() - it.first < PROBE_CACHE_TTL_MS }?.second
            src.streamUrl to (cached ?: LiveProbeState.CHECKING)
        }
        mutableStateOf(init)
    }

    LaunchedEffect(event.id, orderedSources) {
        val toProbe = orderedSources.filter { src ->
            val cached = liveProbeCache[src.streamUrl]
            cached == null || System.currentTimeMillis() - cached.first >= PROBE_CACHE_TTL_MS
        }
        if (toProbe.isNotEmpty()) {
            val results = coroutineScope {
                toProbe.map { src ->
                    async { src.streamUrl to probeStreamSource(src) }
                }.awaitAll()
            }
            val updated = probeStates.toMutableMap()
            results.forEach { (url, st) -> updated[url] = st }
            probeStates = updated
        }
    }

    val displaySources = remember(orderedSources, probeStates, lastWorkingUrl, serverHealthVersion) {
        orderedSources.sortedBy { src ->
            val health = getServerHealth(event.id, src.streamUrl)
            val probe = probeStates[src.streamUrl] ?: LiveProbeState.CHECKING
            when {
                src.streamUrl == lastWorkingUrl && health != ServerHealth.FAILED && probe != LiveProbeState.OFFLINE -> 0
                health != ServerHealth.FAILED && probe == LiveProbeState.ONLINE -> 1
                health != ServerHealth.FAILED && probe == LiveProbeState.CHECKING -> 2
                health != ServerHealth.FAILED -> 3
                else -> 4
            }
        }
    }

    val playableEventChannels = remember(event, displaySources) { event.toPlayableChannels(displaySources) }
    val rememberedIdx = remember(displaySources, lastWorkingUrl, serverHealthVersion, probeStates) {
        if (lastWorkingUrl == null) -1
        else displaySources.indexOfFirst {
            it.streamUrl == lastWorkingUrl &&
                getServerHealth(event.id, it.streamUrl) != ServerHealth.FAILED &&
                probeStates[it.streamUrl] != LiveProbeState.OFFLINE
        }
    }
    var showAllServers by remember(event.id, rememberedIdx) { mutableStateOf(rememberedIdx < 0) }
    val allProbedOffline = displaySources.isNotEmpty() && displaySources.all { probeStates[it.streamUrl] == LiveProbeState.OFFLINE }
    val noPublicServers = displaySources.isEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VisionColors.Surface,
        titleContentColor = Color.White,
        textContentColor = VisionColors.TextSecondary,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val heading = if (event.awayTeam.isNotBlank()) "${event.homeTeam} vs ${event.awayTeam}" else event.homeTeam
                Text(heading, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(
                    "${event.league} · ${event.time}${event.score?.let { " · $it" } ?: ""}",
                    color = VisionColors.Gold,
                    fontSize = 12.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (noPublicServers || allFailed || allProbedOffline) {
                    val notice = when {
                        noPublicServers -> "No hay señales públicas activas para este partido en este momento (se filtraron enlaces vencidos o bloqueados). Probá las plataformas oficiales o tu lista M3U."
                        allProbedOffline -> "Ningún servidor público responde en este momento. Probá las plataformas oficiales o reintentá más tarde."
                        else -> "Ningún servidor disponible en este momento. Probá otro evento o reintentá más tarde."
                    }
                    Surface(
                        color = VisionColors.Error.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VisionColors.Error.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = notice,
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (rememberedIdx >= 0 && playableEventChannels.isNotEmpty()) {
                    val savedSrc = displaySources[rememberedIdx]
                    Surface(
                        color = VisionColors.Accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VisionColors.Accent.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Último usado (funcionó): ${savedSrc.serverName}",
                                color = VisionColors.Accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onPlayChannel(playableEventChannels, rememberedIdx) },
                                    colors = ButtonDefaults.buttonColors(containerColor = VisionColors.Accent, contentColor = Color.Black),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Usar el de antes", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { showAllServers = true },
                                    border = BorderStroke(1.dp, VisionColors.Border),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cambiar servidor", fontSize = 12.sp, color = Color.White)
                                }
                            }
                        }
                    }
                }

                if (playableEventChannels.isNotEmpty() && showAllServers) {
                    Text("Seleccioná un servidor (Media3):", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    playableEventChannels.forEachIndexed { idx, _ ->
                        val src = displaySources[idx]
                        val health = getServerHealth(event.id, src.streamUrl)
                        val probe = probeStates[src.streamUrl] ?: LiveProbeState.CHECKING
                        val badgeText = when {
                            health == ServerHealth.FAILED -> health.label
                            health == ServerHealth.WORKED -> "${health.label} · ${probe.label}"
                            else -> probe.label
                        }
                        val badgeColor = when {
                            health == ServerHealth.FAILED || probe == LiveProbeState.OFFLINE -> VisionColors.Error
                            health == ServerHealth.WORKED || probe == LiveProbeState.ONLINE -> VisionColors.Accent
                            else -> VisionColors.Gold
                        }
                        val btnColor = if (health == ServerHealth.FAILED || probe == LiveProbeState.OFFLINE) VisionColors.SurfaceElevated else VisionColors.Primary
                        Button(
                            onClick = { onPlayChannel(playableEventChannels, idx) },
                            colors = ButtonDefaults.buttonColors(containerColor = btnColor, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        src.serverName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = badgeText,
                                    color = badgeColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                if (matchingChannels.isNotEmpty()) {
                    Text("Canales en Vivo de tu lista:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    matchingChannels.take(4).forEachIndexed { idx, ch ->
                        OutlinedButton(
                            onClick = { onPlayChannel(matchingChannels, idx) },
                            border = BorderStroke(1.dp, VisionColors.Gold),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = VisionColors.Gold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(ch.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                if (customSportsChannels.isNotEmpty()) {
                    Text("Tu lista M3U deportiva:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    customSportsChannels.take(4).forEachIndexed { idx, ch ->
                        OutlinedButton(
                            onClick = { onPlayChannel(customSportsChannels, idx) },
                            border = BorderStroke(1.dp, VisionColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(ch.name, color = VisionColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else {
                    TextButton(onClick = onOpenSettings) {
                        Text("Configurar URL M3U deportiva opcional en Ajustes", color = VisionColors.Gold, fontSize = 12.sp)
                    }
                }

                Text("Plataformas oficiales:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                officialOptions.forEach { opt ->
                    OutlinedButton(
                        onClick = { onOpenOfficial(opt) },
                        border = BorderStroke(1.dp, VisionColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = VisionColors.Gold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(opt.name, color = VisionColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = VisionColors.TextSecondary)
            }
        }
    )
}

private fun openOfficialPlatform(context: Context, option: OfficialPlatformOption) {
    val launchIntent = option.packageName?.let { pkg ->
        runCatching { context.packageManager.getLaunchIntentForPackage(pkg) }.getOrNull()
    }
    if (launchIntent != null) {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            context.startActivity(launchIntent)
            return
        }
    }
    val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(option.url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(viewIntent) }.isFailure) {
        Toast.makeText(
            context,
            "No hay app ni navegador disponible para abrir ${option.name}",
            Toast.LENGTH_SHORT
        ).show()
    }
}

private const val LPF_PLAY_PACKAGE_OFFICIAL = "com.univtec.lpf.app"
private const val LPF_PLAY_PACKAGE_FALLBACK = "ar.gob.afa.lpfplay"
private const val LPF_PLAY_WEB_URL = "https://www.lpfplay.com.ar"

@Composable
private fun SportFilterChip(
    label: String,
    selected: Boolean,
    selectedColor: Color,
    selectedContentColor: Color,
    leadingIcon: ImageVector? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor = when {
        focused && selected && selectedColor == VisionColors.Gold -> Color.White
        focused -> VisionColors.BorderFocused
        selected -> selectedColor
        else -> VisionColors.Border
    }
    val contentColor = if (selected) selectedContentColor else VisionColors.TextSecondary
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) selectedColor else VisionColors.SurfaceCard,
        border = BorderStroke(if (focused) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .height(31.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                color = contentColor,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompactHeaderActionButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (focused) VisionColors.SurfaceCardFocused else VisionColors.SurfaceCard,
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) VisionColors.BorderFocused else VisionColors.Border
        ),
        modifier = Modifier
            .height(32.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .onFocusChanged { focused = it.isFocused }
            .focusable(enabled = enabled)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = VisionColors.Gold,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                color = VisionColors.TextPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LpfPlayCompactButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (focused) Color(0xFF16324F) else Color(0xFF10243A),
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) VisionColors.BorderFocused else Color(0xFF2D6CA2)
        ),
        modifier = modifier
            .height(32.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.SportsSoccer,
                contentDescription = null,
                tint = Color(0xFF74ACDF),
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Ver Fútbol Argentino (LPF Play)",
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = "Abrir LPF Play",
                tint = VisionColors.Gold,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

private fun openLpfPlay(context: Context) {
    val candidates = listOf(LPF_PLAY_PACKAGE_OFFICIAL, LPF_PLAY_PACKAGE_FALLBACK)
    for (pkg in candidates) {
        val launchIntent = runCatching { context.packageManager.getLaunchIntentForPackage(pkg) }.getOrNull()
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(launchIntent) }.isSuccess) {
                return
            }
        }
    }
    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(LPF_PLAY_WEB_URL)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(webIntent) }.isFailure) {
        Toast.makeText(
            context,
            "No se pudo abrir LPF Play ni el navegador. Instalala desde Google Play.",
            Toast.LENGTH_SHORT
        ).show()
    }
}
