package com.melo.music.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.melo.music.artists.ArtistSubscriptionManager
import com.melo.music.favorites.FavoritesManager
import com.melo.music.history.HistoryManager
import com.melo.music.playlists.PlaylistManager
import com.melo.music.recommend.TasteProfile
import com.melo.music.stats.YearReviewAggregator
import com.melo.music.stats.YearReviewSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface YearReviewUiState {
    data object Loading : YearReviewUiState
    data class Ready(val summary: YearReviewSummary) : YearReviewUiState
}

class YearReviewViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<YearReviewUiState>(YearReviewUiState.Loading)
    val uiState: StateFlow<YearReviewUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                HistoryManager.historyFlow,
                FavoritesManager.favoritesFlow,
                PlaylistManager.playlistsFlow,
                ArtistSubscriptionManager.subscriptionsFlow,
            ) { history, favorites, playlists, subscriptions ->
                Inputs(history, favorites, playlists, subscriptions)
            }.collect { inputs ->
                recompute(inputs)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            recompute(
                Inputs(
                    history = HistoryManager.getAll(),
                    favorites = FavoritesManager.getAll(),
                    playlists = PlaylistManager.getAll(),
                    subscriptions = ArtistSubscriptionManager.getAll(),
                )
            )
        }
    }

    private suspend fun recompute(inputs: Inputs) {
        val summary = withContext(Dispatchers.Default) {
            val year = HistoryManager.currentYear()
            val playCounts = HistoryManager.getAllPlayCounts()
            val trackedSeconds = HistoryManager.getListeningSeconds(year)
            val profile = TasteProfile.build()
            YearReviewAggregator.aggregate(
                year = year,
                history = inputs.history,
                favorites = inputs.favorites,
                playlists = inputs.playlists,
                subscriptions = inputs.subscriptions,
                playCounts = playCounts,
                trackedSeconds = trackedSeconds,
                tasteProfile = profile,
            )
        }
        _uiState.value = YearReviewUiState.Ready(summary)
    }

    private data class Inputs(
        val history: List<com.melo.music.extractor.TrackItem>,
        val favorites: List<com.melo.music.extractor.TrackItem>,
        val playlists: List<com.melo.music.playlists.Playlist>,
        val subscriptions: List<com.melo.music.extractor.TrackItem>,
    )
}
