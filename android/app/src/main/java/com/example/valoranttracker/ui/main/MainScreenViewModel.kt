package com.example.valoranttracker.ui.main

import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.valoranttracker.data.MatchDetailExpanded
import com.example.valoranttracker.data.MatchItem
import com.example.valoranttracker.data.MatchParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface MainUiState {
    object Loading : MainUiState
    data class Success(val matches: List<MatchItem>) : MainUiState
    data class Error(val message: String) : MainUiState
}

class MainScreenViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<MainUiState>(MainUiState.Loading)
    val uiState: StateFlow<MainUiState> = _uiState
    private val client = OkHttpClient()

    // Cache of expanded match details to prevent re-fetching
    val expandedDetails = mutableStateMapOf<String, MatchDetailExpanded?>()
    // Tracking matches currently in loading detail state
    val detailsLoading = mutableStateMapOf<String, Boolean>()

    init {
        fetchMatches()
    }

    fun fetchMatches() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = MainUiState.Loading
            try {
                val request = Request.Builder()
                    .url("https://www.vlr.gg/matches")
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val html = response.body?.string() ?: ""
                        val matches = MatchParser.parseMatches(html)
                        _uiState.value = MainUiState.Success(matches)
                    } else {
                        _uiState.value = MainUiState.Error("HTTP Error: ${response.code}")
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                _uiState.value = MainUiState.Error(e.message ?: "Unknown network error")
            }
        }
    }

    fun loadMatchDetail(matchId: String) {
        // If already cached or currently loading, skip
        if (expandedDetails.containsKey(matchId) || detailsLoading[matchId] == true) {
            return
        }

        detailsLoading[matchId] = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url("https://www.vlr.gg/$matchId/match-page")
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val html = response.body?.string() ?: ""
                        val detail = MatchParser.parseMatchDetailExpanded(html, matchId)
                        if (detail != null) {
                            expandedDetails[matchId] = detail
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                detailsLoading[matchId] = false
            }
        }
    }
}
