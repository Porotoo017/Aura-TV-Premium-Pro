package com.vision.tv.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vision.tv.data.CatalogRepository
import com.vision.tv.data.ChannelRepository
import com.vision.tv.data.SourcesRepository
import com.vision.tv.data.model.Channel
import com.vision.tv.data.model.TmdbCatalogEntity
import com.vision.tv.data.remote.WatchProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    val isSearching: Boolean = false,
    val isLoadingMoreMovies: Boolean = false,
    val isLoadingMoreSeries: Boolean = false,
    val error: String? = null,
    val channels: List<Channel> = emptyList(),
    val movies: List<TmdbCatalogEntity> = emptyList(),
    val series: List<TmdbCatalogEntity> = emptyList(),
    val freeVodItems: List<Channel> = emptyList(),
    val searchResults: List<TmdbCatalogEntity> = emptyList(),
    val selectedImdbRating: String? = null,
    val selectedTrailerUrl: String? = null,
    val selectedProvidersAr: List<WatchProvider> = emptyList(),
    val isLoadingDetails: Boolean = false,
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

    private var searchJob: Job? = null
    private var moviesPage = 5
    private var seriesPage = 5

    init {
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

        viewModelScope.launch {
            catalogRepository.getSeries("AR")
                .catch { err -> Timber.w(err, "Error cargando series TMDB") }
                .collect { list ->
                    _state.update { current -> current.copy(series = list) }
                }
        }

        viewModelScope.launch {
            repository.getFavoriteIds()
                .catch { }
                .collect { ids ->
                    _state.update { it.copy(favoriteIds = ids.toSet()) }
                }
        }

        viewModelScope.launch {
            val freeVod = runCatching { catalogRepository.fetchFreeFullVod() }.getOrDefault(emptyList())
            _state.update { it.copy(freeVodItems = freeVod) }
        }
        refreshCatalog(forceRefresh = false)
    }

    fun selectSection(sectionName: String) {
        _state.update { it.copy(activeSectionName = sectionName) }
    }

    fun updateSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _state.update { it.copy(isSearching = false, searchResults = emptyList()) }
            return
        }
        _state.update { it.copy(isSearching = true) }
        searchJob = viewModelScope.launch {
            delay(350)
            val remoteResults = runCatching { catalogRepository.searchAll(trimmed) }
                .getOrDefault(emptyList())
            if (_state.value.searchQuery.trim() == trimmed) {
                _state.update {
                    it.copy(
                        isSearching = false,
                        searchResults = remoteResults
                    )
                }
            }
        }
    }

    fun loadMoreMovies() {
        if (_state.value.isLoadingMoreMovies) return
        val nextPage = moviesPage + 1
        _state.update { it.copy(isLoadingMoreMovies = true) }
        viewModelScope.launch {
            val added = runCatching { catalogRepository.loadMoreMovies(nextPage) }.getOrDefault(0)
            if (added > 0) moviesPage = nextPage
            _state.update { it.copy(isLoadingMoreMovies = false) }
        }
    }

    fun loadMoreSeries() {
        if (_state.value.isLoadingMoreSeries) return
        val nextPage = seriesPage + 1
        _state.update { it.copy(isLoadingMoreSeries = true) }
        viewModelScope.launch {
            val added = runCatching { catalogRepository.loadMoreSeries(nextPage) }.getOrDefault(0)
            if (added > 0) seriesPage = nextPage
            _state.update { it.copy(isLoadingMoreSeries = false) }
        }
    }

    fun loadMediaDetails(item: TmdbCatalogEntity) {
        _state.update {
            it.copy(
                selectedImdbRating = item.imdbRating,
                selectedTrailerUrl = null,
                selectedProvidersAr = emptyList(),
                isLoadingDetails = true
            )
        }
        viewModelScope.launch {
            val rating = if (item.imdbRating.isNullOrBlank()) {
                runCatching { catalogRepository.fetchImdbRating(item) }.getOrNull()
            } else item.imdbRating
            val trailer = runCatching { catalogRepository.fetchTrailerUrl(item) }.getOrNull()
            val providers = runCatching { catalogRepository.fetchWatchProvidersAr(item)?.flatrate.orEmpty() }.getOrDefault(emptyList())
            _state.update {
                it.copy(
                    selectedImdbRating = rating ?: it.selectedImdbRating,
                    selectedTrailerUrl = trailer,
                    selectedProvidersAr = providers,
                    isLoadingDetails = false
                )
            }
        }
    }

    fun clearSelectedMediaDetails() {
        _state.update {
            it.copy(
                selectedImdbRating = null,
                selectedTrailerUrl = null,
                selectedProvidersAr = emptyList(),
                isLoadingDetails = false
            )
        }
    }

    fun refreshCatalog(forceRefresh: Boolean = true) {
        if (_state.value.isPreloading) return
        _state.update { it.copy(isPreloading = true, error = null) }
        viewModelScope.launch {
            val syncRes = runCatching { sourcesRepository.syncIntoDatabase(forceRefresh = forceRefresh) }
                .getOrElse { Result.failure(it) }

            syncRes.onFailure { err -> Timber.w(err, "No se pudo actualizar sources.json nacional") }

            if (forceRefresh) {
                moviesPage = 5
                seriesPage = 5
                runCatching { catalogRepository.syncMovies("AR", pages = 1..5) }
                runCatching { catalogRepository.syncSeries("AR", pages = 1..5) }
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
