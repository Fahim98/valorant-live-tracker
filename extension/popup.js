// VALORANT Live Esports Tracker - Popup Logic

const FALLBACK_FLAG_URL = 'https://flagcdn.com/16x12/un.png';
const REGION_FLAG_MAP = {
  ap: 'un',   // Asia-Pacific
  la: 'un',   // Latin America
  na: 'un',   // North America (avoid ISO 'na' = Namibia)
  sea: 'un',
  oce: 'un',
  int: 'un',
  emea: 'un',
  gc: 'un',
  en: 'gb-eng'
};

// State
let allMatches = [];
let trackedMatchId = null;
let lastTrackedState = null;
let currentTab = 'all';
let searchQuery = '';
const mapDetailsCache = {}; // { [matchId]: { maps, team1Logo, team2Logo, timestamp } }
const expandedMatchIds = new Set();
const inFlightMapRequests = new Set();
let autoRefreshInterval = null;

// DOM Elements (guarded for non-browser test imports)
const hasDom = typeof document !== 'undefined';
const matchesList = hasDom ? document.getElementById('matches-list') : null;
const searchInput = hasDom ? document.getElementById('search-input') : null;
const clearSearchBtn = hasDom ? document.getElementById('clear-search-btn') : null;
const refreshBtn = hasDom ? document.getElementById('refresh-btn') : null;
const lastUpdatedText = hasDom ? document.getElementById('last-updated') : null;
const tabButtons = hasDom ? document.querySelectorAll('.tab-btn') : [];
const trackedBanner = hasDom ? document.getElementById('tracked-banner') : null;
const bannerTeams = hasDom ? document.getElementById('banner-teams') : null;
const bannerScore = hasDom ? document.getElementById('banner-score') : null;
const untrackBannerBtn = hasDom ? document.getElementById('untrack-banner-btn') : null;

// Initialize Extension Popup
if (typeof document !== 'undefined') {
  document.addEventListener('DOMContentLoaded', async () => {
    const data = await chrome.storage.local.get(['trackedMatchId', 'lastState']);
    trackedMatchId = data.trackedMatchId || null;
    lastTrackedState = data.lastState || null;

    updateTrackedBanner(lastTrackedState);
    fetchMatches();

    searchInput.addEventListener('input', handleSearch);
    clearSearchBtn.addEventListener('click', () => {
      searchInput.value = '';
      searchQuery = '';
      clearSearchBtn.classList.add('hidden');
      renderMatches();
      searchInput.focus();
    });
    refreshBtn.addEventListener('click', () => fetchMatches(true));
    untrackBannerBtn.addEventListener('click', untrackCurrentlyPinned);

    tabButtons.forEach((btn) => {
      btn.addEventListener('click', (e) => {
        tabButtons.forEach((b) => b.classList.remove('active'));
        const target = e.currentTarget;
        target.classList.add('active');
        currentTab = target.getAttribute('data-tab');
        renderMatches();
      });
    });

    chrome.storage.onChanged.addListener((changes) => {
      if (changes.trackedMatchId) {
        trackedMatchId = changes.trackedMatchId.newValue || null;
        if (!trackedMatchId) {
          lastTrackedState = null;
          trackedBanner.classList.add('hidden');
        }
        renderMatches();
      }
      if (changes.lastState) {
        lastTrackedState = changes.lastState.newValue || null;
        updateTrackedBanner(lastTrackedState);
        if (currentTab === 'tracked') {
          renderMatches();
        }
      }
    });

    autoRefreshInterval = setInterval(() => {
      fetchMatches(false);
    }, 30000);
  });

  window.addEventListener('unload', () => {
    if (autoRefreshInterval) clearInterval(autoRefreshInterval);
  });
}

// Normalize VLR URLs (handles // and root-relative / paths)
function normalizeVlrUrl(url) {
  if (!url) return '';
  if (url.startsWith('https://') || url.startsWith('http://')) return url;
  if (url.startsWith('//')) return `https:${url}`;
  if (url.startsWith('/')) return `https://www.vlr.gg${url}`;
  return `https://www.vlr.gg/${url}`;
}

