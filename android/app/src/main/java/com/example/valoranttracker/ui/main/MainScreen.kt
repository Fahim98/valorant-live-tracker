package com.example.valoranttracker.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.valoranttracker.R
import com.example.valoranttracker.data.MatchDetailExpanded
import com.example.valoranttracker.data.MatchItem
import com.example.valoranttracker.data.PinnedMatchInfo
import com.example.valoranttracker.data.PinnedMatchState
import com.example.valoranttracker.data.PlayerStats
import com.example.valoranttracker.theme.ValCardAltBg
import com.example.valoranttracker.theme.ValCardBg
import com.example.valoranttracker.theme.ValCyan
import com.example.valoranttracker.theme.ValDarkBg
import com.example.valoranttracker.theme.ValDivider
import com.example.valoranttracker.theme.ValGray
import com.example.valoranttracker.theme.ValGreen
import com.example.valoranttracker.theme.ValRed
import com.example.valoranttracker.theme.ValWhite
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onPinClick: (MatchItem) -> Unit,
    onUnpinClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MainScreenViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val lastUpdated by viewModel.lastUpdated.collectAsState()
    val pinnedMatch by PinnedMatchState.pinnedMatch.collectAsState()

    var selectedTab by rememberSaveable { mutableStateOf("All") }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    // Periodic 30-second auto-refresh while MainScreen is active
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            viewModel.fetchMatches(silent = true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "VALORANT LIVE TRACKER",
                            color = ValRed,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!lastUpdated.isNullOrEmpty()) {
                            Text(
                                "vlr.gg • Updated $lastUpdated",
                                color = ValGray,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.fetchMatches() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = "Refresh scores",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ValDarkBg
                )
            )
        },
        containerColor = ValDarkBg
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (isRefreshing) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = ValRed,
                    trackColor = ValCardBg
                )
            }

            // Sticky Active Pin Banner
            val activePin = pinnedMatch
            if (activePin != null) {
                ActivePinBanner(
                    pinned = activePin,
                    onUnpinClick = onUnpinClick
                )
            }

            // Compact Search Bar
            SearchBarInput(
                query = searchQuery,
                onQueryChange = { searchQuery = it }
            )

            // Tab Filters
            TabFiltersRow(
                selectedTab = selectedTab,
                onTabSelected = { selectedTab = it }
            )

            Spacer(modifier = Modifier.height(6.dp))

            when (val state = uiState) {
                is MainUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = ValRed)
                    }
                }
                is MainUiState.Success -> {
                    val normalizedQuery = searchQuery.trim().lowercase()
                    val filteredMatches = state.matches.filter { match ->
                        val matchesTab = when (selectedTab) {
                            "Live" -> match.status == "live"
                            "Upcoming" -> match.status == "upcoming"
                            "Completed" -> match.status == "completed"
                            else -> true
                        }
                        val matchesQuery = normalizedQuery.isEmpty() ||
                            match.team1Name.lowercase().contains(normalizedQuery) ||
                            match.team2Name.lowercase().contains(normalizedQuery) ||
                            match.event.lowercase().contains(normalizedQuery) ||
                            match.stage.lowercase().contains(normalizedQuery)
                        matchesTab && matchesQuery
                    }

                    PullToRefreshBox(
                        isRefreshing = isRefreshing,
                        onRefresh = { viewModel.fetchMatches() },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (filteredMatches.isEmpty()) {
                            EmptyState(selectedTab, normalizedQuery)
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filteredMatches, key = { it.id }) { match ->
                                    val isPinned = activePin?.matchId == match.id
                                    MatchCard(
                                        match = match,
                                        isPinned = isPinned,
                                        onPinClick = onPinClick,
                                        onUnpinClick = onUnpinClick,
                                        viewModel = viewModel
                                    )
                                }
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
fun ActivePinBanner(
    pinned: PinnedMatchInfo,
    onUnpinClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ValRed)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "PINNED",
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
        Text(
            text = "${pinned.team1Name} vs ${pinned.team2Name}",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = pinned.scoreText,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
        Text(
            text = "Unpin",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .clickable(onClick = onUnpinClick)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun SearchBarInput(
    query: String,
    onQueryChange: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ValCardBg)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = ValGray,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search team or tournament...",
                    color = ValGray,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                cursorBrush = SolidColor(ValRed),
                textStyle = TextStyle(
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = "Clear search",
                tint = ValGray,
                modifier = Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable { onQueryChange("") }
            )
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
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tabs.forEach { tab ->
            val isSelected = selectedTab == tab
            val bg = if (isSelected) ValRed else ValCardBg
            val textColor = if (isSelected) Color.White else ValGray

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(bg)
                    .clickable { onTabSelected(tab) }
                    .padding(horizontal = 4.dp, vertical = 8.dp),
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
    isPinned: Boolean,
    onPinClick: (MatchItem) -> Unit,
    onUnpinClick: () -> Unit,
    viewModel: MainScreenViewModel
) {
    var expanded by rememberSaveable(match.id) { mutableStateOf(false) }

    LaunchedEffect(expanded) {
        if (expanded) {
            viewModel.loadMatchDetail(match.id)
        }
    }

    Card(
        onClick = { expanded = !expanded },
        colors = CardDefaults.cardColors(containerColor = ValCardBg),
        shape = RoundedCornerShape(12.dp),
        border = if (isPinned) BorderStroke(1.dp, ValRed) else null,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Event header with optional logo & stage
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (match.eventIconUrl.isNotEmpty()) {
                    AsyncImage(
                        model = match.eventIconUrl,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = match.event.uppercase().ifEmpty { "VALORANT MATCH" },
                        color = ValWhite,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (match.stage.isNotEmpty()) {
                        Text(
                            text = match.stage,
                            color = ValGray,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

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
                                .background(ValDarkBg)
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
                    if (match.status == "upcoming") {
                        Text(
                            text = "vs",
                            color = ValGray,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .background(ValDarkBg, RoundedCornerShape(4.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    } else {
                        val score1 = match.team1Score.ifEmpty { "0" }
                        val score2 = match.team2Score.ifEmpty { "0" }
                        val scoreColor = if (match.status == "live") ValRed else Color.White

                        Text(
                            text = score1,
                            color = scoreColor,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 28.dp)
                                .background(ValDarkBg, RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )

                        Text(
                            text = ":",
                            color = ValGray,
                            modifier = Modifier.padding(horizontal = 4.dp),
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = score2,
                            color = scoreColor,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 28.dp)
                                .background(ValDarkBg, RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Team 2 Name & Flag (weight(1f, fill = false) keeps flag visible on long names)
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
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (match.flag2 != "un") {
                        Spacer(modifier = Modifier.width(6.dp))
                        AsyncImage(
                            model = "https://flagcdn.com/w80/${match.flag2}.png",
                            contentDescription = null,
                            modifier = Modifier
                                .size(18.dp, 13.dp)
                                .background(ValDarkBg)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (match.status == "live") {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(ValRed, RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "LIVE",
                            color = ValRed,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    } else {
                        val statusColor = if (match.status == "completed") ValGray else ValCyan
                        val label = buildString {
                            append(match.time.ifEmpty { match.status.uppercase() })
                            if (match.eta.isNotEmpty()) {
                                append(" • ")
                                append(match.eta)
                            }
                        }
                        Text(
                            text = label,
                            color = statusColor,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (match.status == "live" || match.status == "upcoming") {
                    Spacer(modifier = Modifier.width(8.dp))
                    if (isPinned) {
                        OutlinedButton(
                            onClick = onUnpinClick,
                            border = BorderStroke(1.dp, ValRed),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ValRed),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Unpin", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = { onPinClick(match) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ValRed,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Pin Live", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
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
                    HorizontalDivider(color = ValDivider, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(12.dp))

                    val detail = viewModel.expandedDetails[match.id]
                    val isDetailLoading = viewModel.detailsLoading[match.id] == true
                    val hasError = viewModel.detailErrors[match.id] == true

                    if (isDetailLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = ValRed,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    } else if (detail != null) {
                        ExpandedMatchDetailView(detail)
                    } else if (hasError) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Failed to load match details.",
                                color = ValGray,
                                fontSize = 12.sp
                            )
                            TextButton(
                                onClick = { viewModel.loadMatchDetail(match.id, forceRetry = true) }
                            ) {
                                Text("Retry", color = ValRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpandedMatchDetailView(detail: MatchDetailExpanded) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // High-res Team Logos header (only when at least one logo is present)
        if (detail.team1LogoUrl.isNotEmpty() || detail.team2LogoUrl.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (detail.team1LogoUrl.isNotEmpty()) {
                        AsyncImage(
                            model = detail.team1LogoUrl,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                Text(
                    "VS",
                    color = ValRed,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    if (detail.team2LogoUrl.isNotEmpty()) {
                        AsyncImage(
                            model = detail.team2LogoUrl,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Map list scores with wrapping FlowRow (prevents overflow on Bo3/Bo5)
        if (detail.maps.isNotEmpty()) {
            Text(
                "MAP RESULTS",
                color = ValGray,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                detail.maps.forEach { map ->
                    val isMapLive = map.status == "live"
                    val isMapUpcoming = map.status == "upcoming"
                    val bgColor = when {
                        isMapLive -> ValRed.copy(alpha = 0.16f)
                        isMapUpcoming -> ValCyan.copy(alpha = 0.12f)
                        else -> ValDarkBg
                    }
                    val fgColor = when {
                        isMapLive -> ValRed
                        isMapUpcoming -> ValCyan
                        else -> Color.White
                    }
                    val suffix = when {
                        isMapLive -> " (LIVE)"
                        map.duration.isNotEmpty() -> " (${map.duration})"
                        else -> ""
                    }
                    Box(
                        modifier = Modifier
                            .background(bgColor, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${map.name.uppercase()}: ${map.score1}-${map.score2}$suffix",
                            color = fgColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Player stats (only show table when stats exist)
        if (detail.team1Players.isNotEmpty() || detail.team2Players.isNotEmpty()) {
            Text(
                "OVERALL PLAYER STATS",
                color = ValGray,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ValDarkBg, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                    .padding(vertical = 6.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("PLAYER", color = ValGray, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2.5f))
                Text("AGENT", color = ValGray, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Text("KDA", color = ValGray, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.8f), textAlign = TextAlign.Center)
                Text("ACS", color = ValGray, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), textAlign = TextAlign.Center)
                Text("RATING", color = ValGray, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
            }

            detail.team1Players.forEachIndexed { idx, player ->
                val bg = if (idx % 2 == 0) ValCardBg else ValCardAltBg
                PlayerStatRow(player = player, bg = bg)
            }

            Box(modifier = Modifier.height(4.dp).fillMaxWidth().background(ValDarkBg))

            detail.team2Players.forEachIndexed { idx, player ->
                val bg = if (idx % 2 == 0) ValCardBg else ValCardAltBg
                PlayerStatRow(player = player, bg = bg)
            }
        } else {
            Text(
                "Player stats are not available yet.",
                color = ValGray,
                fontSize = 11.sp
            )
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
            if (player.team.isNotEmpty()) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    player.team.uppercase(),
                    color = ValGray,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            if (player.agentIconUrl.isNotEmpty()) {
                AsyncImage(
                    model = player.agentIconUrl,
                    contentDescription = player.agent,
                    modifier = Modifier
                        .size(18.dp)
                        .background(ValDarkBg, RoundedCornerShape(9.dp))
                )
            } else {
                Text("-", color = ValGray, fontSize = 11.sp)
            }
        }

        Text(
            text = "${player.kills}/${player.deaths}/${player.assists}",
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.weight(1.8f),
            textAlign = TextAlign.Center
        )

        Text(
            text = player.acs.ifEmpty { "-" },
            color = Color.White,
            fontSize = 10.sp,
            maxLines = 1,
            modifier = Modifier.weight(1.2f),
            textAlign = TextAlign.Center
        )

        Text(
            text = player.rating.ifEmpty { "-" },
            color = ValRed,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            modifier = Modifier.weight(1.2f),
            textAlign = TextAlign.End
        )
    }
}

@Composable
fun EmptyState(tab: String, searchQuery: String = "") {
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
                if (searchQuery.isNotEmpty()) "No Search Results" else "No Matches Found",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                if (searchQuery.isNotEmpty()) {
                    "No $tab matches found for \"$searchQuery\"."
                } else {
                    "There are no $tab matches scheduled on VLR.gg currently."
                },
                color = ValGray,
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
                color = ValRed,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                message,
                color = ValGray,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ValRed
                )
            ) {
                Text("Retry", fontWeight = FontWeight.Bold)
            }
        }
    }
}
