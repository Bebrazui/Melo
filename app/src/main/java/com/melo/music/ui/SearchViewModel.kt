package com.melo.music.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.melo.music.extractor.ItemKind
import com.melo.music.extractor.TrackItem
import com.melo.music.profile.MeloProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SearchViewModel : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _searchMode = MutableStateFlow(false)
    val searchMode: StateFlow<Boolean> = _searchMode.asStateFlow()

    private val _searchResults = MutableStateFlow<List<TrackItem>>(emptyList())
    val searchResults: StateFlow<List<TrackItem>> = _searchResults.asStateFlow()

    private val _userResults = MutableStateFlow<List<MeloProfile>>(emptyList())
    val userResults: StateFlow<List<MeloProfile>> = _userResults.asStateFlow()

    private val _searchLoading = MutableStateFlow(false)
    val searchLoading: StateFlow<Boolean> = _searchLoading.asStateFlow()

    private val _searchError = MutableStateFlow<String?>(null)
    val searchError: StateFlow<String?> = _searchError.asStateFlow()

    private val _ghostSuggestion = MutableStateFlow("")
    val ghostSuggestion: StateFlow<String> = _ghostSuggestion.asStateFlow()

    private var searchJob: Job? = null
    private var userSearchJob: Job? = null
    private var suggestJob: Job? = null

    fun onQueryChange(newQuery: String, onGetSuggestions: (String) -> List<String>) {
        _query.value = newQuery
        if (newQuery.isBlank()) {
            _searchMode.value = false
            _searchResults.value = emptyList()
            _userResults.value = emptyList()
            _searchError.value = null
            _ghostSuggestion.value = ""
            suggestJob?.cancel()
            return
        }
        startSuggestions(newQuery, onGetSuggestions)
    }

    fun clearSearch() {
        searchJob?.cancel()
        userSearchJob?.cancel()
        suggestJob?.cancel()
        _query.value = ""
        _searchMode.value = false
        _searchResults.value = emptyList()
        _userResults.value = emptyList()
        _searchError.value = null
        _searchLoading.value = false
        _ghostSuggestion.value = ""
    }

    fun exitSearchMode() {
        _searchMode.value = false
    }

    fun runSearch(
        overrideQuery: String? = null,
        onSearch: (String) -> Flow<List<TrackItem>>,
        onSearchUsers: suspend (String) -> List<MeloProfile>,
        onPrefetch: (String) -> Unit,
    ) {
        val q = (overrideQuery ?: _query.value).trim()
        if (q.isEmpty()) return
        if (overrideQuery != null) _query.value = overrideQuery

        searchJob?.cancel()
        userSearchJob?.cancel()
        suggestJob?.cancel()

        _searchMode.value = true
        _searchResults.value = emptyList()
        _ghostSuggestion.value = ""
        _userResults.value = emptyList()

        userSearchJob = viewModelScope.launch {
            _userResults.value = runCatching { onSearchUsers(q) }.getOrDefault(emptyList())
        }

        searchJob = viewModelScope.launch {
            _searchLoading.value = true
            _searchError.value = null
            onSearch(q)
                .catch { _searchError.value = it.message }
                .collect { partial ->
                    _searchResults.value = partial.distinctBy { it.url }
                }
            _searchResults.value
                .filter { it.kind == ItemKind.TRACK }
                .take(2)
                .forEach { onPrefetch(it.url) }
            _searchLoading.value = false
        }
    }

    private fun startSuggestions(qRaw: String, onGetSuggestions: (String) -> List<String>) {
        suggestJob?.cancel()
        _ghostSuggestion.value = ""
        if (qRaw.isBlank() || _searchMode.value) return
        suggestJob = viewModelScope.launch {
            delay(2000)
            val results = withContext(Dispatchers.IO) { onGetSuggestions(qRaw) }
            val q = qRaw.trim().lowercase()
            val list = results.filter { s ->
                val rest = s.trim().lowercase()
                rest != q && rest.startsWith(q)
            }.take(5)
            var idx = 0
            while (list.isNotEmpty()) {
                _ghostSuggestion.value = list[idx % list.size]
                delay(2000)
                idx++
            }
        }
    }
}
