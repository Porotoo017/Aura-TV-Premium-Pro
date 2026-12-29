package com.vision.tv.player

import androidx.lifecycle.ViewModel
import androidx.media3.common.Player
import com.vision.tv.data.SportsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playerController: PlayerController,
    private val sportsRepository: SportsRepository
) : ViewModel() {

    val playerState = playerController.state

    fun getPlayer(): Player = playerController.getPlayer()

    fun play(
        url: String,
        isVod: Boolean = false,
        referer: String? = null,
        userAgent: String? = null
    ) {
        playerController.play(
            url = url,
            isVod = isVod,
            referer = referer,
            userAgent = userAgent
        )
    }

    fun seekBy(deltaMs: Long) {
        playerController.seekBy(deltaMs)
    }

    fun togglePlayPause() {
        playerController.togglePlayPause()
    }

    fun stop() {
        playerController.stop()
    }

    fun resetPlayer() {
        playerController.resetPlayer()
    }

    fun markSportServerSuccess(eventId: String?, serverName: String?, url: String) {
        if (!eventId.isNullOrBlank()) {
            sportsRepository.markServerSuccess(
                eventId = eventId,
                serverName = serverName.orEmpty().ifBlank { "Servidor" },
                streamUrl = url
            )
        }
    }

    fun markSportServerFailed(eventId: String?, url: String) {
        if (!eventId.isNullOrBlank()) {
            sportsRepository.markServerFailed(eventId = eventId, streamUrl = url)
        }
    }

    override fun onCleared() {
        playerController.resetPlayer()
        super.onCleared()
    }
}
