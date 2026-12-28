package com.nocturne.music.core.components

import com.nocturne.music.core.utils.NocturneLog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nocturne.music.core.music.MusicService
import com.nocturne.music.core.music.SearchResult
import com.nocturne.music.core.data.speeddial.SpeedDialEntry
import com.nocturne.music.core.data.speeddial.SpeedDialPinResult
import com.nocturne.music.core.data.speeddial.SpeedDialRepository
import com.nocturne.music.core.playback.PlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TrackActionViewModel @Inject constructor(
    private val musicService: MusicService,
    private val playbackController: PlaybackController,
    private val speedDialRepository: SpeedDialRepository
) : ViewModel() {

    /** Ranked Speed dial tiles (pinned first, then recent/frequent). */
    val speedDialEntries: StateFlow<List<SpeedDialEntry>> = speedDialRepository.entries

    /** Toggles the pin state for the item's overflow-menu "Pin / Unpin to Speed dial" action. */
    fun toggleSpeedDialPin(entry: SpeedDialEntry, onResult: (SpeedDialPinResult) -> Unit = {}) {
        viewModelScope.launch {
            try {
                onResult(speedDialRepository.togglePin(entry))
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                com.nocturne.music.core.utils.NocturneLog.w("TrackActionViewModel", "Speed dial pin update failed", e)
            }
        }
    }

    fun isQueued(trackId: String): Boolean {
        return playbackController.playbackState.value.queueItems.any { it.mediaId == trackId }
    }

    fun addToQueue(result: SearchResult) {
        viewModelScope.launch {
            try {
                val mediaItem = musicService.buildMediaItem(result)
                playbackController.addToQueue(mediaItem)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                com.nocturne.music.core.utils.NocturneLog.w("Nocturne", "Operation failed", e)
            }
        }
    }
    
    fun removeFromQueue(trackId: String) {
        playbackController.removeFromQueue(trackId)
    }
}
