package com.example.valoranttracker.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.valoranttracker.data.MatchItem
import com.example.valoranttracker.data.MatchDetailExpanded
import com.example.valoranttracker.data.PlayerStats

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onPinClick: (MatchItem) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MainScreenViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedTab by remember { mutableStateOf("All") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "VALORANT LIVE TRACKER",
                        color = Color(0xFFFF4655),
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                actions = {
                    IconButton(onClick = { viewModel.fetchMatches() }) {
                        Text("↻", color = Color.White, fontSize = 24.sp)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0F1214)
                )
            )
        },
        containerColor = Color(0xFF0F1214)
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Tab Filters
            TabFiltersRow(
                selectedTab = selectedTab,
                onTabSelected = { selectedTab = it }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Main Content Area
            when (val state = uiState) {
                is MainUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color(0xFFFF4655))
                    }
                }
                is MainUiState.Success -> {
                    val filteredMatches = when (selectedTab) {
                        "Live" -> state.matches.filter { it.status == "live" }
                        "Upcoming" -> state.matches.filter { it.status == "upcoming" }
                        "Completed" -> state.matches.filter { it.status == "completed" }
                        else -> state.matches
                    }

                    if (filteredMatches.isEmpty()) {
                        EmptyState(selectedTab)
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize().animateContentSize()
                        ) {
                            items(filteredMatches, key = { it.id }) { match ->
                                MatchCard(
                                    match = match,
                                    onPinClick = onPinClick,
                                    viewModel = viewModel
                                )
                            }
                        }
                    }
                }
                is MainUiState.Error -> {
                    ErrorState(
                        message = state.message,
                        onRetry = { viewModel.fetchMatches() }
                    )
                }
            }
        }
    }
}