// Convert VLR flag classes to country codes for FlagCDN presentation
function getFlagCode(classString) {
  if (!classString) return 'un';
  const modClass = classString.split(/\s+/).find((c) => c.startsWith('mod-') && c.length > 4);
  if (!modClass) return 'un';
  const code = modClass.slice(4).toLowerCase();
  return REGION_FLAG_MAP[code] || code;
}

// Safe DOM builder helpers
function createEl(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined && text !== null) node.textContent = text;
  return node;
}

function createSvgIcon(pathD, className = 'svg-icon') {
  const svgNS = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(svgNS, 'svg');
  svg.setAttribute('viewBox', '0 0 24 24');
  svg.setAttribute('class', className);
  const path = document.createElementNS(svgNS, 'path');
  path.setAttribute('d', pathD);
  svg.appendChild(path);
  return svg;
}

function attachLogoFallback(img) {
  img.addEventListener('error', () => {
    img.classList.add('hidden');
  });
}

function attachFlagFallback(img) {
  img.addEventListener('error', () => {
    if (!img.dataset.fallbackApplied) {
      img.dataset.fallbackApplied = '1';
      img.src = FALLBACK_FLAG_URL;
    }
  });
}

// Update top pinned banner
function updateTrackedBanner(lastState) {
  if (trackedMatchId && lastState && lastState.matchId === trackedMatchId) {
    bannerTeams.textContent = `${lastState.team1Name} vs. ${lastState.team2Name}`;
    bannerScore.textContent = lastState.status === 'upcoming'
      ? 'vs'
      : `${lastState.score1} - ${lastState.score2}`;

    const liveDot = trackedBanner.querySelector('.live-dot');
    liveDot.style.removeProperty('background-color');
    if (lastState.status === 'live') {
      liveDot.className = 'live-dot red pulse';
    } else if (lastState.status === 'completed') {
      liveDot.className = 'live-dot completed';
    } else {
      liveDot.className = 'live-dot upcoming';
    }

    trackedBanner.classList.remove('hidden');
  } else {
    trackedBanner.classList.add('hidden');
  }
}

// Untrack the currently pinned match
function untrackCurrentlyPinned() {
  chrome.runtime.sendMessage({ action: 'untrackMatch' }, (response) => {
    if (chrome.runtime.lastError) {
      console.error('Error untracking match:', chrome.runtime.lastError);
      return;
    }
    if (response && response.success) {
      trackedMatchId = null;
      lastTrackedState = null;
      trackedBanner.classList.add('hidden');
      renderMatches();
    }
  });
}

// Handle Search Query Inputs
function handleSearch(e) {
  const raw = e.target.value;
  searchQuery = raw.toLowerCase().trim();
  clearSearchBtn.classList.toggle('hidden', raw.length === 0);
  renderMatches();
}

// Fetch matches from VLR.gg
async function fetchMatches(isManualClick = false) {
  const refreshIcon = refreshBtn.querySelector('.refresh-icon');
  if (isManualClick && refreshIcon) {
    refreshIcon.classList.add('spinning');
  }

  try {
    const response = await fetch('https://www.vlr.gg/matches');
    if (!response.ok) {
      throw new Error(`HTTP error! status: ${response.status}`);
    }

    const html = await response.text();
    allMatches = parseMatches(html);
    renderMatches();

    const now = new Date();
    const timeString = now.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    lastUpdatedText.textContent = `Updated: ${timeString}`;
  } catch (error) {
    console.error('Error fetching matches:', error);
    if (allMatches.length === 0) {
      showErrorState();
    }
  } finally {
    if (isManualClick && refreshIcon) {
      setTimeout(() => {
        refreshIcon.classList.remove('spinning');
      }, 500);
    }
  }
}

// Extract clean event name by removing nested .match-item-event-series from a clone
function extractEventName(eventEl) {
  if (!eventEl) return '';
  const clone = eventEl.cloneNode(true);
  clone.querySelectorAll('.match-item-event-series').forEach((n) => n.remove());
  return clone.textContent.replace(/\s+/g, ' ').trim();
}

