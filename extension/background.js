// VALORANT Live Esports Tracker - Background Service Worker

const ALARM_NAME = 'poll-tracked-match';
const DEFAULT_INTERVAL_MINUTES = 1; // 1 minute when live, or fallback

chrome.runtime.onInstalled.addListener(() => {
  console.log('VALORANT Live Tracker Extension Installed.');
  setupAlarms();
});

chrome.runtime.onStartup.addListener(() => {
  setupAlarms();
});

// Setup periodic alarm
function setupAlarms() {
  chrome.alarms.clearAll(() => {
    chrome.alarms.create(ALARM_NAME, {
      periodInMinutes: DEFAULT_INTERVAL_MINUTES,
      when: Date.now() + 5000 // start after 5s
    });
    console.log('Alarms initialized.');
  });
}

// Listen to alarms
chrome.alarms.onAlarm.addListener((alarm) => {
  if (alarm.name === ALARM_NAME) {
    pollTrackedMatch();
  }
});

// Main polling function
async function pollTrackedMatch() {
  try {
    const data = await chrome.storage.local.get(['trackedMatchId', 'lastState']);
    const matchId = data.trackedMatchId;
    
    if (!matchId) {
      // No match tracked, clear badge
      chrome.action.setBadgeText({ text: '' });
      return;
    }

    console.log(`Polling match details for ID: ${matchId}`);
    const url = `https://www.vlr.gg/${matchId}/match-page`;
    
    const response = await fetch(url, {
      headers: {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36'
      }
    });

    if (!response.ok) {
      throw new Error(`HTTP error! status: ${response.status}`);
    }

    const html = await response.text();
    const parsedState = parseMatchHtml(html, matchId);
    
    if (parsedState) {
      updateBadge(parsedState);
      checkForNotifications(data.lastState, parsedState);
      
      // Save state to compare next time
      await chrome.storage.local.set({ lastState: parsedState });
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
function parseMatchHtml(html, matchId) {
  try {
    // Extract Team 1 Name
    const t1Match = html.match(/class="[^"]*match-header-link[^"]*mod-1[\s\S]*?<div class="wf-title-med[^"]*">([\s\S]*?)<\/div>/i);
    const team1Name = t1Match ? cleanTeamName(t1Match[1]) : 'Team 1';

    // Extract Team 2 Name
    const t2Match = html.match(/class="[^"]*match-header-link[^"]*mod-2[\s\S]*?<div class="wf-title-med[^"]*">([\s\S]*?)<\/div>/i);
    const team2Name = t2Match ? cleanTeamName(t2Match[1]) : 'Team 2';

    // Extract match status (first match-header-vs-note inside match-header-vs-score)
    const statusBox = html.match(/<div class="match-header-vs-score">[\s\S]*?<div class="match-header-vs-note">([\s\S]*?)<\/div>/i);
    let status = statusBox ? statusBox[1].trim().toLowerCase() : 'upcoming';
    
    // Clean up status
    if (status.includes('final')) {
      status = 'completed';
    } else if (status.includes('live')) {
      status = 'live';
    } else {
      status = 'upcoming';
    }

    // Extract overall map scores
    const scoreBox = html.match(/<div class="match-header-vs-score">[\s\S]*?<div class="js-spoiler ">([\s\S]*?)<\/div>/i);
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
    chrome.action.setBadgeBackgroundColor({ color: '#ff4655' }); // Valorant Coral Red
  } else if (status === 'completed') {
    chrome.action.setBadgeText({ text: `${score1}-${score2}` });
    chrome.action.setBadgeBackgroundColor({ color: '#768090' }); // Muted Grey
  } else {
    chrome.action.setBadgeText({ text: 'UP' });
    chrome.action.setBadgeBackgroundColor({ color: '#00bcd4' }); // Cyan/Blue
  }
}

// Push system notifications when there's an update
function checkForNotifications(oldState, newState) {
  if (!oldState) return;
  
  const title = `VALORANT Match Update`;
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
      title: title,
      message: message,
      priority: 2
    });
  }
}

// Listen for tracking messages from popup
chrome.runtime.onMessage.addListener((request, sender, sendResponse) => {
  if (request.action === 'trackMatch') {
    chrome.storage.local.set({ trackedMatchId: request.matchId, lastState: null }, () => {
      console.log(`Now tracking match: ${request.matchId}`);
      pollTrackedMatch();
      sendResponse({ success: true });
    });
    return true; // async response
  } else if (request.action === 'untrackMatch') {
    chrome.storage.local.remove(['trackedMatchId', 'lastState'], () => {
      console.log('Stopped tracking match.');
      chrome.action.setBadgeText({ text: '' });
      sendResponse({ success: true });
    });
    return true;
  }
});
