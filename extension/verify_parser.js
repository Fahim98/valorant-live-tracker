// VALORANT Tracker - Extension Parser & Helper Verification Script
const assert = require('assert');
const { cleanTeamName, parseMatchHtml } = require('./background.js');
const { normalizeVlrUrl, getFlagCode } = require('./popup.js');

console.log('--- STARTING EXTENSION PARSER VERIFICATION ---');

// Fixture 1: Completed match detail page (with nested span in team name and no trailing space on js-spoiler)
const completedDetailHtml = `
<div class="match-header-super">
  <a class="match-header-link mod-1" href="/team/1">
    <div class="wf-title-med">
      Ninetails <span class="ge-text-light">(NT)</span>
    </div>
  </a>
  <div class="match-header-vs">
    <div class="match-header-vs-score">
      <div class="js-spoiler">
        <span>2</span> : <span>0</span>
      </div>
      <div class="match-header-vs-note">final</div>
    </div>
  </div>
  <a class="match-header-link mod-2" href="/team/2">
    <div class="wf-title-med">BLITZRAY GC</div>
  </a>
</div>
`;

// Fixture 2: Live match detail page (with trailing space on js-spoiler and newlines)
const liveDetailHtml = `
<div class="match-header-super">
  <a class="match-header-link mod-1" href="/team/10">
    <div class="wf-title-med">
      Paper Rex
    </div>
  </a>
  <div class="match-header-vs">
    <div class="match-header-vs-score">
      <div class="js-spoiler ">
        1
        -
        1
      </div>
      <div class="match-header-vs-note">live</div>
    </div>
  </div>
  <a class="match-header-link mod-2" href="/team/20">
    <div class="wf-title-med">Fnatic</div>
  </a>
</div>
`;

// Fixture 3: Upcoming match detail page
const upcomingDetailHtml = `
<div class="match-header-super">
  <a class="match-header-link mod-1" href="/team/30">
    <div class="wf-title-med">Team Heretics</div>
  </a>
  <div class="match-header-vs">
    <div class="match-header-vs-score">
      <div class="match-header-vs-note">2h 15m</div>
    </div>
  </div>
  <a class="match-header-link mod-2" href="/team/40">
    <div class="wf-title-med">G2 Esports</div>
  </a>
</div>
`;

// 1. Verify cleanTeamName
assert.strictEqual(cleanTeamName('Ninetails <span class="ge-text-light">(NT)</span>'), 'Ninetails');
assert.strictEqual(cleanTeamName('\n\tBLITZRAY   GC\t'), 'BLITZRAY GC');
console.log('PASS: cleanTeamName strips nested tags and normalizes whitespace');

// 2. Verify parseMatchHtml on completed, live, and upcoming fixtures
const completed = parseMatchHtml(completedDetailHtml, '12345');
assert.deepStrictEqual(completed, {
  matchId: '12345',
  team1Name: 'Ninetails',
  team2Name: 'BLITZRAY GC',
  score1: 2,
  score2: 0,
  status: 'completed'
});
console.log('PASS: parseMatchHtml handles completed match without trailing space in js-spoiler');

const live = parseMatchHtml(liveDetailHtml, '67890');
assert.deepStrictEqual(live, {
  matchId: '67890',
  team1Name: 'Paper Rex',
  team2Name: 'Fnatic',
  score1: 1,
  score2: 1,
  status: 'live'
});
console.log('PASS: parseMatchHtml handles live match');

const upcoming = parseMatchHtml(upcomingDetailHtml, '55555');
assert.deepStrictEqual(upcoming, {
  matchId: '55555',
  team1Name: 'Team Heretics',
  team2Name: 'G2 Esports',
  score1: 0,
  score2: 0,
  status: 'upcoming'
});
console.log('PASS: parseMatchHtml handles upcoming match');

const fallback = parseMatchHtml('<div>Unrecognized markup</div>', '77777', {
  team1Name: 'Sentinels',
  team2Name: 'LOUD'
});
assert.deepStrictEqual(fallback, {
  matchId: '77777',
  team1Name: 'Sentinels',
  team2Name: 'LOUD',
  score1: 0,
  score2: 0,
  status: 'upcoming'
});
console.log('PASS: parseMatchHtml preserves fallback team names');

// 3. Verify popup URL and flag normalization helpers
assert.strictEqual(normalizeVlrUrl('/img/vlr/tmp/vlr.png'), 'https://www.vlr.gg/img/vlr/tmp/vlr.png');
assert.strictEqual(normalizeVlrUrl('//owcdn.net/img/logo.png'), 'https://owcdn.net/img/logo.png');
assert.strictEqual(normalizeVlrUrl('https://owcdn.net/img/logo.png'), 'https://owcdn.net/img/logo.png');
assert.strictEqual(normalizeVlrUrl(''), '');
console.log('PASS: normalizeVlrUrl handles root-relative, protocol-relative, and absolute URLs');

assert.strictEqual(getFlagCode('flag mod-na'), 'un');
assert.strictEqual(getFlagCode('flag mod-ap'), 'un');
assert.strictEqual(getFlagCode('flag mod-la'), 'un');
assert.strictEqual(getFlagCode('flag mod-en'), 'gb-eng');
assert.strictEqual(getFlagCode('flag mod-kr'), 'kr');
assert.strictEqual(getFlagCode('flag'), 'un');
console.log('PASS: getFlagCode normalizes region codes and standard country codes');

console.log('\nALL EXTENSION VERIFICATION CHECKS PASSED!');