@Composable
fun TabFiltersRow(
    selectedTab: String,
    onTabSelected: (String) -> Unit
) {
    val tabs = listOf("All", "Live", "Upcoming", "Completed")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tabs.forEach { tab ->
            val isSelected = selectedTab == tab
            val bg = if (isSelected) Color(0xFFFF4655) else Color(0xFF1F2326)
            val textColor = if (isSelected) Color.White else Color(0xFF8F9499)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(bg, RoundedCornerShape(16.dp))
                    .clickable { onTabSelected(tab) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tab,
                    color = textColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MatchCard(
    match: MatchItem,
    onPinClick: (MatchItem) -> Unit,
    viewModel: MainScreenViewModel
) {
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(expanded) {
        if (expanded) {
            viewModel.loadMatchDetail(match.id)
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1F2326)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { expanded = !expanded }
            .animateContentSize()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Event label
            Text(
                text = match.event.uppercase(),
                color = Color(0xFF8F9499),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Scoreboard Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Team 1 Flag & Name
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (match.flag1 != "un") {
                        AsyncImage(
                            model = "https://flagcdn.com/w80/${match.flag1}.png",
                            contentDescription = null,
                            modifier = Modifier
                                .size(18.dp, 13.dp)
                                .background(Color(0xFF0F1214))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = match.team1Name,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Scores
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    val scoreBg = Color(0xFF0F1214)
                    val score1 = match.team1Score.ifEmpty { "0" }
                    val score2 = match.team2Score.ifEmpty { "0" }

                    Text(
                        text = score1,
                        color = if (match.status == "live") Color(0xFFFF4655) else Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .background(scoreBg, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )

                    Text(
                        text = ":",
                        color = Color(0xFF8F9499),
                        modifier = Modifier.padding(horizontal = 4.dp),
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = score2,
                        color = if (match.status == "live") Color(0xFFFF4655) else Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .background(scoreBg, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // Team 2 Name & Flag
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = match.team2Name,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (match.flag2 != "un") {
                        Spacer(modifier = Modifier.width(6.dp))
                        AsyncImage(
                            model = "https://flagcdn.com/w80/${match.flag2}.png",
                            contentDescription = null,
                            modifier = Modifier
                                .size(18.dp, 13.dp)
                                .background(Color(0xFF0F1214))
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Footer info: status & pin button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Status indicator
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (match.status == "live") {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(Color(0xFFFF4655), RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "LIVE",
                            color = Color(0xFFFF4655),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    } else {
                        Text(
                            text = match.time,
                            color = if (match.status == "completed") Color(0xFF8F9499) else Color(0xFFFF4655),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    }
                }

                // Pin button
                if (match.status == "live" || match.status == "upcoming") {
                    Button(
                        onClick = { onPinClick(match) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFF4655),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text(
                            "Pin Live",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Expanded content (Maps and Player stats)
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                ) {
                    Divider(color = Color(0xFF2E3338), thickness = 1.dp)
                    Spacer(modifier = Modifier.height(12.dp))

                    val detail = viewModel.expandedDetails[match.id]
                    val isDetailLoading = viewModel.detailsLoading[match.id] == true

                    if (isDetailLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = Color(0xFFFF4655),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    } else if (detail != null) {
                        ExpandedMatchDetailView(detail)
                    } else {
                        Text(
                            "Failed to load details. Click card to retry.",
                            color = Color(0xFF8F9499),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExpandedMatchDetailView(detail: MatchDetailExpanded) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // High-res Team Logos header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (detail.team1LogoUrl.isNotEmpty()) {
                    AsyncImage(
                        model = detail.team1LogoUrl,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
            }

            Text(
                "VS",
                color = Color(0xFFFF4655),
                fontWeight = FontWeight.Black,
                fontSize = 14.sp
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.weight(1f)
            ) {
                if (detail.team2LogoUrl.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    AsyncImage(
                        model = detail.team2LogoUrl,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Map list scores
        if (detail.maps.isNotEmpty()) {
            Text(
                "MAP RESULTS",
                color = Color(0xFF8F9499),
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                detail.maps.forEach { map ->
                    val isMapLive = map.status == "live"
                    Box(
                        modifier = Modifier
                            .background(
                                if (isMapLive) Color(0xFFFF4655).copy(alpha = 0.15f) else Color(0xFF0F1214),
                                RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${map.name.uppercase()}: ${map.score1}-${map.score2}${if (isMapLive) " (LIVE)" else ""}",
                            color = if (isMapLive) Color(0xFFFF4655) else Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Scoreboard Player stats
        Text(
            "OVERALL PLAYER STATS",
            color = Color(0xFF8F9499),
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp
        )
        Spacer(modifier = Modifier.height(6.dp))

        // Stats Table Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0F1214), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                .padding(vertical = 6.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("PLAYER", color = Color(0xFF8F9499), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2.5f))
            Text("AGENT", color = Color(0xFF8F9499), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Text("KDA", color = Color(0xFF8F9499), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.8f), textAlign = TextAlign.Center)
            Text("ACS", color = Color(0xFF8F9499), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), textAlign = TextAlign.Center)
            Text("RATING", color = Color(0xFF8F9499), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
        }

        // Team 1 players
        detail.team1Players.forEachIndexed { idx, player ->
            val bg = if (idx % 2 == 0) Color(0xFF1F2326) else Color(0xFF191C1E)
            PlayerStatRow(player = player, bg = bg)
        }

        // Spacer between teams
        Box(modifier = Modifier.height(4.dp).fillMaxWidth().background(Color(0xFF0F1214)))

        // Team 2 players
        detail.team2Players.forEachIndexed { idx, player ->
            val bg = if (idx % 2 == 0) Color(0xFF1F2326) else Color(0xFF191C1E)
            PlayerStatRow(player = player, bg = bg)
        }
    }
}

@Composable
fun PlayerStatRow(player: PlayerStats, bg: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .padding(vertical = 8.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Player details
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(2.5f)
        ) {
            Text(
                player.name,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                player.team.uppercase(),
                color = Color(0xFF8F9499),
                fontSize = 8.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Agent Icon
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            if (player.agent.isNotEmpty()) {
                AsyncImage(
                    model = "https://www.vlr.gg/img/vlr/agents/${player.agent}.png",
                    contentDescription = player.agent,
                    modifier = Modifier
                        .size(18.dp)
                        .background(Color(0xFF0F1214), RoundedCornerShape(9.dp))
                )
            } else {
                Text("-", color = Color(0xFF8F9499), fontSize = 11.sp)
            }
        }

        // KDA
        Text(
            text = "${player.kills}/${player.deaths}/${player.assists}",
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1.8f),
            textAlign = TextAlign.Center
        )

        // ACS
        Text(
            text = player.acs,
            color = Color.White,
            fontSize = 10.sp,
            modifier = Modifier.weight(1.2f),
            textAlign = TextAlign.Center
        )

        // Rating
        Text(
            text = player.rating.ifEmpty { "0.00" },
            color = Color(0xFFFF4655),
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.weight(1.2f),
            textAlign = TextAlign.End
        )
    }
}

@Composable
fun EmptyState(tab: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "No Matches Found",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "There are no $tab matches scheduled on VLR.gg currently.",
                color = Color(0xFF8F9499),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ErrorState(message: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Connection Error",
                color = Color(0xFFFF4655),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                message,
                color = Color(0xFF8F9499),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFF4655)
                )
            ) {
                Text("Retry", fontWeight = FontWeight.Bold)
            }
        }
    }
}
