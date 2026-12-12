// VALORANT Live Esports Tracker - Background Service Worker

const ALARM_NAME = 'poll-tracked-match';
const DEFAULT_INTERVAL_MINUTES = 1;

if (typeof chrome !== 'undefined' && chrome.runtime) {
  chrome.runtime.onInstalled.addListener(() => {
    console.log('VALORANT Live Tracker Extension Installed.');
    syncAlarmState();
  });

  chrome.runtime.onStartup.addListener(() => {
    syncAlarmState();
  });

  chrome.alarms.onAlarm.addListener((alarm) => {
    if (alarm.name === ALARM_NAME) {
      pollTrackedMatch();
    }
  });

  chrome.runtime.onMessage.addListener((request, sender, sendResponse) => {
    if (request.action === 'trackMatch') {
      const initialState = request.initialState || null;
      chrome.storage.local.set({ trackedMatchId: request.matchId, lastState: initialState }, () => {
        console.log(`Now tracking match: ${request.matchId}`);
        if (initialState) {
          updateBadge(initialState);
        }
        ensurePollingAlarm();
        pollTrackedMatch();
        sendResponse({ success: true });
      });
      return true;
    } else if (request.action === 'untrackMatch') {
      chrome.storage.local.remove(['trackedMatchId', 'lastState'], () => {
        console.log('Stopped tracking match.');
        clearPollingAlarm();
        chrome.action.setBadgeText({ text: '' });
        sendResponse({ success: true });
      });
      return true;
    }
  });
}

function ensurePollingAlarm() {
  chrome.alarms.get(ALARM_NAME, (existing) => {
    if (!existing) {
      chrome.alarms.create(ALARM_NAME, {
        periodInMinutes: DEFAULT_INTERVAL_MINUTES,
        when: Date.now() + 5000
      });
    }
  });
}

function clearPollingAlarm() {
  chrome.alarms.clear(ALARM_NAME);
}

async function syncAlarmState() {
  const data = await chrome.storage.local.get(['trackedMatchId', 'lastState']);
  if (!data.trackedMatchId) {
    clearPollingAlarm();
    chrome.action.setBadgeText({ text: '' });
    return;
  }

  if (data.lastState && data.lastState.matchId === data.trackedMatchId) {
    updateBadge(data.lastState);
    if (data.lastState.status === 'completed') {
      clearPollingAlarm();
      return;
    }
  }

  ensurePollingAlarm();
  pollTrackedMatch();
}

// Main polling function
async function pollTrackedMatch() {
  try {
    const data = await chrome.storage.local.get(['trackedMatchId', 'lastState']);
    const matchId = data.trackedMatchId;

    if (!matchId) {
      clearPollingAlarm();
      chrome.action.setBadgeText({ text: '' });
      return;
    }

    console.log(`Polling match details for ID: ${matchId}`);
    const url = `https://www.vlr.gg/${matchId}/match-page`;
    const response = await fetch(url);

    if (!response.ok) {
      throw new Error(`HTTP error! status: ${response.status}`);
    }

    const html = await response.text();
    const fallbackNames =
      data.lastState && data.lastState.matchId === matchId
        ? { team1Name: data.lastState.team1Name, team2Name: data.lastState.team2Name }
        : {};
    const parsedState = parseMatchHtml(html, matchId, fallbackNames);

    // Re-check trackedMatchId in case user untracked while request was in flight
    const latest = await chrome.storage.local.get(['trackedMatchId']);
    if (latest.trackedMatchId !== matchId) {
      return;
    }

    if (parsedState) {
      updateBadge(parsedState);
      checkForNotifications(data.lastState, parsedState);
      await chrome.storage.local.set({ lastState: parsedState });

      if (parsedState.status === 'completed') {
        clearPollingAlarm();
      }
    }
  } catch (error) {
    console.error('Error during match polling:', error);
  }
}

