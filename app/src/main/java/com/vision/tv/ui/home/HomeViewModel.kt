package com.vision.tv.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vision.tv.data.CatalogRepository
import com.vision.tv.data.ChannelRepository
import com.vision.tv.data.SourcesRepository
import com.vision.tv.data.SportsRepository
import com.vision.tv.data.model.Channel
import com.vision.tv.data.model.TmdbCatalogEntity
import com.vision.tv.data.remote.ArchiveItem
import com.vision.tv.data.remote.ServerHealth
import com.vision.tv.data.remote.SportEvent
import com.vision.tv.data.remote.SportSource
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
    val isLoadingArchiveMovies: Boolean = false,
    val isLoadingArchiveSeries: Boolean = false,
    val isLoadingMoreArchiveMovies: Boolean = false,
    val isLoadingMoreArchiveSeries: Boolean = false,
    val isResolvingStream: Boolean = false,
    val streamErrorTitle: String = "Sin video disponible",
    val streamError: String? = null,
    val error: String? = null,
    val channels: List<Channel> = emptyList(),
    val movies: List<TmdbCatalogEntity> = emptyList(),
    val series: List<TmdbCatalogEntity> = emptyList(),
    val archiveMovies: List<ArchiveItem> = emptyList(),
    val archiveSeries: List<ArchiveItem> = emptyList(),
    val archiveSearchMovies: List<ArchiveItem> = emptyList(),
    val archiveSearchSeries: List<ArchiveItem> = emptyList(),
    val sportsEvents: List<SportEvent> = emptyList(),
    val sportsCustomChannels: List<Channel> = emptyList(),
    val isLoadingSports: Boolean = false,
    val sportsError: String? = null,
    val sportsDisclaimerAccepted: Boolean = false,
    val sportsServerHealthVersion: Int = 0,
    val searchResults: List<TmdbCatalogEntity> = emptyList(),
    val selectedImdbRating: String? = null,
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
    private val catalogRepository: CatalogRepository,
    private val sportsRepository: SportsRepository
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var moviesPage = 5
    private var seriesPage = 5
    private var archiveMoviesPage = 1
    private var archiveSeriesPage = 1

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
                            isLoading = list.isEmpty() && current.movies.isEmpty() && current.archiveMovies.isEmpty() && current.isPreloading,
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
                            isLoading = current.channels.isEmpty() && list.isEmpty() && current.archiveMovies.isEmpty() && current.isPreloading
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

        _state.update { it.copy(sportsDisclaimerAccepted = sportsRepository.isLegalDisclaimerAccepted()) }
        viewModelScope.launch {
            sportsRepository.serverHealthVersion.collect { v ->
                _state.update { it.copy(sportsServerHealthVersion = v) }
            }
        }
        loadInitialArchiveCatalog()
        loadSportsEvents(forceRefresh = false)
        refreshCatalog(forceRefresh = false)
    }

    private fun loadInitialArchiveCatalog() {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingArchiveMovies = true) }
            val items = runCatching { catalogRepository.getArchiveMovies(page = 1) }
                .getOrDefault(emptyList())
            archiveMoviesPage = 1
            _state.update {
                it.copy(
                    archiveMovies = items,
                    isLoadingArchiveMovies = false,
                    isLoading = it.isLoading && items.isEmpty()
                )
            }
        }
        viewModelScope.launch {
            _state.update { it.copy(isLoadingArchiveSeries = true) }
            val items = runCatching { catalogRepository.getArchiveSeries(page = 1) }
                .getOrDefault(emptyList())
            archiveSeriesPage = 1
            _state.update {
                it.copy(
                    archiveSeries = items,
                    isLoadingArchiveSeries = false
                )
            }
        }
    }

    fun loadMoreArchiveMovies() {
        if (_state.value.isLoadingMoreArchiveMovies) return
        val nextPage = archiveMoviesPage + 1
        _state.update { it.copy(isLoadingMoreArchiveMovies = true) }
        viewModelScope.launch {
            val extra = runCatching { catalogRepository.getArchiveMovies(page = nextPage) }
                .getOrDefault(emptyList())
            if (extra.isNotEmpty()) {
                archiveMoviesPage = nextPage
                _state.update { current ->
                    current.copy(
                        archiveMovies = (current.archiveMovies + extra).distinctBy { it.identifier },
                        isLoadingMoreArchiveMovies = false
                    )
                }
            } else {
                _state.update { it.copy(isLoadingMoreArchiveMovies = false) }
            }
        }
    }

    fun loadMoreArchiveSeries() {
        if (_state.value.isLoadingMoreArchiveSeries) return
        val nextPage = archiveSeriesPage + 1
        _state.update { it.copy(isLoadingMoreArchiveSeries = true) }
        viewModelScope.launch {
            val extra = runCatching { catalogRepository.getArchiveSeries(page = nextPage) }
                .getOrDefault(emptyList())
            if (extra.isNotEmpty()) {
                archiveSeriesPage = nextPage
                _state.update { current ->
                    current.copy(
                        archiveSeries = (current.archiveSeries + extra).distinctBy { it.identifier },
                        isLoadingMoreArchiveSeries = false
                    )
                }
            } else {
                _state.update { it.copy(isLoadingMoreArchiveSeries = false) }
            }
        }
    }

    fun playArchiveItem(
        item: ArchiveItem,
        groupLabel: String,
        onReady: (Channel) -> Unit
    ) {
        if (_state.value.isResolvingStream) return
        _state.update { it.copy(isResolvingStream = true, streamError = null) }
        viewModelScope.launch {
            val streamUrl = runCatching { catalogRepository.resolveArchiveStreamUrl(item.identifier) }
                .getOrNull()
            if (streamUrl.isNullOrBlank()) {
                _state.update {
                    it.copy(
                        isResolvingStream = false,
                        streamErrorTitle = "Sin video disponible",
                        streamError = "Sin video disponible para \"${item.displayTitle}\". Probá otro título."
                    )
                }
            } else {
                _state.update { it.copy(isResolvingStream = false) }
                onReady(
                    Channel(
                        id = "archive_${item.identifier}",
                        name = item.displayTitle,
                        url = streamUrl,
                        logoUrl = item.posterUrl,
                        group = groupLabel,
                        backupUrl = null,
                        youtubeUrl = null,
                        sourceType = "archive"
                    )
                )
            }
        }
    }

    fun searchAndPlayInArchive(
        item: TmdbCatalogEntity,
        providersAr: List<WatchProvider>,
        onReady: (Channel) -> Unit
    ) {
        if (_state.value.isResolvingStream) return
        val isSeries = item.mediaType == "tv"
        val year = item.releaseDate?.take(4)?.takeIf { it.length == 4 && it.all(Char::isDigit) }
        _state.update { it.copy(isResolvingStream = true, streamError = null) }
        viewModelScope.launch {
            val queries = buildList {
                if (year != null) {
                    add(catalogRepository.buildArchiveSearchQuery(item.title, seriesOnly = isSeries, year = year))
                }
                add(catalogRepository.buildArchiveSearchQuery(item.title, seriesOnly = isSeries, year = null))
            }.distinct()

            var foundChannel: Channel? = null
            for (q in queries) {
                val candidates = runCatching {
                    if (isSeries) catalogRepository.getArchiveSeries(query = q, page = 1, rows = 10)
                    else catalogRepository.getArchiveMovies(query = q, page = 1, rows = 10)
                }.getOrDefault(emptyList())

                for (candidate in candidates.take(3)) {
                    val streamUrl = runCatching {
                        catalogRepository.resolveArchiveStreamUrl(candidate.identifier)
                    }.getOrNull()
                    if (!streamUrl.isNullOrBlank()) {
                        foundChannel = Channel(
                            id = "archive_${candidate.identifier}",
                            name = candidate.displayTitle,
                            url = streamUrl,
                            logoUrl = candidate.posterUrl,
                            group = if (isSeries) "Series Completas" else "Cine Gratis",
                            backupUrl = null,
                            youtubeUrl = null,
                            sourceType = "archive"
                        )
                        break
                    }
                }
                if (foundChannel != null) break
            }

            if (foundChannel != null) {
                _state.update { it.copy(isResolvingStream = false) }
                onReady(foundChannel)
            } else {
                val label = if (isSeries) "serie" else "película"
                val platformNames = providersAr
                    .map { it.providerName.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(3)
                    .joinToString(", ")
                val msg = if (platformNames.isNotBlank()) {
                    "Esta $label no está disponible gratis en Internet Archive. Está disponible en $platformNames."
                } else {
                    "Esta $label no está disponible gratis en Internet Archive. No figura en plataformas oficiales de tu región."
                }
                _state.update {
                    it.copy(
                        isResolvingStream = false,
                        streamErrorTitle = "No disponible gratis",
                        streamError = msg
                    )
                }
            }
        }
    }

    fun clearStreamError() {
        _state.update { it.copy(streamError = null, streamErrorTitle = "Sin video disponible") }
    }

    fun selectSection(sectionName: String) {
        _state.update { it.copy(activeSectionName = sectionName) }
        val activeQuery = _state.value.searchQuery.trim()
        if (activeQuery.length >= 2) {
            updateSearchQuery(activeQuery)
        }
    }

    fun updateSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _state.update {
                it.copy(
                    isSearching = false,
                    searchResults = emptyList(),
                    archiveSearchMovies = emptyList(),
                    archiveSearchSeries = emptyList()
                )
            }
            return
        }
        val activeSection = _state.value.activeSectionName
        _state.update { it.copy(isSearching = true) }
        searchJob = viewModelScope.launch {
            delay(350)
            when (activeSection) {
                "ARCHIVE_MOVIES" -> {
                    val archiveMovQuery = catalogRepository.buildArchiveSearchQuery(trimmed, seriesOnly = false)
                    val archMovies = runCatching {
                        catalogRepository.getArchiveMovies(query = archiveMovQuery, page = 1, rows = 40)
                    }.getOrDefault(emptyList())
                    if (_state.value.searchQuery.trim() == trimmed) {
                        _state.update {
                            it.copy(
                                isSearching = false,
                                archiveSearchMovies = archMovies
                            )
                        }
                    }
                }
                "ARCHIVE_SERIES" -> {
                    val archiveSerQuery = catalogRepository.buildArchiveSearchQuery(trimmed, seriesOnly = true)
                    val archSeries = runCatching {
                        catalogRepository.getArchiveSeries(query = archiveSerQuery, page = 1, rows = 40)
                    }.getOrDefault(emptyList())
                    if (_state.value.searchQuery.trim() == trimmed) {
                        _state.update {
                            it.copy(
                                isSearching = false,
                                archiveSearchSeries = archSeries
                            )
                        }
                    }
                }
                else -> {
                    val archiveMovQuery = catalogRepository.buildArchiveSearchQuery(trimmed, seriesOnly = false)
                    val archiveSerQuery = catalogRepository.buildArchiveSearchQuery(trimmed, seriesOnly = true)
                    val remoteResults = runCatching { catalogRepository.searchAll(trimmed) }
                        .getOrDefault(emptyList())
                    val archMovies = runCatching { catalogRepository.getArchiveMovies(query = archiveMovQuery, page = 1, rows = 24) }
                        .getOrDefault(emptyList())
                    val archSeries = runCatching { catalogRepository.getArchiveSeries(query = archiveSerQuery, page = 1, rows = 24) }
                        .getOrDefault(emptyList())
                    if (_state.value.searchQuery.trim() == trimmed) {
                        _state.update {
                            it.copy(
                                isSearching = false,
                                searchResults = remoteResults,
                                archiveSearchMovies = archMovies,
                                archiveSearchSeries = archSeries
                            )
                        }
                    }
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
                selectedProvidersAr = emptyList(),
                isLoadingDetails = true
            )
        }
        viewModelScope.launch {
            val rating = if (item.imdbRating.isNullOrBlank()) {
                runCatching { catalogRepository.fetchImdbRating(item) }.getOrNull()
            } else item.imdbRating
            val providers = runCatching { catalogRepository.fetchWatchProvidersAr(item)?.flatrate.orEmpty() }
                .getOrDefault(emptyList())
            _state.update {
                it.copy(
                    selectedImdbRating = rating ?: it.selectedImdbRating,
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
                loadInitialArchiveCatalog()
            }

            _state.update { current ->
                current.copy(
                    isPreloading = false,
                    isLoading = false,
                    error = if (current.channels.isEmpty() && current.movies.isEmpty() && current.archiveMovies.isEmpty()) {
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

    fun loadSportsEvents(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingSports = true, sportsError = null) }
            try {
                val events = sportsRepository.getEvents(forceRefresh = forceRefresh)
                val customChannels = sportsRepository.getCustomSportsM3uChannels(forceRefresh = forceRefresh)
                _state.update {
                    it.copy(
                        sportsEvents = events,
                        sportsCustomChannels = customChannels,
                        isLoadingSports = false,
                        sportsError = if (events.isEmpty()) "No se pudieron obtener eventos deportivos en este momento." else null
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                Timber.e(e, "Error cargando eventos deportivos")
                _state.update {
                    it.copy(
                        isLoadingSports = false,
                        sportsError = e.message ?: "Error de red al cargar Deportes."
                    )
                }
            }
        }
    }

    fun acceptSportsDisclaimer() {
        sportsRepository.acceptLegalDisclaimer()
        _state.update { it.copy(sportsDisclaimerAccepted = true) }
    }

    fun matchingLiveChannelsForSport(event: SportEvent): List<Channel> =
        sportsRepository.findMatchingLiveChannels(event, _state.value.channels)

    fun orderedSourcesForSport(event: SportEvent): List<SportSource> =
        sportsRepository.getOrderedSources(event)

    fun serverHealthForSport(eventId: String, streamUrl: String): ServerHealth =
        sportsRepository.getServerHealth(eventId, streamUrl)

    fun lastWorkingServerUrlForSport(eventId: String): String? =
        sportsRepository.getLastWorkingServerUrl(eventId)

    fun allServersFailedForSport(event: SportEvent): Boolean =
        sportsRepository.areAllServersFailed(event)
}
