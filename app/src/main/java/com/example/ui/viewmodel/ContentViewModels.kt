package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CityOption
import com.example.data.model.DigestUiState
import com.example.data.model.FeedArticle
import com.example.data.model.FeedSource
import com.example.data.model.PressUiState
import com.example.data.model.WeatherReport
import com.example.data.model.WeatherUiState
import com.example.data.network.AiDigestRepository
import com.example.data.network.RssRepository
import com.example.data.network.WeatherRepository
import com.example.media.FeedPlaylistController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PressViewModel(
    private val rssRepo: RssRepository = RssRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow<PressUiState>(PressUiState.Loading)
    val uiState: StateFlow<PressUiState> = _uiState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private var lastSourceSignature: String = ""

    fun loadFeedsIfChanged(sources: List<FeedSource>) {
        val signature = sources.joinToString("|") { "${it.id}:${it.url}" }
        if (signature == lastSourceSignature && _uiState.value is PressUiState.Success) return
        lastSourceSignature = signature
        refreshFeeds(sources)
    }

    fun refreshFeeds(sources: List<FeedSource>) {
        if (sources.isEmpty()) {
            _uiState.value = PressUiState.Success(emptyList())
            return
        }
        viewModelScope.launch {
            if (_uiState.value !is PressUiState.Success) {
                _uiState.value = PressUiState.Loading
            }
            _isRefreshing.value = true
            try {
                val (articles, partialError) = rssRepo.fetchAllFeeds(sources)
                if (articles.isEmpty() && partialError != null) {
                    _uiState.value = PressUiState.Error(partialError)
                } else {
                    FeedPlaylistController.updateCachedArticles(articles)
                    _uiState.value = PressUiState.Success(articles, partialError)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("PressViewModel", "Error loading feeds", e)
                _uiState.value = PressUiState.Error(e.localizedMessage ?: "No se pudo cargar la prensa.")
            } finally {
                _isRefreshing.value = false
            }
        }
    }
}

class WeatherViewModel(
    private val weatherRepo: WeatherRepository = WeatherRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    private val _searchResults = MutableStateFlow<List<CityOption>>(emptyList())
    val searchResults: StateFlow<List<CityOption>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private var searchJob: Job? = null
    private var lastCoordsKey: String = ""

    fun loadForLocationIfChanged(name: String, region: String, lat: Double, lon: Double) {
        val key = "$name:$lat:$lon"
        if (key == lastCoordsKey && _uiState.value is WeatherUiState.Success) return
        lastCoordsKey = key
        refreshWeather(name, region, lat, lon)
    }

    fun refreshWeather(name: String, region: String, lat: Double, lon: Double) {
        viewModelScope.launch {
            _uiState.value = WeatherUiState.Loading
            val result = weatherRepo.fetchWeather(name, region, lat, lon)
            _uiState.value = result.fold(
                onSuccess = { WeatherUiState.Success(it) },
                onFailure = { WeatherUiState.Error(it.localizedMessage ?: "No se pudo obtener el tiempo.") }
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(320)
            _isSearching.value = true
            try {
                _searchResults.value = weatherRepo.searchCities(query)
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun clearSearch() {
        _searchResults.value = emptyList()
    }
}

class DigestViewModel(
    private val aiRepo: AiDigestRepository = AiDigestRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow<DigestUiState>(DigestUiState.Idle)
    val uiState: StateFlow<DigestUiState> = _uiState.asStateFlow()

    fun generateDigest(articles: List<FeedArticle>, weather: WeatherReport?, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.value = DigestUiState.Loading
            try {
                val result = aiRepo.generateDailyDigest(
                    articles = articles,
                    weather = weather,
                    onProgress = { partial ->
                        _uiState.value = DigestUiState.Streaming(partial)
                    }
                )
                _uiState.value = DigestUiState.Success(result)
                onSuccess()
            } catch (e: TimeoutCancellationException) {
                Log.e("DigestViewModel", "Digest timed out after fallback", e)
                _uiState.value = DigestUiState.Error(
                    "El resumen tardó demasiado en responder. Pulsa reintentar."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("DigestViewModel", "Failed to generate AI digest", e)
                _uiState.value = DigestUiState.Error(
                    e.localizedMessage ?: "No se pudo generar el resumen diario con IA."
                )
            }
        }
    }
}
