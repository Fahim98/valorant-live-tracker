// VALORANT Live Esports Tracker - Popup Logic

// Cache variables
let allMatches = [];
let trackedMatchId = null;
let currentTab = 'all';
let searchQuery = '';
let mapDetailsCache = {}; // Cache map scores by matchId: { maps: [...], timestamp: ... }
let autoRefreshInterval = null;

// DOM Elements
const matchesList = document.getElementById('matches-list');
const searchInput = document.getElementById('search-input');
const refreshBtn = document.getElementById('refresh-btn');
const lastUpdatedText = document.getElementById('last-updated');
const tabButtons = document.querySelectorAll('.tab-btn');
const trackedBanner = document.getElementById('tracked-banner');
const bannerTeams = document.getElementById('banner-teams');
const bannerScore = document.getElementById('banner-score');
const untrackBannerBtn = document.getElementById('untrack-banner-btn');

// Initialize Extension Popup
document.addEventListener('DOMContentLoaded', async () => {
  // Load tracked match state
  const data = await chrome.storage.local.get(['trackedMatchId', 'lastState']);
  trackedMatchId = data.trackedMatchId || null;
  
  updateTrackedBanner(data.lastState);
  
  // Initial fetch
  fetchMatches();
  
  // Set up listeners
  searchInput.addEventListener('input', handleSearch);
  refreshBtn.addEventListener('click', () => fetchMatches(true));
  untrackBannerBtn.addEventListener('click', untrackCurrentlyPinned);
  
  tabButtons.forEach(btn => {
    btn.addEventListener('click', (e) => {
      tabButtons.forEach(b => b.classList.remove('active'));
      const target = e.currentTarget;
      target.classList.add('active');
      currentTab = target.getAttribute('data-tab');
      renderMatches();
    });
  });

  // Storage listener to update tracked states in real-time
  chrome.storage.onChanged.addListener((changes) => {
    if (changes.trackedMatchId) {
      trackedMatchId = changes.trackedMatchId.newValue || null;
      if (!trackedMatchId) {
        trackedBanner.classList.add('hidden');
      }
      renderMatches();
    }
    if (changes.lastState && changes.lastState.newValue) {
      updateTrackedBanner(changes.lastState.newValue);
    }
  });

  // Auto refresh matches list every 30 seconds while popup is open
  autoRefreshInterval = setInterval(() => {
    fetchMatches(false);
  }, 30000);
});

// Clean up interval on close (not strictly necessary for popup scripts, but good practice)
window.addEventListener('unload', () => {
  if (autoRefreshInterval) clearInterval(autoRefreshInterval);
});

// Update top pinned banner
function updateTrackedBanner(lastState) {
  if (trackedMatchId && lastState && lastState.matchId === trackedMatchId) {
    bannerTeams.textContent = `${lastState.team1Name} vs. ${lastState.team2Name}`;
    bannerScore.textContent = `${lastState.score1} - ${lastState.score2}`;
    
    const liveDot = trackedBanner.querySelector('.live-dot');
    if (lastState.status === 'live') {
      liveDot.className = 'live-dot red pulse';
    } else {
      liveDot.className = 'live-dot';
      liveDot.style.backgroundColor = lastState.status === 'completed' ? '#768090' : '#00bcd4';
    }
    
    trackedBanner.classList.remove('hidden');
  } else {
    trackedBanner.classList.add('hidden');
  }
}

// Untrack the currently pinned match
async function untrackCurrentlyPinned() {
  chrome.runtime.sendMessage({ action: 'untrackMatch' }, (response) => {
    if (response && response.success) {
      trackedMatchId = null;
      trackedBanner.classList.add('hidden');
      renderMatches();
    }
  });
}

// Handle Search Query Inputs
function handleSearch(e) {
  searchQuery = e.target.value.toLowerCase().trim();
  renderMatches();
}

