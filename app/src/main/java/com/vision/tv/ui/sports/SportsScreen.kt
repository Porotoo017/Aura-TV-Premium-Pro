package com.vision.tv.ui.sports

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsSoccer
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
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
import com.vision.tv.data.remote.OfficialSportsPlatforms
import com.vision.tv.data.remote.SportCategory
import com.vision.tv.data.remote.SportEvent
import com.vision.tv.data.remote.SportEventStatus
import com.vision.tv.ui.theme.VisionColors

private enum class StatusFilter(val label: String) {
    ALL("Todos"),
    LIVE("En Vivo"),
    UPCOMING("Próximos"),
    FINISHED("Finalizados")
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
    matchChannels: (SportEvent) -> List<Channel>,
    onAcceptDisclaimer: () -> Unit,
    onRefresh: () -> Unit,
    onPlayChannel: (List<Channel>, Int) -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var selectedStatus by remember { mutableStateOf(StatusFilter.ALL) }
    var selectedCategory by remember { mutableStateOf<SportCategory?>(null) }
    var selectedEvent by remember { mutableStateOf<SportEvent?>(null) }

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
            val okCategory = selectedCategory == null || ev.sportCategory == selectedCategory
            val okQuery = q.isBlank() ||
                ev.homeTeam.contains(q, ignoreCase = true) ||
                ev.awayTeam.contains(q, ignoreCase = true) ||
                ev.league.contains(q, ignoreCase = true)
            okStatus && okCategory && okQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VisionColors.Background)
    ) {
        // Cabecera compacta + actualización
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Deportes · ${filteredEvents.size} eventos",
                color = VisionColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(
                onClick = onRefresh,
                enabled = !isLoading,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, VisionColors.Border),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = VisionColors.Gold, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Actualizar", color = VisionColors.TextPrimary, fontSize = 12.sp)
            }
        }

        // Filtros de estado
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(StatusFilter.entries) { filter ->
                val selected = selectedStatus == filter
                FilterChip(
                    selected = selected,
                    onClick = { selectedStatus = filter },
                    label = { Text(filter.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (filter == StatusFilter.LIVE) VisionColors.LiveRed else VisionColors.Primary,
                        selectedLabelColor = Color.White,
                        containerColor = VisionColors.SurfaceCard,
                        labelColor = VisionColors.TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = if (selected) VisionColors.Primary else VisionColors.Border
                    )
                )
            }
        }

        // Filtros de categoría
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                val selected = selectedCategory == null
                FilterChip(
                    selected = selected,
                    onClick = { selectedCategory = null },
                    label = { Text("Todas", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VisionColors.Gold,
                        selectedLabelColor = Color.Black,
                        containerColor = VisionColors.SurfaceCard,
                        labelColor = VisionColors.TextSecondary
                    )
                )
            }
            items(SportCategory.entries) { cat ->
                val selected = selectedCategory == cat
                FilterChip(
                    selected = selected,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VisionColors.Gold,
                        selectedLabelColor = Color.Black,
                        containerColor = VisionColors.SurfaceCard,
                        labelColor = VisionColors.TextSecondary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when {
            isLoading && events.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = VisionColors.Gold)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Cargando eventos deportivos...", color = VisionColors.TextSecondary, fontSize = 14.sp)
                    }
                }
            }

            filteredEvents.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(Icons.Rounded.SportsSoccer, contentDescription = null, tint = VisionColors.Gold, modifier = Modifier.size(40.dp))
                        Text(
                            text = error ?: "No hay eventos deportivos para este filtro.",
                            color = VisionColors.TextSecondary,
                            fontSize = 14.sp,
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

            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 290.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredEvents, key = { "${it.sportCategory.name}_${it.id}" }) { event ->
                        SportEventCard(
                            event = event,
                            onClick = { selectedEvent = event }
                        )
                    }
                }
            }
        }
    }

    // Aviso legal la primera vez que se abre la pestaña Deportes
    if (!disclaimerAccepted) {
        AlertDialog(
            onDismissRequest = onAcceptDisclaimer,
            containerColor = VisionColors.Surface,
            titleContentColor = Color.White,
            textContentColor = VisionColors.TextSecondary,
            title = { Text("Aviso legal", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Esta aplicación no transmite ningún canal. Los enlaces y datos de eventos son provistos por terceros. El contenido es propiedad de sus dueños."
                )
            },
            confirmButton = {
                Button(
                    onClick = onAcceptDisclaimer,
                    colors = ButtonDefaults.buttonColors(containerColor = VisionColors.Gold, contentColor = Color.Black)
                ) {
                    Text("Entendido", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Diálogo de opciones de visualización al seleccionar un evento
    selectedEvent?.let { event ->
        val matchingChannels = remember(event, allChannels) { matchChannels(event) }
        val officialOptions = remember(event) { OfficialSportsPlatforms.optionsFor(event) }
        SportEventOptionsDialog(
            event = event,
            matchingChannels = matchingChannels,
            customSportsChannels = customSportsChannels,
            officialOptions = officialOptions,
            onPlayChannel = { list, idx ->
                selectedEvent = null
                onPlayChannel(list, idx)
            },
            onOpenOfficial = { opt ->
                openOfficialPlatform(context, opt)
            },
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
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Liga + Estado / Hora
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${event.sportCategory.label} · ${event.league}",
                    color = VisionColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = statusColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (event.status == SportEventStatus.LIVE) "● ${event.time}" else event.time,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Equipos + Logos + Marcador
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TeamBadge(name = event.homeTeam, logoUrl = event.homeLogo, modifier = Modifier.weight(1f))
                Text(
                    text = event.score ?: "vs",
                    color = if (event.status == SportEventStatus.LIVE) VisionColors.LiveRed else Color.White,
                    fontSize = if (event.score != null) 18.sp else 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
                TeamBadge(name = event.awayTeam, logoUrl = event.awayLogo, modifier = Modifier.weight(1f))
            }

            if (event.broadcasts.isNotEmpty()) {
                Text(
                    text = "Emisión: ${event.broadcasts.joinToString(" · ")}",
                    color = VisionColors.Gold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (!logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(VisionColors.SurfaceElevated)
                    .padding(4.dp)
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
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
        Text(
            text = name,
            color = VisionColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SportEventOptionsDialog(
    event: SportEvent,
    matchingChannels: List<Channel>,
    customSportsChannels: List<Channel>,
    officialOptions: List<OfficialPlatformOption>,
    onPlayChannel: (List<Channel>, Int) -> Unit,
    onOpenOfficial: (OfficialPlatformOption) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VisionColors.Surface,
        titleContentColor = Color.White,
        textContentColor = VisionColors.TextSecondary,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${event.homeTeam} vs ${event.awayTeam}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (matchingChannels.isNotEmpty()) {
                    Text("Canales en Vivo en tu lista (Media3):", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    matchingChannels.take(4).forEachIndexed { idx, ch ->
                        Button(
                            onClick = { onPlayChannel(matchingChannels, idx) },
                            colors = ButtonDefaults.buttonColors(containerColor = VisionColors.Primary, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(ch.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                if (customSportsChannels.isNotEmpty()) {
                    Text("Tu lista M3U de eventos deportivos:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    customSportsChannels.take(4).forEachIndexed { idx, ch ->
                        OutlinedButton(
                            onClick = { onPlayChannel(customSportsChannels, idx) },
                            border = BorderStroke(1.dp, VisionColors.Gold),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = VisionColors.Gold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(ch.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else {
                    TextButton(onClick = onOpenSettings) {
                        Text("Configurar URL M3U deportiva opcional en Ajustes", color = VisionColors.Gold, fontSize = 12.sp)
                    }
                }

                Text("Abrir en plataforma oficial:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
    val started = runCatching { context.startActivity(viewIntent) }.isSuccess
    if (!started) {
        Toast.makeText(
            context,
            "No hay app ni navegador disponible para abrir ${option.name}",
            Toast.LENGTH_SHORT
        ).show()
    }
}
