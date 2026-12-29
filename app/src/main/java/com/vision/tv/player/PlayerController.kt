package com.vision.tv.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

sealed class PlayerState {
    data object Idle : PlayerState()
    data class Buffering(val isInitialLoad: Boolean) : PlayerState()
    data class Ready(val qualityLabel: String = "") : PlayerState()
    data object Ended : PlayerState()
    data class Retrying(val attempt: Int, val max: Int) : PlayerState()
    data class Error(val code: String) : PlayerState()
}

@Singleton
class PlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var exoPlayer: ExoPlayer? = null
    private var trackSelector: DefaultTrackSelector? = null
    private var playerListener: Player.Listener? = null
    private var retryJob: Job? = null
    private var stallJob: Job? = null
    private var currentUrl: String? = null
    private var hasRenderedFirstFrame = false
    private var currentQualityLabel = ""
    private var retryCount = 0
    private val maxRetries = 2
    private var currentIsVod = false
    private var currentReferer: String? = null
    private var currentUserAgent: String? = null

    private val _state = MutableStateFlow<PlayerState>(PlayerState.Idle)
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val playerOkHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    @OptIn(UnstableApi::class)
    private fun createDataSourceFactory(
        referer: String? = currentReferer,
        userAgent: String? = currentUserAgent
    ): DataSource.Factory {
        val defaultUa =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        val effectiveUa = userAgent?.trim()?.takeIf { it.isNotBlank() } ?: defaultUa
        val cleanRef = referer?.trim()?.takeIf { it.isNotBlank() }
        if (cleanRef != null || userAgent?.isNotBlank() == true) {
            return DefaultHttpDataSource.Factory()
                .setUserAgent(effectiveUa)
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(15_000)
                .apply {
                    if (cleanRef != null) {
                        setDefaultRequestProperties(mapOf("Referer" to cleanRef))
                    }
                }
        }
        return OkHttpDataSource.Factory(playerOkHttpClient)
            .setUserAgent(effectiveUa)
    }

    @OptIn(UnstableApi::class)
    private fun buildMediaSource(url: String) =
        if (
            url.contains(".m3u8", ignoreCase = true) ||
            url.contains("/hls/", ignoreCase = true) ||
            url.contains("/play/", ignoreCase = true) ||
            url.contains("playlist", ignoreCase = true) ||
            url.contains("manifest", ignoreCase = true)
        ) {
            HlsMediaSource.Factory(createDataSourceFactory())
                .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(2))
                .setAllowChunklessPreparation(false)
                .createMediaSource(MediaItem.fromUri(Uri.parse(url)))
        } else {
            DefaultMediaSourceFactory(createDataSourceFactory())
                .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(2))
                .createMediaSource(MediaItem.fromUri(Uri.parse(url)))
        }

    @OptIn(UnstableApi::class)
    private fun buildPlayer(): ExoPlayer {
        val dataSourceFactory = createDataSourceFactory()
        val selector = DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setMaxVideoSize(1920, 1080)
                    .setForceLowestBitrate(false)
                    .setAllowVideoMixedMimeTypeAdaptiveness(true)
                    .setAllowAudioMixedMimeTypeAdaptiveness(true)
            )
        }
        trackSelector = selector

        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(8_000, 24_000, 1_200, 2_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .setBackBuffer(4_000, false)
            .build()

        return ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(selector)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { player ->
                val listener = object : Player.Listener {
                    override fun onRenderedFirstFrame() {
                        hasRenderedFirstFrame = true
                        stallJob?.cancel()
                        _state.value = PlayerState.Ready(currentQualityLabel)
                    }

                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        val h = videoSize.height
                        currentQualityLabel = when {
                            h >= 1000 -> "1080p FHD"
                            h >= 700 -> "720p HD"
                            h >= 460 -> "480p SD"
                            h > 0 -> "${h}p"
                            else -> ""
                        }
                        if (_state.value is PlayerState.Ready) {
                            _state.value = PlayerState.Ready(currentQualityLabel)
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        stallJob?.cancel()
                        Timber.e(error, "Error de reproducción: %s", error.errorCodeName)
                        handleError(error.errorCodeName)
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (currentUrl == null && playbackState == Player.STATE_IDLE) {
                            stallJob?.cancel()
                            _state.value = PlayerState.Idle
                            return
                        }
                        when (playbackState) {
                            Player.STATE_IDLE -> {
                                stallJob?.cancel()
                                _state.value = PlayerState.Idle
                            }
                            Player.STATE_BUFFERING -> {
                                _state.value = PlayerState.Buffering(isInitialLoad = !hasRenderedFirstFrame)
                                startStallWatchdog()
                            }
                            Player.STATE_READY -> {
                                stallJob?.cancel()
                                if (retryCount > 0) retryCount = 0
                                _state.value = PlayerState.Ready(currentQualityLabel)
                            }
                            Player.STATE_ENDED -> {
                                stallJob?.cancel()
                                _state.value = PlayerState.Ended
                            }
                        }
                    }
                }
                playerListener = listener
                player.addListener(listener)
            }
    }

    private fun startStallWatchdog() {
        stallJob?.cancel()
        val watchedUrl = currentUrl ?: return
        stallJob = scope.launch {
            val timeoutMs = if (currentIsVod) VOD_STALL_TIMEOUT_MS else STALL_TIMEOUT_MS
            delay(timeoutMs)
            if (currentUrl == watchedUrl && _state.value is PlayerState.Buffering) {
                Timber.w("Stream congelado >%dms, disparando reintento", timeoutMs)
                handleError("STREAM_TIMEOUT")
            }
        }
    }

    fun getPlayer(): ExoPlayer {
        if (exoPlayer == null) exoPlayer = buildPlayer()
        return exoPlayer!!
    }

    @OptIn(UnstableApi::class)
    fun setQuality(height: Int) {
        val selector = trackSelector ?: return
        if (height <= 0) {
            selector.setParameters(
                selector.buildUponParameters()
                    .setMaxVideoSize(1920, 1080)
                    .setForceLowestBitrate(false)
            )
        } else {
            selector.setParameters(selector.buildUponParameters().setMaxVideoSize(1920, height))
        }
    }

    @OptIn(UnstableApi::class)
    fun play(url: String, startPositionMs: Long = 0L, isVod: Boolean = false, referer: String? = null, userAgent: String? = null) {
        if (url.isBlank()) return
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            _state.value = PlayerState.Error("URL invalida")
            return
        }
        // Al cambiar de evento o servidor, destruir completamente la instancia anterior
        // para no arrastrar buffers viejos, MediaItems ni listeners duplicados.
        if (currentUrl != null && currentUrl != url) {
            resetPlayer()
        } else {
            retryJob?.cancel()
            stallJob?.cancel()
            exoPlayer?.apply {
                playWhenReady = false
                stop()
                clearMediaItems()
            }
        }
        retryCount = 0
        currentUrl = url
        currentIsVod = isVod
        currentReferer = referer
        currentUserAgent = userAgent
        hasRenderedFirstFrame = false
        currentQualityLabel = ""
        _state.value = PlayerState.Buffering(isInitialLoad = true)

        val player = getPlayer()
        player.setMediaSource(buildMediaSource(url))
        if (startPositionMs > 0L) {
            player.seekTo(startPositionMs)
        }
        player.prepare()
        player.playWhenReady = true
        startStallWatchdog()
    }

    fun seekBy(deltaMs: Long) {
        val player = exoPlayer ?: return
        val duration = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = (player.currentPosition + deltaMs).coerceIn(0L, duration)
        player.seekTo(target)
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        player.playWhenReady = !player.playWhenReady
    }

    fun stop() {
        retryJob?.cancel()
        stallJob?.cancel()
        retryCount = 0
        currentUrl = null
        currentReferer = null
        currentUserAgent = null
        hasRenderedFirstFrame = false
        currentQualityLabel = ""
        exoPlayer?.apply {
            playWhenReady = false
            stop()
            clearMediaItems()
        }
        _state.value = PlayerState.Idle
    }

    fun resetPlayer() {
        retryJob?.cancel()
        stallJob?.cancel()
        retryCount = 0
        currentUrl = null
        currentReferer = null
        currentUserAgent = null
        hasRenderedFirstFrame = false
        currentQualityLabel = ""
        exoPlayer?.let { player ->
            runCatching { player.playWhenReady = false }
            runCatching { player.stop() }
            runCatching { player.clearMediaItems() }
            playerListener?.let { listener -> runCatching { player.removeListener(listener) } }
            runCatching { player.release() }
        }
        playerListener = null
        exoPlayer = null
        trackSelector = null
        _state.value = PlayerState.Idle
    }

    fun release() {
        resetPlayer()
        scope.coroutineContext[Job]?.cancel()
    }

    @OptIn(UnstableApi::class)
    private fun handleError(code: String) {
        val url = currentUrl ?: return
        if (retryCount >= maxRetries) {
            _state.value = PlayerState.Error(code)
            return
        }
        retryCount++
        _state.value = PlayerState.Retrying(retryCount, maxRetries)
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(500L)
            if (currentUrl == url) {
                hasRenderedFirstFrame = false
                val player = getPlayer()
                player.stop()
                player.clearMediaItems()
                player.setMediaSource(buildMediaSource(url))
                player.prepare()
                player.playWhenReady = true
                startStallWatchdog()
            }
        }
    }

    companion object {
        private const val STALL_TIMEOUT_MS = 15_000L
        private const val VOD_STALL_TIMEOUT_MS = 20_000L
    }
}
