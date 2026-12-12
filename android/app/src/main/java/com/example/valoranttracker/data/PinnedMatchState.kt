package com.example.valoranttracker.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

data class PinnedMatchInfo(
    val matchId: String,
    val team1Name: String,
    val team2Name: String,
    val scoreText: String,
    val status: String
)

object PinnedMatchState {
    private val _pinnedMatch = MutableStateFlow<PinnedMatchInfo?>(null)
    val pinnedMatch: StateFlow<PinnedMatchInfo?> = _pinnedMatch

    fun update(info: PinnedMatchInfo) {
        _pinnedMatch.value = info
    }

    fun clear() {
        _pinnedMatch.value = null
    }
}

object HttpClientProvider {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}