// Fetch matches from VLR.gg
async function fetchMatches(isManualClick = false) {
  if (isManualClick) {
    const refreshIcon = refreshBtn.querySelector('.refresh-icon');
    refreshIcon.classList.add('spinning');
  }
  
  try {
    const response = await fetch('https://www.vlr.gg/matches', {
      headers: {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36'
      }
    });

    if (!response.ok) {
      throw new Error(`HTTP error! status: ${response.status}`);
    }

    const html = await response.text();
    parseMatches(html);
    renderMatches();
    
    // Update footer timestamp
    const now = new Date();
    const timeString = now.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    lastUpdatedText.textContent = `Updated: ${timeString}`;
  } catch (error) {
    console.error('Error fetching matches:', error);
    if (allMatches.length === 0) {
      showErrorState();
    }
  } finally {
    if (isManualClick) {
      setTimeout(() => {
        const refreshIcon = refreshBtn.querySelector('.refresh-icon');
        refreshIcon.classList.remove('spinning');
      }, 500);
    }
  }
}

// Parse matches list HTML using DOMParser
function parseMatches(html) {
  const parser = new DOMParser();
  const doc = parser.parseFromString(html, 'text/html');
  const matchCards = doc.querySelectorAll('a.match-item');
  const parsedMatches = [];
  
  matchCards.forEach(card => {
    try {
      const href = card.getAttribute('href');
      if (!href) return;
      
      const matchId = href.split('/')[1];
      const time = card.querySelector('.match-item-time').textContent.trim();
      
      // Events & Stage details
      const eventSeries = card.querySelector('.match-item-event-series').textContent.trim();
      const rawEventText = card.querySelector('.match-item-event').textContent;
      const eventName = rawEventText.replace(eventSeries, '').trim();
      
      const iconImg = card.querySelector('.match-item-icon img');
      let icon = iconImg ? iconImg.getAttribute('src') || '' : '';
      if (icon.startsWith('//')) icon = 'https:' + icon;
      
      // Status & ETA
      let status = card.querySelector('.ml-status').textContent.trim().toLowerCase();
      const eta = card.querySelector('.ml-eta')?.textContent.trim() || '';
      
      if (status.includes('live')) {
        status = 'live';
      } else if (status.includes('completed') || status.includes('final')) {
        status = 'completed';
      } else {
        status = 'upcoming';
      }
      
      // Teams
      const teamElements = card.querySelectorAll('.match-item-vs-team');
      if (teamElements.length < 2) return;
      
      // Team 1
      const team1Name = cleanDomText(teamElements[0].querySelector('.match-item-vs-team-name'));
      const team1Score = teamElements[0].querySelector('.match-item-vs-team-score').textContent.trim();
      const flag1Span = teamElements[0].querySelector('.flag');
      const flag1 = flag1Span ? getFlagCode(flag1Span.className) : 'un';
      
      // Team 2
      const team2Name = cleanDomText(teamElements[1].querySelector('.match-item-vs-team-name'));
      const team2Score = teamElements[1].querySelector('.match-item-vs-team-score').textContent.trim();
      const flag2Span = teamElements[1].querySelector('.flag');
      const flag2 = flag2Span ? getFlagCode(flag2Span.className) : 'un';
      
      parsedMatches.push({
        id: matchId,
        url: 'https://www.vlr.gg' + href,
        time,
        event: eventName,
        stage: eventSeries.replace(/[\n\t]/g, '').trim(),
        icon,
        status,
        eta,
        team1: { name: team1Name, score: team1Score, flag: flag1 },
        team2: { name: team2Name, score: team2Score, flag: flag2 }
      });
    } catch (e) {
      console.error('Error parsing individual card:', e);
    }
  });
  
  allMatches = parsedMatches;
}

// Convert VLR flag classes to country codes for FlagCDN presentation
function getFlagCode(classString) {
  const modClass = classString.split(' ').find(c => c.startsWith('mod-'));
  if (!modClass) return 'un';
  
  const code = modClass.replace('mod-', '').toLowerCase();
  
  // Normalize non-standard codes to standard FlagCDN-supported codes
  const map = {
    ap: 'un', // Asia-Pacific -> UN
    la: 'un', // Latin America -> UN
    na: 'un', // North America -> UN
  };
  
  return map[code] || code;
}

