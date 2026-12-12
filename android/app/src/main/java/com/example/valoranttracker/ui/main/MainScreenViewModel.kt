package com.example.valoranttracker.ui.main

import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.valoranttracker.data.HttpClientProvider
import com.example.valoranttracker.data.MatchDetailExpanded
import com.example.valoranttracker.data.MatchItem
import com.example.valoranttracker.data.MatchParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface MainUiState {
    object Loading : MainUiState
    data class Success(val matches: List<MatchItem>) : MainUiState
    data class Error(val message: String) : MainUiState
}

class MainScreenViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<MainUiState>(MainUiState.Loading)
    val uiState: StateFlow<MainUiState> = _uiState

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing

    private val _lastUpdated = MutableStateFlow<String?>(null)
    val lastUpdated: StateFlow<String?> = _lastUpdated

    // Cache of expanded match details
    val expandedDetails = mutableStateMapOf<String, MatchDetailExpanded?>()
    val detailsLoading = mutableStateMapOf<String, Boolean>()
    val detailErrors = mutableStateMapOf<String, Boolean>()

    init {
        fetchMatches()
    }

    fun fetchMatches(silent: Boolean = false) {
        if (_isRefreshing.value) return
        viewModelScope.launch(Dispatchers.IO) {
            if (!silent && _uiState.value !is MainUiState.Success) {
                _uiState.value = MainUiState.Loading
            }
            _isRefreshing.value = true
            try {
                val request = Request.Builder()
                    .url("https://www.vlr.gg/matches")
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                    )
                    .build()

                HttpClientProvider.client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val html = response.body?.string() ?: ""
                        val matches = MatchParser.parseMatches(html)
                        _uiState.value = MainUiState.Success(matches)
                        _lastUpdated.value = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                        if (!silent) {
                            expandedDetails.clear()
                            detailErrors.clear()
                        }
                    } else if (_uiState.value !is MainUiState.Success) {
                        _uiState.value = MainUiState.Error("HTTP Error: ${response.code}")
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                if (_uiState.value !is MainUiState.Success) {
                    _uiState.value = MainUiState.Error(e.message ?: "Unknown network error")
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun loadMatchDetail(matchId: String, forceRetry: Boolean = false) {
        if (!forceRetry && (expandedDetails.containsKey(matchId) || detailsLoading[matchId] == true)) {
            return
        }
        if (detailsLoading[matchId] == true) return

        detailsLoading[matchId] = true
        detailErrors[matchId] = false
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url("https://www.vlr.gg/$matchId/match-page")
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                    )
                    .build()

                HttpClientProvider.client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val html = response.body?.string() ?: ""
                        val detail = MatchParser.parseMatchDetailExpanded(html, matchId)
                        if (detail != null) {
                            expandedDetails[matchId] = detail
                        } else {
                            detailErrors[matchId] = true
                        }
                    } else {
                        detailErrors[matchId] = true
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                detailErrors[matchId] = true
            } finally {
                detailsLoading[matchId] = false
            }
        }
    }
}