// Parse matches list HTML using DOMParser
function parseMatches(html, DomParserCtor = DOMParser) {
  const parser = new DomParserCtor();
  const doc = parser.parseFromString(html, 'text/html');
  const matchCards = doc.querySelectorAll('a.match-item');
  const parsedMatches = [];
  const seenIds = new Set();

  matchCards.forEach((card) => {
    try {
      const href = card.getAttribute('href');
      if (!href) return;

      const matchId = href.split('/').filter(Boolean)[0];
      if (!matchId || seenIds.has(matchId)) return;

      const time = card.querySelector('.match-item-time')?.textContent?.trim() || '';

      const eventEl = card.querySelector('.match-item-event');
      const eventSeriesEl = card.querySelector('.match-item-event-series');
      const stage = eventSeriesEl?.textContent?.replace(/[\n\t]/g, ' ').replace(/\s+/g, ' ').trim() || '';
      const eventName = extractEventName(eventEl);

      const iconImg = card.querySelector('.match-item-icon img');
      const icon = normalizeVlrUrl(iconImg?.getAttribute('src') || '');

      const rawStatus = card.querySelector('.ml-status')?.textContent?.trim().toLowerCase() || '';
      const eta = card.querySelector('.ml-eta')?.textContent?.trim() || '';

      let status = 'upcoming';
      if (card.classList.contains('mod-live') || rawStatus.includes('live')) {
        status = 'live';
      } else if (
        card.classList.contains('mod-completed') ||
        rawStatus.includes('completed') ||
        rawStatus.includes('final')
      ) {
        status = 'completed';
      }

      const teamElements = card.querySelectorAll('.match-item-vs-team');
      if (teamElements.length < 2) return;

      const team1Name = cleanDomText(teamElements[0].querySelector('.match-item-vs-team-name')) || 'TBD';
      const team1Score = teamElements[0].querySelector('.match-item-vs-team-score')?.textContent?.trim() || '';
      const flag1Span = teamElements[0].querySelector('.flag');
      const flag1 = flag1Span ? getFlagCode(flag1Span.className) : 'un';

      const team2Name = cleanDomText(teamElements[1].querySelector('.match-item-vs-team-name')) || 'TBD';
      const team2Score = teamElements[1].querySelector('.match-item-vs-team-score')?.textContent?.trim() || '';
      const flag2Span = teamElements[1].querySelector('.flag');
      const flag2 = flag2Span ? getFlagCode(flag2Span.className) : 'un';

      seenIds.add(matchId);
      parsedMatches.push({
        id: matchId,
        url: normalizeVlrUrl(href),
        time,
        event: eventName,
        stage,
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

  return parsedMatches;
}

// Build fallback match card model if pinned match is no longer on /matches
function buildTrackedFallbackMatch() {
  if (!trackedMatchId || !lastTrackedState || lastTrackedState.matchId !== trackedMatchId) {
    return null;
  }
  return {
    id: trackedMatchId,
    url: `https://www.vlr.gg/${trackedMatchId}/match-page`,
    time: '',
    event: 'Tracked Match',
    stage: 'Pinned Match',
    icon: '',
    status: lastTrackedState.status || 'upcoming',
    eta: '',
    team1: { name: lastTrackedState.team1Name || 'Team 1', score: String(lastTrackedState.score1 ?? 0), flag: 'un' },
    team2: { name: lastTrackedState.team2Name || 'Team 2', score: String(lastTrackedState.score2 ?? 0), flag: 'un' }
  };
}

// Render filtered matches inside popup matches-list
function renderMatches() {
  matchesList.replaceChildren();

  let sourceList = allMatches;
  if (
    currentTab === 'tracked' &&
    trackedMatchId &&
    !allMatches.some((m) => m.id === trackedMatchId)
  ) {
    const fallback = buildTrackedFallbackMatch();
    if (fallback) sourceList = [fallback];
  }

  const filtered = sourceList.filter((m) => {
    if (currentTab === 'live' && m.status !== 'live') return false;
    if (currentTab === 'upcoming' && m.status !== 'upcoming') return false;
    if (currentTab === 'completed' && m.status !== 'completed') return false;
    if (currentTab === 'tracked' && m.id !== trackedMatchId) return false;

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

  filtered.forEach((m) => {
    const isPinned = m.id === trackedMatchId;
    const isExpanded = expandedMatchIds.has(m.id);

    const card = createEl('div', `match-card${isPinned ? ' pinned' : ''}`);
    card.setAttribute('data-id', m.id);

    // Card Header
    const header = createEl('div', 'card-header');
    if (m.icon) {
      const tourneyImg = createEl('img', 'tourney-logo');
      tourneyImg.src = m.icon;
      tourneyImg.alt = 'Event Logo';
      attachLogoFallback(tourneyImg);
      header.appendChild(tourneyImg);
    }
    const tourneyInfo = createEl('div', 'tourney-info');
    const tourneyName = createEl('span', 'tourney-name', m.event || 'VALORANT Match');
    tourneyName.title = m.event;
    const tourneyStage = createEl('span', 'tourney-stage', m.stage);
    tourneyStage.title = m.stage;
    tourneyInfo.append(tourneyName, tourneyStage);
    header.appendChild(tourneyInfo);

    // Card Body
    const body = createEl('div', 'card-body');
    const vsContainer = createEl('div', 'vs-container');

    const cached = mapDetailsCache[m.id];

    const buildTeamRow = (team, sideClass, cachedLogo, nameFirst) => {
      const row = createEl('div', `team-row ${sideClass}`);
      const flagSpan = createEl('span', 'flag');
      const flagImg = createEl('img', 'flag-icon');
      flagImg.src = `https://flagcdn.com/16x12/${team.flag}.png`;
      flagImg.alt = team.flag;
      attachFlagFallback(flagImg);
      flagSpan.appendChild(flagImg);

      const logoImg = createEl('img', cachedLogo ? 'team-logo' : 'team-logo hidden');
      if (cachedLogo) logoImg.src = normalizeVlrUrl(cachedLogo);
      logoImg.alt = `${team.name} logo`;
      attachLogoFallback(logoImg);

      const nameSpan = createEl('span', 'team-name-text', team.name);
      nameSpan.title = team.name;

      if (nameFirst) {
        row.append(nameSpan, logoImg, flagSpan);
      } else {
        row.append(flagSpan, logoImg, nameSpan);
      }
      return row;
    };

    const team1Row = buildTeamRow(m.team1, 'team-left', cached?.team1Logo, false);
    const displayScore = m.status === 'upcoming' ? 'vs' : `${m.team1.score} - ${m.team2.score}`;
    const scoreClass = m.status === 'live' ? 'live' : (m.status === 'upcoming' ? 'upcoming' : '');
    const scoreBox = createEl('div', `score-box ${scoreClass}`, displayScore);
    const team2Row = buildTeamRow(m.team2, 'team-right', cached?.team2Logo, true);

    vsContainer.append(team1Row, scoreBox, team2Row);
    body.appendChild(vsContainer);

    // Card Footer
    const footer = createEl('div', 'card-footer');
    const statusBadge = createEl('div', `status-badge ${m.status}`);
    if (m.status === 'live') {
      statusBadge.appendChild(createEl('span', 'live-dot red pulse'));
    }
    const statusMeta = m.eta || m.time;
    const statusLabel = statusMeta ? `${m.status} • ${statusMeta}` : m.status;
    const statusText = createEl('span', 'status-badge-text', statusLabel);
    statusText.title = statusLabel;
    statusBadge.appendChild(statusText);

    const actionsRow = createEl('div', 'actions-row');

    const openLink = createEl('a', 'icon-btn open-btn');
    openLink.href = m.url;
    openLink.target = '_blank';
    openLink.rel = 'noopener noreferrer';
    openLink.title = 'Open on VLR.gg';
    openLink.setAttribute('aria-label', 'Open match on VLR.gg');
    openLink.appendChild(
      createSvgIcon('M19 19H5V5h7V3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14c1.1 0 2-.9 2-2v-7h-2v7zM14 3v2h3.59l-9.83 9.83 1.41 1.41L19 6.41V10h2V3h-7z')
    );

    const pinBtn = createEl('button', `icon-btn pin-btn${isPinned ? ' active' : ''}`);
    pinBtn.title = isPinned ? 'Stop tracking' : 'Track live score';
    pinBtn.setAttribute('aria-label', pinBtn.title);
    pinBtn.appendChild(
      createSvgIcon('M16 12V4h1V2H7v2h1v8l-2 2v2h5.2v6h1.6v-6H18v-2l-2-2z')
    );

    const expandBtn = createEl('button', `icon-btn expand-btn${isExpanded ? ' expanded' : ''}`);
    expandBtn.title = 'Show map details';
    expandBtn.setAttribute('aria-label', 'Toggle map details');
    expandBtn.appendChild(
      createSvgIcon('M16.59 8.59L12 13.17 7.41 8.59 6 10l6 6 6-6z')
    );

    actionsRow.append(openLink, pinBtn, expandBtn);
    footer.append(statusBadge, actionsRow);

    // Maps Detail Accordion
    const mapsContainer = createEl('div', `maps-detail-container${isExpanded ? ' expanded' : ''}`);
    const mapsListEl = createEl('div', 'maps-list');
    mapsListEl.append(
      createEl('div', 'skeleton-card map-skeleton'),
      createEl('div', 'skeleton-card map-skeleton')
    );
    mapsContainer.appendChild(mapsListEl);

    card.append(header, body, footer, mapsContainer);

    const toggleExpand = () => {
      const nowExpanded = mapsContainer.classList.toggle('expanded');
      expandBtn.classList.toggle('expanded', nowExpanded);
      if (nowExpanded) {
        expandedMatchIds.add(m.id);
        loadMapDetails(m.id, mapsContainer);
      } else {
        expandedMatchIds.delete(m.id);
      }
    };

    header.addEventListener('click', toggleExpand);
    body.addEventListener('click', toggleExpand);
    expandBtn.addEventListener('click', toggleExpand);

    pinBtn.addEventListener('click', (e) => {
      e.stopPropagation();
      toggleTrackMatch(m, isPinned);
    });

    openLink.addEventListener('click', (e) => {
      e.stopPropagation();
    });

    matchesList.appendChild(card);

    if (isExpanded) {
      loadMapDetails(m.id, mapsContainer);
    }
  });
}

// Toggle Tracking for a match
function toggleTrackMatch(match, isCurrentlyPinned) {
  const matchId = match.id;
  const action = isCurrentlyPinned ? 'untrackMatch' : 'trackMatch';
  const initialState = isCurrentlyPinned ? null : {
    matchId,
    team1Name: match.team1.name,
    team2Name: match.team2.name,
    score1: parseInt(match.team1.score, 10) || 0,
    score2: parseInt(match.team2.score, 10) || 0,
    status: match.status
  };

  chrome.runtime.sendMessage({ action, matchId, initialState }, (response) => {
    if (chrome.runtime.lastError) {
      console.error('Error toggling track:', chrome.runtime.lastError);
      return;
    }
    if (response && response.success) {
      if (isCurrentlyPinned) {
        trackedMatchId = null;
        lastTrackedState = null;
        trackedBanner.classList.add('hidden');
      } else {
        trackedMatchId = matchId;
        lastTrackedState = initialState;
        updateTrackedBanner(initialState);
      }
      renderMatches();
    }
  });
}

// Load map details for expanded accordion view
async function loadMapDetails(matchId, container) {
  const mapsList = container.querySelector('.maps-list');

  const cached = mapDetailsCache[matchId];
  if (cached && Date.now() - cached.timestamp < 30000) {
    renderMapsList(cached.maps, mapsList);
    updateCardLogos(matchId, cached.team1Logo, cached.team2Logo);
    return;
  }

  if (inFlightMapRequests.has(matchId)) return;
  inFlightMapRequests.add(matchId);

  try {
    const url = `https://www.vlr.gg/${matchId}/match-page`;
    const response = await fetch(url);
    if (!response.ok) throw new Error('Failed to fetch details');

    const html = await response.text();
    const parsedData = parseMapDetails(html);

    mapDetailsCache[matchId] = {
      maps: parsedData.maps,
      team1Logo: parsedData.team1Logo,
      team2Logo: parsedData.team2Logo,
      timestamp: Date.now()
    };

    if (container.isConnected) {
      renderMapsList(parsedData.maps, mapsList);
      updateCardLogos(matchId, parsedData.team1Logo, parsedData.team2Logo);
    }
  } catch (error) {
    console.error('Error fetching map details:', error);
    if (container.isConnected) {
      const errWrap = createEl('div', 'empty-state compact');
      errWrap.appendChild(createEl('p', '', 'Failed to load maps.'));
      mapsList.replaceChildren(errWrap);
    }
  } finally {
    inFlightMapRequests.delete(matchId);
  }
}

// Parse map details page HTML using DOMParser
function parseMapDetails(html, DomParserCtor = DOMParser) {
  const parser = new DomParserCtor();
  const doc = parser.parseFromString(html, 'text/html');
  const gameDivs = doc.querySelectorAll('.vm-stats-game');
  const maps = [];

  const t1LogoImg = doc.querySelector('.match-header-link.mod-1 img');
  const team1Logo = normalizeVlrUrl(t1LogoImg?.getAttribute('src') || '');

  const t2LogoImg = doc.querySelector('.match-header-link.mod-2 img');
  const team2Logo = normalizeVlrUrl(t2LogoImg?.getAttribute('src') || '');

  gameDivs.forEach((div) => {
    const gameId = div.getAttribute('data-game-id');
    if (!gameId || gameId === 'all') return;

    const header = div.querySelector('.vm-stats-game-header');
    if (!header) return;

    const mapName = cleanDomText(header.querySelector('.map span')) || 'Unknown Map';
    const rawDuration = header.querySelector('.map-duration')?.textContent?.trim() || '';
    const duration = rawDuration === '-' ? '' : rawDuration;

    const teamElements = header.querySelectorAll('.team');
    if (teamElements.length < 2) return;

    const t1ScoreEl = teamElements[0].querySelector('.score');
    const t2ScoreEl = teamElements[1].querySelector('.score');
    const t1ScoreText = t1ScoreEl?.textContent?.trim() || '';
    const t2ScoreText = t2ScoreEl?.textContent?.trim() || '';

    // Skip unplayed placeholder maps when map name is TBD and scores are absent
    if (mapName.toLowerCase() === 'tbd' && !t1ScoreText && !t2ScoreText) {
      return;
    }

    const t1Name = cleanDomText(teamElements[0].querySelector('.team-name'));
    const t1Score = parseInt(t1ScoreText, 10) || 0;
    const t1Win = t1ScoreEl?.classList.contains('mod-win') || false;

    const t2Name = cleanDomText(teamElements[1].querySelector('.team-name'));
    const t2Score = parseInt(t2ScoreText, 10) || 0;
    const t2Win = t2ScoreEl?.classList.contains('mod-win') || false;

    const hasLiveIndicator =
      header.classList.contains('mod-live') ||
      Boolean(div.querySelector('.live-tag')) ||
      Boolean(header.querySelector('.live-tag'));

    let status = 'upcoming';
    if (t1Win || t2Win) {
      status = 'completed';
    } else if (t1Score > 0 || t2Score > 0 || hasLiveIndicator) {
      status = 'live';
    }

    maps.push({
      name: mapName,
      duration,
      status,
      isLive: status === 'live',
      team1: { name: t1Name, score: t1Score, win: t1Win },
      team2: { name: t2Name, score: t2Score, win: t2Win }
    });
  });

  return {
    maps,
    team1Logo,
    team2Logo
  };
}

// Dynamically update card logos once details are loaded
function updateCardLogos(matchId, t1Logo, t2Logo) {
  const safeId = typeof CSS !== 'undefined' && CSS.escape ? CSS.escape(matchId) : matchId;
  const card = document.querySelector(`.match-card[data-id="${safeId}"]`);
  if (!card) return;

  const img1 = card.querySelector('.team-left .team-logo');
  const img2 = card.querySelector('.team-right .team-logo');

  if (img1 && t1Logo) {
    img1.src = normalizeVlrUrl(t1Logo);
    img1.classList.remove('hidden');
  }
  if (img2 && t2Logo) {
    img2.src = normalizeVlrUrl(t2Logo);
    img2.classList.remove('hidden');
  }
}

// Render map elements into expanded card list
function renderMapsList(maps, container) {
  container.replaceChildren();

  if (maps.length === 0) {
    const empty = createEl('div', 'empty-state compact');
    empty.appendChild(createEl('p', '', 'No maps played yet.'));
    container.appendChild(empty);
    return;
  }

  maps.forEach((m) => {
    const row = createEl('div', `map-row ${m.status}`);

    const mapNameEl = createEl('div', 'map-name', m.name);
    if (m.duration) {
      mapNameEl.append(' ');
      mapNameEl.appendChild(createEl('span', 'map-duration', `(${m.duration})`));
    }

    const scoresEl = createEl('div', 'map-scores');
    if (m.status === 'live') {
      scoresEl.appendChild(createEl('span', 'live-tag', 'LIVE'));
    }

    const t1Class = m.status === 'completed' ? (m.team1.win ? 'winner' : 'loser') : '';
    const t2Class = m.status === 'completed' ? (m.team2.win ? 'winner' : 'loser') : '';

    scoresEl.append(
      createEl('span', `map-score-val ${t1Class}`.trim(), String(m.team1.score)),
      createEl('span', 'map-score-sep', ':'),
      createEl('span', `map-score-val ${t2Class}`.trim(), String(m.team2.score))
    );

    row.append(mapNameEl, scoresEl);
    container.appendChild(row);
  });
}

// Empty State View
function showEmptyState() {
  let headingText = 'No matches found';
  let descText = 'There are no Valorant matches scheduled for today.';

  if (currentTab === 'live') {
    headingText = 'No live matches';
    descText = 'There are no live official matches at the moment. Check back later!';
  } else if (currentTab === 'upcoming') {
    headingText = 'No upcoming matches';
    descText = 'There are no upcoming matches scheduled right now.';
  } else if (currentTab === 'completed') {
    headingText = 'No completed matches';
    descText = 'No recently completed matches were found on the current schedule.';
  } else if (currentTab === 'tracked') {
    headingText = 'No tracked match';
    descText = 'Pin a match using the pin icon to track it here and display scores on the browser icon!';
  } else if (searchQuery) {
    headingText = 'No search results';
    descText = `Could not find any matches matching "${searchQuery}".`;
  }

  const wrapper = createEl('div', 'empty-state');
  wrapper.append(
    createSvgIcon(
      'M19 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm0 16H5V5h14v14zM17 12H7v2h10v-2z',
      'empty-state-icon'
    ),
    createEl('h3', '', headingText),
    createEl('p', '', descText)
  );
  matchesList.replaceChildren(wrapper);
}

// Error State View
function showErrorState() {
  const wrapper = createEl('div', 'empty-state');
  const title = createEl('h3', 'error-title', 'Connection Error');
  const desc = createEl(
    'p',
    '',
    'Failed to connect to VLR.gg. Please verify your internet connection or try again shortly.'
  );
  const retryBtn = createEl('button', 'tab-btn retry-btn', 'Retry');
  retryBtn.addEventListener('click', () => fetchMatches(true));

  wrapper.append(
    createSvgIcon(
      'M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-2h2v2zm0-4h-2V7h2v6z',
      'empty-state-icon error'
    ),
    title,
    desc,
    retryBtn
  );
  matchesList.replaceChildren(wrapper);
}

// Clean up nested HTML elements and alternative names to return clean text
function cleanDomText(el) {
  if (!el) return '';
  for (const child of el.childNodes) {
    if (child.nodeType === 3) {
      const text = child.textContent.trim();
      if (text.length > 0) return text;
    }
  }
  const lines = el.textContent.split('\n').map((l) => l.trim()).filter((l) => l.length > 0);
  return lines[0] || '';
}

if (typeof module !== 'undefined' && module.exports) {
  module.exports = {
    normalizeVlrUrl,
    getFlagCode,
    parseMatches,
    parseMapDetails,
    cleanDomText
  };
}