// Render filtered matches inside popup matches-list
function renderMatches() {
  matchesList.innerHTML = '';
  
  // Filter matches
  let filtered = allMatches.filter(m => {
    // Tab Filter
    if (currentTab === 'live' && m.status !== 'live') return false;
    if (currentTab === 'upcoming' && m.status !== 'upcoming') return false;
    if (currentTab === 'tracked' && m.id !== trackedMatchId) return false;
    
    // Search Query Filter
    if (searchQuery) {
      const matchText = `${m.team1.name} ${m.team2.name} ${m.event} ${m.stage}`.toLowerCase();
      if (!matchText.includes(searchQuery)) return false;
    }
    
    return true;
  });
  
  if (filtered.length === 0) {
    showEmptyState();
    return;
  }
  
  filtered.forEach(m => {
    const isPinned = m.id === trackedMatchId;
    const card = document.createElement('div');
    card.className = `match-card ${isPinned ? 'pinned' : ''}`;
    card.setAttribute('data-id', m.id);
    
    const displayScore = m.status === 'upcoming' ? 'vs' : `${m.team1.score} - ${m.team2.score}`;
    const scoreClass = m.status === 'live' ? 'live' : (m.status === 'upcoming' ? 'upcoming' : '');
    
    // Check if team logos are cached
    const cached = mapDetailsCache[m.id];
    const t1LogoHtml = (cached && cached.team1Logo) 
      ? `<img class="team-logo" src="${cached.team1Logo.startsWith('//') ? 'https:' + cached.team1Logo : cached.team1Logo}" alt="logo">` 
      : `<img class="team-logo hidden" src="" alt="logo">`;
    const t2LogoHtml = (cached && cached.team2Logo) 
      ? `<img class="team-logo" src="${cached.team2Logo.startsWith('//') ? 'https:' + cached.team2Logo : cached.team2Logo}" alt="logo">` 
      : `<img class="team-logo hidden" src="" alt="logo">`;

    card.innerHTML = `
      <div class="card-header">
        ${m.icon ? `<img src="${m.icon}" class="tourney-logo" alt="Event Logo">` : ''}
        <div class="tourney-info">
          <span class="tourney-name" title="${m.event}">${m.event}</span>
          <span class="tourney-stage" title="${m.stage}">${m.stage}</span>
        </div>
      </div>
      <div class="card-body">
        <div class="vs-container">
          <div class="team-row team-left">
            <span class="flag"><img src="https://flagcdn.com/16x12/${m.team1.flag}.png" class="flag-icon" alt="${m.team1.flag}"></span>
            ${t1LogoHtml}
            <span class="team-name-text" title="${m.team1.name}">${m.team1.name}</span>
          </div>
          <div class="score-box ${scoreClass}">${displayScore}</div>
          <div class="team-row team-right">
            <span class="team-name-text" title="${m.team2.name}">${m.team2.name}</span>
            ${t2LogoHtml}
            <span class="flag"><img src="https://flagcdn.com/16x12/${m.team2.flag}.png" class="flag-icon" alt="${m.team2.flag}"></span>
          </div>
        </div>
      </div>
      <div class="card-footer">
        <div class="status-badge ${m.status}">
          ${m.status === 'live' ? '<span class="live-dot red pulse"></span>' : ''}
          ${m.status} ${m.eta ? `• ${m.eta}` : ''}
        </div>
        <div class="actions-row">
          <button class="icon-btn pin-btn ${isPinned ? 'active' : ''}" title="${isPinned ? 'Stop tracking' : 'Track live score'}">
            <svg viewBox="0 0 24 24" class="svg-icon">
              <path d="M16 12V4h1V2H7v2h1v8l-2 2v2h5.2v6h1.6v-6H18v-2l-2-2z"/>
            </svg>
          </button>
          <button class="icon-btn expand-btn" title="Show map details">
            <svg viewBox="0 0 24 24" class="svg-icon">
              <path d="M16.59 8.59L12 13.17 7.41 8.59 6 10l6 6 6-6z"/>
            </svg>
          </button>
        </div>
      </div>
      <div class="maps-detail-container">
        <div class="maps-list">
          <div class="skeleton-card" style="height: 35px; border-radius: 4px; margin-bottom: 4px;"></div>
          <div class="skeleton-card" style="height: 35px; border-radius: 4px;"></div>
        </div>
      </div>
    `;
    
    // Add Click listeners
    const body = card.querySelector('.card-body');
    const expandBtn = card.querySelector('.expand-btn');
    const pinBtn = card.querySelector('.pin-btn');
    const mapsContainer = card.querySelector('.maps-detail-container');
    
    // Toggle accordion expansion
    const toggleExpand = () => {
      const isExpanded = mapsContainer.classList.toggle('expanded');
      expandBtn.classList.toggle('expanded', isExpanded);
      if (isExpanded) {
        loadMapDetails(m.id, mapsContainer);
      }
    };
    
    body.addEventListener('click', toggleExpand);
    expandBtn.addEventListener('click', toggleExpand);
    
    // Track/Pin match toggle
    pinBtn.addEventListener('click', (e) => {
      e.stopPropagation();
      toggleTrackMatch(m.id, isPinned);
    });
    
    matchesList.appendChild(card);
  });
}