// Clean up any inner HTML tags or alternate/short names from team names
function cleanTeamName(name) {
  if (!name) return '';
  return name.split('<')[0].replace(/[\n\t]/g, '').replace(/\s+/g, ' ').trim();
}

// Regex parser for match page HTML
function parseMatchHtml(html, matchId, fallbackNames = {}) {
  try {
    const t1Match = html.match(/class="[^"]*match-header-link[^"]*mod-1[\s\S]*?<div class="wf-title-med[^"]*">([\s\S]*?)<\/div>/i);
    const parsedT1 = t1Match ? cleanTeamName(t1Match[1]) : '';
    const team1Name = parsedT1 || fallbackNames.team1Name || 'Team 1';

    const t2Match = html.match(/class="[^"]*match-header-link[^"]*mod-2[\s\S]*?<div class="wf-title-med[^"]*">([\s\S]*?)<\/div>/i);
    const parsedT2 = t2Match ? cleanTeamName(t2Match[1]) : '';
    const team2Name = parsedT2 || fallbackNames.team2Name || 'Team 2';

    const statusBox = html.match(/<div class="match-header-vs-score">[\s\S]*?<div class="match-header-vs-note">([\s\S]*?)<\/div>/i);
    let status = statusBox ? statusBox[1].trim().toLowerCase() : 'upcoming';

    if (status.includes('final')) {
      status = 'completed';
    } else if (status.includes('live')) {
      status = 'live';
    } else {
      status = 'upcoming';
    }

    const scoreBox = html.match(/<div class="match-header-vs-score">[\s\S]*?<div class="[^"]*js-spoiler[^"]*">([\s\S]*?)<\/div>/i);
    let score1 = 0;
    let score2 = 0;

    if (scoreBox) {
      const numbers = scoreBox[1].match(/\d+/g);
      if (numbers && numbers.length >= 2) {
        score1 = parseInt(numbers[0], 10);
        score2 = parseInt(numbers[1], 10);
      }
    }

    return {
      matchId,
      team1Name,
      team2Name,
      score1,
      score2,
      status
    };
  } catch (e) {
    console.error('Failed to parse match HTML:', e);
    return null;
  }
}

// Update Extension Icon Badge
function updateBadge(state) {
  const { status, score1, score2 } = state;

  if (status === 'live') {
    chrome.action.setBadgeText({ text: `${score1}-${score2}` });
    chrome.action.setBadgeBackgroundColor({ color: '#ff4655' });
  } else if (status === 'completed') {
    chrome.action.setBadgeText({ text: `${score1}-${score2}` });
    chrome.action.setBadgeBackgroundColor({ color: '#768090' });
  } else {
    chrome.action.setBadgeText({ text: 'UP' });
    chrome.action.setBadgeBackgroundColor({ color: '#00bcd4' });
  }
}

// Push system notifications when there's an update
function checkForNotifications(oldState, newState) {
  if (!oldState || oldState.matchId !== newState.matchId) return;

  const title = 'VALORANT Match Update';
  let message = '';

  const team1 = newState.team1Name;
  const team2 = newState.team2Name;

  if (oldState.status !== newState.status) {
    if (newState.status === 'live') {
      message = `Match is now LIVE: ${team1} vs. ${team2}`;
    } else if (newState.status === 'completed') {
      message = `Match finished! Final Score: ${team1} ${newState.score1} - ${newState.score2} ${team2}`;
    }
  } else if (oldState.score1 !== newState.score1 || oldState.score2 !== newState.score2) {
    message = `Score update: ${team1} ${newState.score1} - ${newState.score2} ${team2}`;
  }

  if (message) {
    chrome.notifications.create(`vlr-notification-${Date.now()}`, {
      type: 'basic',
      iconUrl: 'icons/icon128.png',
      title,
      message,
      priority: 2
    });
  }
}

if (typeof module !== 'undefined' && module.exports) {
  module.exports = {
    cleanTeamName,
    parseMatchHtml
  };
}
