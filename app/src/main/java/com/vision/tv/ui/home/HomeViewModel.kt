package com.vision.tv.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vision.tv.data.CatalogRepository
import com.vision.tv.data.ChannelRepository
import com.vision.tv.data.SourcesRepository
import com.vision.tv.data.model.Channel
import com.vision.tv.data.model.TmdbCatalogEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

data class HomeUiState(
    val isLoading: Boolean = true,
    val isPreloading: Boolean = false,
    val error: String? = null,
    val channels: List<Channel> = emptyList(),
    val movies: List<TmdbCatalogEntity> = emptyList(),
    val series: List<TmdbCatalogEntity> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val activeSectionName: String = "HOME",
    val searchQuery: String = ""
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: ChannelRepository,
    private val sourcesRepository: SourcesRepository,
    private val catalogRepository: CatalogRepository
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        // 1. Observar canales en vivo desde Room (poblado por sources.json remoto/local)
        viewModelScope.launch {
            repository.getChannels()
                .catch { err ->
                    Timber.e(err, "Error observando canales")
                    _state.update { it.copy(isLoading = false, error = err.message ?: "Error al cargar canales") }
                }
                .collect { list ->
                    _state.update { current ->
                        current.copy(
                            isLoading = list.isEmpty() && current.movies.isEmpty() && current.isPreloading,
                            channels = list,
                            error = if (list.isNotEmpty()) null else current.error
                        )
                    }
                }
        }

        // 2. Observar películas reales desde TMDB + OMDb (Room cache + onStart sync)
        viewModelScope.launch {
            catalogRepository.getMovies("AR")
                .catch { err -> Timber.w(err, "Error cargando películas TMDB") }
                .collect { list ->
                    _state.update { current ->
                        current.copy(
                            movies = list,
                            isLoading = current.channels.isEmpty() && list.isEmpty() && current.isPreloading
                        )
                    }
                }
        }

        // 3. Observar series reales desde TMDB + OMDb
        viewModelScope.launch {
            catalogRepository.getSeries("AR")
                .catch { err -> Timber.w(err, "Error cargando series TMDB") }
                .collect { list ->
                    _state.update { current -> current.copy(series = list) }
                }
        }

        // 4. Observar favoritos
        viewModelScope.launch {
            repository.getFavoriteIds()
                .catch { }
                .collect { ids ->
                    _state.update { it.copy(favoriteIds = ids.toSet()) }
                }
        }

        // 5. Sincronizar canales reales desde sources.json (caché 1h + fallback APK)
        refreshCatalog(forceRefresh = false)
    }

    fun selectSection(sectionName: String) {
        _state.update { it.copy(activeSectionName = sectionName, searchQuery = "") }
    }

    fun updateSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun refreshCatalog(forceRefresh: Boolean = true) {
        if (_state.value.isPreloading) return
        _state.update { it.copy(isPreloading = true, error = null) }
        viewModelScope.launch {
            // Cargar sources.json (GitHub Raw -> caché 1h -> asset local del APK)
            val syncRes = runCatching { sourcesRepository.syncIntoDatabase(forceRefresh = forceRefresh) }
                .getOrElse { Result.failure(it) }

            val loadedCount = syncRes.getOrDefault(0)
            if (loadedCount == 0 && _state.value.channels.isEmpty()) {
                // Fallback directo a la API en vivo de iptv-org si sources.json vino vacío
                runCatching { catalogRepository.syncLiveChannels("AR") }
            }

            if (forceRefresh) {
                runCatching { catalogRepository.syncMovies("AR") }
                runCatching { catalogRepository.syncSeries("AR") }
            }

            _state.update { current ->
                current.copy(
                    isPreloading = false,
                    isLoading = false,
                    error = if (current.channels.isEmpty() && current.movies.isEmpty()) {
                        "No se pudo cargar contenido. Tocá Actualizar para reintentar."
                    } else null
                )
            }
        }
    }

    fun toggleFavorite(channelId: String) {
        viewModelScope.launch {
            runCatching { repository.toggleFavorite(channelId) }
        }
    }
}
