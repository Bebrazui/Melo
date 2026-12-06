package com.melo.music.ui

import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.melo.music.extractor.TrackItem
import com.melo.music.recommend.Recommender
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel : ViewModel() {

    private val _personalizedShelves = MutableStateFlow(Recommender.cachedShelves)
    val personalizedShelves: StateFlow<List<Pair<String, List<TrackItem>>>> = _personalizedShelves.asStateFlow()

    private val _quickPicks = MutableStateFlow(Recommender.cachedQuickPicks)
    val quickPicks: StateFlow<List<TrackItem>> = _quickPicks.asStateFlow()

    private val _shelvesLoading = MutableStateFlow(Recommender.cachedShelves.isEmpty())
    val shelvesLoading: StateFlow<Boolean> = _shelvesLoading.asStateFlow()

    private val _quickPicksLoading = MutableStateFlow(Recommender.cachedQuickPicks.isEmpty())
    val quickPicksLoading: StateFlow<Boolean> = _quickPicksLoading.asStateFlow()

    val shelfCache = mutableStateMapOf<String, List<TrackItem>>()

    fun ensureLoaded(
        fallbackTracks: List<TrackItem>,
        onLoadShelf: suspend (String) -> List<TrackItem>,
        onRelatedTracks: suspend (TrackItem) -> List<TrackItem>,
    ) {
        if (_personalizedShelves.value.isEmpty()) {
            _shelvesLoading.value = true
            viewModelScope.launch {
                try {
                    _personalizedShelves.value = Recommender.generatePersonalizedShelves(onLoadShelf, onRelatedTracks)
                } finally {
                    _shelvesLoading.value = false
                }
            }
        } else {
            _shelvesLoading.value = false
        }

        if (_quickPicks.value.isEmpty()) {
            _quickPicksLoading.value = true
            viewModelScope.launch {
                try {
                    _quickPicks.value = Recommender.generateQuickPicks(
                        fallbackTracks = fallbackTracks,
                        related = onRelatedTracks,
                    )
                } finally {
                    _quickPicksLoading.value = false
                }
            }
        } else {
            _quickPicksLoading.value = false
        }
    }
}
