package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.UserDataSource
import com.example.data.model.EpisodeItem
import com.example.data.model.EpisodeServer
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.MovieCard
import com.example.data.model.MovieDetail
import com.example.data.model.ResolvedStream
import com.example.data.model.UiState
import com.example.data.scraper.Hh3dRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DetailPlayerViewModel(
    private val userRepo: UserDataSource,
    private val hh3dRepo: Hh3dRepository
) : ViewModel() {

    private val _detailState = MutableStateFlow<UiState<MovieDetail>>(UiState.Loading)
    val detailState: StateFlow<UiState<MovieDetail>> = _detailState.asStateFlow()

    private val _streamState = MutableStateFlow<UiState<ResolvedStream>>(UiState.Loading)
    val streamState: StateFlow<UiState<ResolvedStream>> = _streamState.asStateFlow()

    private val _servers = MutableStateFlow<List<EpisodeServer>>(emptyList())
    val servers: StateFlow<List<EpisodeServer>> = _servers.asStateFlow()

    private val _selectedServerIndex = MutableStateFlow(0)
    val selectedServerIndex: StateFlow<Int> = _selectedServerIndex.asStateFlow()

    private val _selectedEpisode = MutableStateFlow<EpisodeItem?>(null)
    val selectedEpisode: StateFlow<EpisodeItem?> = _selectedEpisode.asStateFlow()

    private val _blockedAdsCount = MutableStateFlow(0)
    val blockedAdsCount: StateFlow<Int> = _blockedAdsCount.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private var currentDetailUrl: String = ""
    private var lastSyncErrorAtMs: Long = 0L

    fun loadMovieDetail(detailUrl: String, forceRefresh: Boolean = false) {
        if (!forceRefresh && currentDetailUrl == detailUrl && _detailState.value is UiState.Success) {
            return
        }
        currentDetailUrl = detailUrl
        viewModelScope.launch {
            _detailState.value = UiState.Loading
            hh3dRepo.fetchMovieDetail(detailUrl)
                .onSuccess { detail ->
                    _detailState.value = UiState.Success(detail)
                    if (detail.servers.isNotEmpty()) {
                        _servers.value = detail.servers
                    }
                }
                .onFailure { err ->
                    _detailState.value = UiState.Error(
                        message = err.localizedMessage ?: "Không thể tải thông tin phim.",
                        causeHint = "Bạn có thể thử đổi tên miền từ bit.ly/hh3d hoặc mở trực tiếp bằng WebView."
                    )
                }
        }
    }

    fun openEpisode(
        movie: MovieDetail,
        episode: EpisodeItem,
        serverIndex: Int = _selectedServerIndex.value,
        forceWebView: Boolean = false
    ) {
        _selectedServerIndex.value = serverIndex.coerceAtLeast(0)
        _selectedEpisode.value = episode
        _blockedAdsCount.value = 0

        if (forceWebView) {
            val origin = Hh3dCatalogDefaults.normalizeOrigin(episode.watchUrl)
            val host = runCatching { java.net.URI(origin).host.orEmpty() }.getOrDefault("")
            _streamState.value = UiState.Success(
                ResolvedStream.EmbedWebView(
                    embedUrl = episode.watchUrl,
                    referer = origin,
                    allowedHosts = setOf(host).filter { it.isNotBlank() }.toSet()
                )
            )
            persistProgress(movie, episode, 0L, 0L, false, preserveExistingIfSameEpisode = true)
            return
        }

        viewModelScope.launch {
            _streamState.value = UiState.Loading
            hh3dRepo.resolveEpisodeStream(episode.watchUrl)
                .onSuccess { (resolved, discoveredServers) ->
                    if (discoveredServers.isNotEmpty()) {
                        _servers.value = discoveredServers
                    }
                    _streamState.value = UiState.Success(resolved)
                    persistProgress(movie, episode, 0L, 0L, false, preserveExistingIfSameEpisode = true)
                }
                .onFailure {
                    // Fallback seamlessly to WebView pointing at episode page
                    val origin = Hh3dCatalogDefaults.normalizeOrigin(episode.watchUrl)
                    val host = runCatching { java.net.URI(origin).host.orEmpty() }.getOrDefault("")
                    _streamState.value = UiState.Success(
                        ResolvedStream.EmbedWebView(
                            embedUrl = episode.watchUrl,
                            referer = origin,
                            allowedHosts = setOf(host).filter { it.isNotBlank() }.toSet()
                        )
                    )
                    persistProgress(movie, episode, 0L, 0L, false, preserveExistingIfSameEpisode = true)
                }
        }
    }

    fun switchServer(index: Int, movie: MovieDetail, forceWebView: Boolean) {
        val list = _servers.value
        val server = list.getOrNull(index) ?: return
        _selectedServerIndex.value = index
        val currentEp = _selectedEpisode.value
        val matchingEp = currentEp?.let { cur ->
            server.episodes.firstOrNull { it.episodeNumber == cur.episodeNumber && cur.episodeNumber > 0 }
                ?: server.episodes.firstOrNull { it.label.equals(cur.label, true) }
        } ?: server.episodes.firstOrNull() ?: return
        openEpisode(movie, matchingEp, index, forceWebView)
    }

    fun fallbackToWebView(episode: EpisodeItem) {
        val origin = Hh3dCatalogDefaults.normalizeOrigin(episode.watchUrl)
        val host = runCatching { java.net.URI(origin).host.orEmpty() }.getOrDefault("")
        _streamState.value = UiState.Success(
            ResolvedStream.EmbedWebView(
                embedUrl = episode.watchUrl,
                referer = origin,
                allowedHosts = setOf(host).filter { it.isNotBlank() }.toSet()
            )
        )
    }

    fun incrementBlockedAds() {
        _blockedAdsCount.value = _blockedAdsCount.value + 1
    }

    fun persistProgress(
        movie: MovieDetail,
        episode: EpisodeItem,
        positionMs: Long,
        durationMs: Long,
        completed: Boolean,
        preserveExistingIfSameEpisode: Boolean = false
    ) {
        val serverName = _servers.value.getOrNull(_selectedServerIndex.value)?.serverName.orEmpty()
        viewModelScope.launch {
            userRepo.saveWatchProgress(
                slugRaw = movie.slug,
                title = movie.title,
                posterUrl = movie.posterUrl,
                detailUrl = movie.detailUrl,
                episodeSlug = episode.slug,
                episodeLabel = episode.label,
                episodeUrl = episode.watchUrl,
                episodeIndex = episode.episodeNumber.coerceAtLeast(1),
                positionMs = positionMs,
                durationMs = durationMs,
                serverName = serverName,
                completed = completed,
                preserveExistingProgressIfSameEpisode = preserveExistingIfSameEpisode
            ).onFailure { err ->
                val now = System.currentTimeMillis()
                if (now - lastSyncErrorAtMs > 15_000L) {
                    lastSyncErrorAtMs = now
                    _toastEvents.emit("Không lưu được lịch sử xem: ${err.localizedMessage ?: "Lỗi đồng bộ."}")
                }
            }
        }
    }

    fun toMovieCard(detail: MovieDetail): MovieCard = MovieCard(
        slug = detail.slug,
        title = detail.title,
        originalTitle = detail.originalTitle,
        posterUrl = detail.posterUrl,
        bannerUrl = detail.bannerUrl,
        detailUrl = detail.detailUrl,
        latestEpisodeLabel = detail.latestEpisodeLabel,
        qualityBadge = detail.qualityBadge,
        audioType = detail.audioType,
        status = detail.status,
        rating = detail.rating,
        postId = detail.postId
    )
}