// Toggle Tracking for a match ID
function toggleTrackMatch(matchId, isCurrentlyPinned) {
  const action = isCurrentlyPinned ? 'untrackMatch' : 'trackMatch';
  chrome.runtime.sendMessage({ action, matchId }, (response) => {
    if (response && response.success) {
      if (isCurrentlyPinned) {
        trackedMatchId = null;
        trackedBanner.classList.add('hidden');
      } else {
        trackedMatchId = matchId;
        // The background worker will run immediately and update local storage, which will fire our onChanged listener and show the banner.
      }
      renderMatches();
    }
  });
}

// Load map details for expanded accordion view
async function loadMapDetails(matchId, container) {
  const mapsList = container.querySelector('.maps-list');
  
  // Check memory cache first
  const cached = mapDetailsCache[matchId];
  if (cached && (Date.now() - cached.timestamp < 30000)) {
    renderMapsList(cached.maps, mapsList);
    updateCardLogos(matchId, cached.team1Logo, cached.team2Logo);
    return;
  }
  
  try {
    const url = `https://www.vlr.gg/${matchId}/match-page`;
    const response = await fetch(url, {
      headers: {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36'
      }
    });
    
    if (!response.ok) throw new Error('Failed to fetch details');
    
    const html = await response.text();
    const parsedData = parseMapDetails(html);
    
    // Cache map scores and team logos
    mapDetailsCache[matchId] = {
      maps: parsedData.maps,
      team1Logo: parsedData.team1Logo,
      team2Logo: parsedData.team2Logo,
      timestamp: Date.now()
    };
    
    renderMapsList(parsedData.maps, mapsList);
    updateCardLogos(matchId, parsedData.team1Logo, parsedData.team2Logo);
  } catch (error) {
    console.error('Error fetching map details:', error);
    mapsList.innerHTML = `<div class="empty-state" style="padding: 10px 0;"><p>Failed to load maps.</p></div>`;
  }
}

// Parse map details page HTML using DOMParser
function parseMapDetails(html) {
  const parser = new DOMParser();
  const doc = parser.parseFromString(html, 'text/html');
  const gameDivs = doc.querySelectorAll('.vm-stats-game');
  const maps = [];
  
  // Extract Team Logos from the details page header
  const t1LogoImg = doc.querySelector('.match-header-link.mod-1 img');
  const team1Logo = t1LogoImg ? t1LogoImg.getAttribute('src') || '' : '';

  const t2LogoImg = doc.querySelector('.match-header-link.mod-2 img');
  const team2Logo = t2LogoImg ? t2LogoImg.getAttribute('src') || '' : '';
  
  gameDivs.forEach(div => {
    const gameId = div.getAttribute('data-game-id');
    // Skip overall stats tab ('all')
    if (gameId && gameId !== 'all') {
      const header = div.querySelector('.vm-stats-game-header');
      if (!header) return;
      
      const mapNameSpan = header.querySelector('.map span');
      const mapName = mapNameSpan ? mapNameSpan.textContent.trim() : 'Unknown Map';
      
      const durationDiv = header.querySelector('.map-duration');
      const duration = durationDiv ? durationDiv.textContent.trim() : '';
      
      // Teams and scores
      const teamElements = header.querySelectorAll('.team');
      if (teamElements.length < 2) return;
      
      const t1Name = cleanDomText(teamElements[0].querySelector('.team-name'));
      const t1Score = teamElements[0].querySelector('.score').textContent.trim();
      const t1Win = teamElements[0].querySelector('.score').classList.contains('mod-win');
      
      const t2Name = cleanDomText(teamElements[1].querySelector('.team-name'));
      const t2Score = teamElements[1].querySelector('.score').textContent.trim();
      const t2Win = teamElements[1].querySelector('.score').classList.contains('mod-win');
      
      // Check if map is live
      const isLive = !t1Win && !t2Win && (parseInt(t1Score, 10) > 0 || parseInt(t2Score, 10) > 0);
      
      maps.push({
        name: mapName,
        duration,
        isLive,
        team1: { name: t1Name, score: parseInt(t1Score, 10) || 0, win: t1Win },
        team2: { name: t2Name, score: parseInt(t2Score, 10) || 0, win: t2Win }
      });
    }
  });
  
  return {
    maps,
    team1Logo,
    team2Logo
  };
}

