package com.vision.tv.player

import android.view.KeyEvent as NativeKeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.vision.tv.data.model.Channel
import com.vision.tv.data.remote.StreamHeadersRegistry
import com.vision.tv.ui.theme.VisionColors
import kotlinx.coroutines.delay

private enum class ActivePlaybackMode {
    PRIMARY,
    BACKUP_HLS,
    YOUTUBE
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    playlist: List<Channel>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onBack: () -> Unit,
    viewModel: PlayerViewModel
) {
    val channel = playlist.getOrNull(currentIndex)
    val channelId = channel?.id.orEmpty()
    val primaryUrl = channel?.url.orEmpty()
    val backupUrl = channel?.backupUrl?.takeIf { it.isNotBlank() && it != primaryUrl }
    val youtubeUrl = channel?.youtubeUrl?.takeIf { it.isNotBlank() }
        ?: primaryUrl.takeIf { YouTubeHelper.isYouTubeUrl(it) }
    val channelTitle = channel?.name.orEmpty()
    val channelGroup = channel?.group.orEmpty()
    val isSportStream = channel?.sourceType == "sport"
    val isArchiveVod = channel?.sourceType == "archive" ||
        (!primaryUrl.contains(".m3u8", ignoreCase = true) && primaryUrl.endsWith(".mp4", ignoreCase = true))
    val effectiveYoutubeUrl = if (isArchiveVod) null else youtubeUrl
    val canZap = playlist.size > 1

    var mode by remember(channelId, primaryUrl) {
        mutableStateOf(
            if (!isArchiveVod && YouTubeHelper.isYouTubeUrl(primaryUrl)) ActivePlaybackMode.YOUTUBE
            else ActivePlaybackMode.PRIMARY
        )
    }

    val activeUrl = when (mode) {
        ActivePlaybackMode.PRIMARY -> primaryUrl
        ActivePlaybackMode.BACKUP_HLS -> backupUrl ?: primaryUrl
        ActivePlaybackMode.YOUTUBE -> youtubeUrl ?: primaryUrl
    }

    val controllerState by viewModel.playerState.collectAsState()
    val playerFocusRequester = remember { FocusRequester() }
    var showControls by remember(channelId, mode) { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }

    val qualityLabel = (controllerState as? PlayerState.Ready)?.qualityLabel.orEmpty()

    LaunchedEffect(controllerState, mode, backupUrl, effectiveYoutubeUrl, isArchiveVod, isSportStream, activeUrl) {
        if (isSportStream) {
            val hdr = StreamHeadersRegistry.get(activeUrl)
            when (controllerState) {
                is PlayerState.Ready -> {
                    viewModel.markSportServerSuccess(hdr?.eventId, hdr?.serverName, activeUrl)
                }
                is PlayerState.Error -> {
                    viewModel.markSportServerFailed(hdr?.eventId, activeUrl)
                }
                else -> Unit
            }
            return@LaunchedEffect
        }
        if (controllerState is PlayerState.Error) {
            when (mode) {
                ActivePlaybackMode.PRIMARY -> {
                    when {
                        backupUrl != null -> mode = ActivePlaybackMode.BACKUP_HLS
                        !isArchiveVod && effectiveYoutubeUrl != null -> mode = ActivePlaybackMode.YOUTUBE
                    }
                }
                ActivePlaybackMode.BACKUP_HLS -> {
                    if (!isArchiveVod && effectiveYoutubeUrl != null) mode = ActivePlaybackMode.YOUTUBE
                }
                ActivePlaybackMode.YOUTUBE -> Unit
            }
        }
    }

    BackHandler {
        viewModel.resetPlayer()
        onBack()
    }

    LaunchedEffect(activeUrl, showControls, interactionTick) {
        if (showControls) {
            delay(3200)
            showControls = false
        }
    }

    if (!isArchiveVod && mode == ActivePlaybackMode.YOUTUBE && !effectiveYoutubeUrl.isNullOrBlank()) {
        LaunchedEffect(effectiveYoutubeUrl) {
            viewModel.stop()
        }
        YouTubePlayerView(
            url = effectiveYoutubeUrl,
            channelTitle = channelTitle,
            channelGroup = if (channelGroup.isNotBlank()) "$channelGroup · YouTube en Vivo" else "YouTube en Vivo",
            canZap = canZap,
            onPrevChannel = { onSelectIndex(currentIndex - 1) },
            onNextChannel = { onSelectIndex(currentIndex + 1) },
            onBack = {
                viewModel.stop()
                onBack()
            }
        )
        return
    }

    LaunchedEffect(activeUrl) {
        if (activeUrl.isNotBlank()) {
            val hdr = StreamHeadersRegistry.get(activeUrl)
            viewModel.play(
                url = activeUrl,
                isVod = isArchiveVod,
                referer = hdr?.referer,
                userAgent = hdr?.userAgent
            )
        }
        runCatching { playerFocusRequester.requestFocus() }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.resetPlayer()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(playerFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == NativeKeyEvent.ACTION_DOWN) {
                    when (keyEvent.nativeKeyEvent.keyCode) {
                        NativeKeyEvent.KEYCODE_BACK,
                        NativeKeyEvent.KEYCODE_ESCAPE -> {
                            viewModel.resetPlayer()
                            onBack()
                            true
                        }
                        NativeKeyEvent.KEYCODE_DPAD_UP,
                        NativeKeyEvent.KEYCODE_CHANNEL_UP -> {
                            if (canZap) {
                                onSelectIndex(currentIndex - 1)
                                true
                            } else false
                        }
                        NativeKeyEvent.KEYCODE_DPAD_DOWN,
                        NativeKeyEvent.KEYCODE_CHANNEL_DOWN -> {
                            if (canZap) {
                                onSelectIndex(currentIndex + 1)
                                true
                            } else false
                        }
                        NativeKeyEvent.KEYCODE_DPAD_LEFT,
                        NativeKeyEvent.KEYCODE_MEDIA_REWIND -> {
                            if (isArchiveVod) {
                                viewModel.seekBy(-15_000L)
                                showControls = true
                                interactionTick++
                                true
                            } else false
                        }
                        NativeKeyEvent.KEYCODE_DPAD_RIGHT,
                        NativeKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                            if (isArchiveVod) {
                                viewModel.seekBy(15_000L)
                                showControls = true
                                interactionTick++
                                true
                            } else false
                        }
                        NativeKeyEvent.KEYCODE_DPAD_CENTER,
                        NativeKeyEvent.KEYCODE_ENTER,
                        NativeKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                            if (isArchiveVod) {
                                viewModel.togglePlayPause()
                            }
                            showControls = !showControls
                            interactionTick++
                            true
                        }
                        else -> {
                            showControls = true
                            interactionTick++
                            false
                        }
                    }
                } else false
            }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                PlayerView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    useController = isArchiveVod
                    controllerShowTimeoutMs = 3500
                    controllerAutoShow = isArchiveVod
                    keepScreenOn = true
                    isFocusable = isArchiveVod
                    isFocusableInTouchMode = isArchiveVod
                    player = viewModel.getPlayer()
                    setOnTouchListener { _, event ->
                        if (event.action == MotionEvent.ACTION_DOWN) {
                            showControls = !showControls
                            interactionTick++
                        }
                        false
                    }
                }
            },
            update = { playerView ->
                if (playerView.player !== viewModel.getPlayer()) {
                    playerView.player = viewModel.getPlayer()
                }
            }
        )

        if (controllerState is PlayerState.Buffering || controllerState is PlayerState.Retrying) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(
                        color = VisionColors.Gold,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        text = when (controllerState) {
                            is PlayerState.Retrying -> "Probando señal alternativa..."
                            else -> when {
                                isArchiveVod -> "Cargando película completa..."
                                mode == ActivePlaybackMode.BACKUP_HLS -> "Conectando señal respaldo..."
                                else -> "Conectando en vivo..."
                            }
                        },
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }
            }
        }

        if (controllerState is PlayerState.Error) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = VisionColors.Surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, VisionColors.Border),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = VisionColors.Primary, modifier = Modifier.size(34.dp))
                    Text(
                        if (isArchiveVod || isSportStream) "No se pudo reproducir" else "Señal temporalmente caída",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    val errorCode = (controllerState as? PlayerState.Error)?.code.orEmpty()
                    val isTimeout = errorCode.contains("TIMEOUT", ignoreCase = true)
                    Text(
                        when {
                            isSportStream && isTimeout -> "Se agotó el tiempo de espera (15s). Podés reintentar o probar otro servidor."
                            isSportStream -> "El servidor falló ($errorCode) y quedó marcado. Probá otro servidor o volvé."
                            isArchiveVod -> "El archivo MP4 no respondió. Podés reintentar o elegir otro título."
                            else -> "Este canal no respondió en este momento."
                        },
                        color = VisionColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isSportStream && canZap) {
                            Button(
                                onClick = {
                                    viewModel.resetPlayer()
                                    onSelectIndex(currentIndex + 1)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = VisionColors.Primary)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Probar otro servidor")
                            }
                            if (isTimeout) {
                                OutlinedButton(onClick = {
                                    val hdr = StreamHeadersRegistry.get(activeUrl)
                                    viewModel.play(
                                        url = activeUrl,
                                        isVod = false,
                                        referer = hdr?.referer,
                                        userAgent = hdr?.userAgent
                                    )
                                }) {
                                    Text("Reintentar", color = VisionColors.TextPrimary)
                                }
                            }
                            OutlinedButton(onClick = {
                                viewModel.resetPlayer()
                                onBack()
                            }) {
                                Text("Volver", color = VisionColors.Gold)
                            }
                        } else {
                            Button(
                                onClick = {
                                    val hdr = StreamHeadersRegistry.get(activeUrl)
                                    viewModel.play(
                                        url = activeUrl,
                                        isVod = isArchiveVod,
                                        referer = hdr?.referer,
                                        userAgent = hdr?.userAgent
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = VisionColors.Primary)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reintentar")
                            }
                            if (isArchiveVod || isSportStream) {
                                OutlinedButton(onClick = {
                                    viewModel.resetPlayer()
                                    onBack()
                                }) {
                                    Text(if (isSportStream) "Volver" else "Elegir otro", color = VisionColors.Gold)
                                }
                            } else if (!effectiveYoutubeUrl.isNullOrBlank()) {
                                OutlinedButton(onClick = { mode = ActivePlaybackMode.YOUTUBE }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = VisionColors.Gold, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("YouTube", color = VisionColors.Gold)
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        onClick = {
                            viewModel.resetPlayer()
                            onBack()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = VisionColors.SurfaceElevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, VisionColors.Border)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp).size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = channelTitle,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(VisionColors.Accent, CircleShape)
                            )
                            Text(
                                text = qualityLabel.ifBlank {
                                    when {
                                        isArchiveVod -> "Internet Archive · MP4"
                                        mode == ActivePlaybackMode.BACKUP_HLS -> "HD Respaldo"
                                        else -> "HD En Vivo"
                                    }
                                },
                                color = VisionColors.Gold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (!isArchiveVod && !effectiveYoutubeUrl.isNullOrBlank()) {
                    Surface(
                        onClick = {
                            interactionTick++
                            mode = ActivePlaybackMode.YOUTUBE
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = VisionColors.Primary.copy(alpha = 0.92f)
                    ) {
                        Text(
                            text = "YouTube",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        if (canZap) {
            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Canal ${currentIndex + 1} / ${playlist.size}",
                        color = Color.LightGray,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            onClick = {
                                interactionTick++
                                onSelectIndex(currentIndex - 1)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = VisionColors.SurfaceElevated.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, VisionColors.Border)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Anterior",
                                tint = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp).size(20.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                interactionTick++
                                onSelectIndex(currentIndex + 1)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = VisionColors.Primary.copy(alpha = 0.92f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Siguiente",
                                tint = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp).size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