// Dynamically update card logos once details are loaded
function updateCardLogos(matchId, t1Logo, t2Logo) {
  const card = document.querySelector(`.match-card[data-id="${matchId}"]`);
  if (card) {
    const img1 = card.querySelector('.team-left .team-logo');
    const img2 = card.querySelector('.team-right .team-logo');
    
    if (img1 && t1Logo) {
      img1.src = t1Logo.startsWith('//') ? 'https:' + t1Logo : t1Logo;
      img1.classList.remove('hidden');
    }
    if (img2 && t2Logo) {
      img2.src = t2Logo.startsWith('//') ? 'https:' + t2Logo : t2Logo;
      img2.classList.remove('hidden');
    }
  }
}

// Render map elements into expanded card list
function renderMapsList(maps, container) {
  container.innerHTML = '';
  
  if (maps.length === 0) {
    container.innerHTML = `<div class="empty-state" style="padding: 10px 0;"><p>No maps played yet.</p></div>`;
    return;
  }
  
  maps.forEach(m => {
    const row = document.createElement('div');
    row.className = `map-row ${m.isLive ? 'live' : 'completed'}`;
    
    const t1Class = m.team1.win ? 'winner' : 'loser';
    const t2Class = m.team2.win ? 'winner' : 'loser';
    
    row.innerHTML = `
      <div class="map-name">${m.name} ${m.duration ? `<span style="font-weight: 300; font-size: 9px; color: var(--val-gray);">(${m.duration})</span>` : ''}</div>
      <div class="map-scores">
        ${m.isLive ? '<span class="live-tag">LIVE</span>' : ''}
        <span class="map-score-val ${t1Class}">${m.team1.score}</span>
        <span style="color: var(--val-gray); font-size: 10px;">:</span>
        <span class="map-score-val ${t2Class}">${m.team2.score}</span>
      </div>
    `;
    
    container.appendChild(row);
  });
}

// Show Shimmer Skeletons during Loading
function showLoadingState() {
  matchesList.innerHTML = `
    <div class="skeleton-card"></div>
    <div class="skeleton-card"></div>
    <div class="skeleton-card"></div>
  `;
}

// Empty State View
function showEmptyState() {
  let headingText = 'No matches found';
  let descText = 'There are no Valorant matches scheduled for today.';
  
  if (currentTab === 'live') {
    headingText = 'No live matches';
    descText = 'There are no live official matches at the moment. Check back later!';
  } else if (currentTab === 'tracked') {
    headingText = 'No tracked match';
    descText = 'Pin a match using the pin icon to track it here and display scores on the browser icon!';
  } else if (searchQuery) {
    headingText = 'No search results';
    descText = `Could not find any matches matching "${searchQuery}".`;
  }
  
  matchesList.innerHTML = `
    <div class="empty-state">
      <svg viewBox="0 0 24 24" style="width: 32px; height: 32px; fill: var(--val-gray);">
        <path d="M19 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm0 16H5V5h14v14zM17 12H7v2h10v-2z"/>
      </svg>
      <h3>${headingText}</h3>
      <p>${descText}</p>
    </div>
  `;
}

// Error State View
function showErrorState() {
  matchesList.innerHTML = `
    <div class="empty-state">
      <svg viewBox="0 0 24 24" style="width: 32px; height: 32px; fill: var(--val-red);">
        <path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-2h2v2zm0-4h-2V7h2v6z"/>
      </svg>
      <h3 style="color: var(--val-red);">Connection Error</h3>
      <p>Failed to connect to VLR.gg. Please verify your internet connection or try again shortly.</p>
      <button class="tab-btn" style="margin-top: 10px; max-width: 120px; font-weight: 700;" onclick="window.location.reload()">Retry</button>
    </div>
  `;
}

// Clean up nested HTML elements and alternative names to return clean team names
function cleanDomText(el) {
  if (!el) return '';
  const lines = el.textContent.split('\n').map(l => l.trim()).filter(l => l.length > 0);
  return lines[0] || '';
}
