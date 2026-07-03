// VALORANT Tracker - Scraper/Regex Parser Verification Script
const fs = require('fs');
const path = require('path');

// Target paths to the offline HTML snippets we downloaded during research
const MATCH_DETAIL_PATH = path.join(
  'C:', 'Users', 'PC', '.gemini', 'antigravity', 'brain', 
  'e78190d1-a34f-41f4-9474-a053378ba7d0', 'scratch', 'match_detail_snippet.html'
);
const MATCH_LIST_PATH = path.join(
  'C:', 'Users', 'PC', '.gemini', 'antigravity', 'brain', 
  'e78190d1-a34f-41f4-9474-a053378ba7d0', 'scratch', 'vlr_matches_snippet.html'
);

console.log('--- STARTING VERIFICATION ---');

// Clean up any inner HTML tags or alternate/short names from team names
function cleanTeamName(name) {
  if (!name) return '';
  return name.split('<')[0].replace(/[\n\t]/g, '').replace(/\s+/g, ' ').trim();
}

// 1. Verify background.js regex parser on match detail snippet
function verifyBackgroundParser() {
  console.log('\nTesting background.js parser on match_detail_snippet.html...');
  if (!fs.existsSync(MATCH_DETAIL_PATH)) {
    console.error(`Error: File not found at ${MATCH_DETAIL_PATH}`);
    return false;
  }
  
  const html = fs.readFileSync(MATCH_DETAIL_PATH, 'utf-8');
  
  // Extract Team 1 Name
  const t1Match = html.match(/class="[^"]*match-header-link[^"]*mod-1[\s\S]*?<div class="wf-title-med[^"]*">([\s\S]*?)<\/div>/i);
  const team1Name = t1Match ? cleanTeamName(t1Match[1]) : 'Team 1 (Not parsed)';

  // Extract Team 2 Name
  const t2Match = html.match(/class="[^"]*match-header-link[^"]*mod-2[\s\S]*?<div class="wf-title-med[^"]*">([\s\S]*?)<\/div>/i);
  const team2Name = t2Match ? cleanTeamName(t2Match[1]) : 'Team 2 (Not parsed)';

  // Extract status
  const statusBox = html.match(/<div class="match-header-vs-score">[\s\S]*?<div class="match-header-vs-note">([\s\S]*?)<\/div>/i);
  let status = statusBox ? statusBox[1].trim().toLowerCase() : 'upcoming';
  if (status.includes('final')) status = 'completed';
  else if (status.includes('live')) status = 'live';
  else status = 'upcoming';

  // Extract scores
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

  console.log('Parsed Results:');
  console.log(`  Team 1: "${team1Name}"`);
  console.log(`  Team 2: "${team2Name}"`);
  console.log(`  Status: "${status}"`);
  console.log(`  Overall Score: ${score1} - ${score2}`);
  
  // Validation checks
  const success = team1Name === 'Ninetails' && team2Name === 'BLITZRAY GC' && status === 'completed' && score1 === 2 && score2 === 0;
  if (success) {
    console.log('✅ Background Parser Matches Expected Values!');
  } else {
    console.error('❌ Background Parser MISMATCHED Expected Values!');
  }
  return success;
}

// 2. Verify map details parser using regexes mimicking DOM traversal on node
function verifyMapDetailsParser() {
  console.log('\nTesting map details parser on match_detail_snippet.html...');
  if (!fs.existsSync(MATCH_DETAIL_PATH)) return false;
  
  const html = fs.readFileSync(MATCH_DETAIL_PATH, 'utf-8');
  
  // Find all divs matching class="vm-stats-game " using regex
  const gameDivRegex = /<div class="vm-stats-game\s*[^"]*"[^>]*data-game-id="(\d+)"[\s\S]*?<\/div>\s*<\/div>/gi;
  let match;
  const maps = [];
  
  // Let's search inside the HTML for the game structures
  // Note: Since nested divs are complex for regex, we can find the headers specifically
  const headerRegex = /<div class="vm-stats-game-header">[\s\S]*?<\/div>\s*<\/div>\s*<\/div>/gi;
  const headers = html.match(headerRegex) || [];
  
  console.log(`Found ${headers.length} map headers in HTML.`);
  
  headers.forEach((header, index) => {
    // Extract map name
    const mapNameMatch = header.match(/<div class="map">[\s\S]*?<span[^>]*>([\s\S]*?)<\/span>/i);
    const mapName = mapNameMatch ? mapNameMatch[1].trim() : 'Unknown';
    
    // Extract scores
    const teamScores = header.match(/<div class="score[^"]*"[^>]*>([\s\S]*?)<\/div>/gi) || [];
    const score1 = teamScores[0] ? parseInt(teamScores[0].replace(/<[^>]*>/g, '').trim(), 10) : 0;
    const score2 = teamScores[1] ? parseInt(teamScores[1].replace(/<[^>]*>/g, '').trim(), 10) : 0;
    
    // Extract team names
    const teamNames = header.match(/<div class="team-name">([\s\S]*?)<\/div>/gi) || [];
    const name1 = teamNames[0] ? teamNames[0].replace(/<[^>]*>/g, '').trim() : 'Team 1';
    const name2 = teamNames[1] ? teamNames[1].replace(/<[^>]*>/g, '').trim() : 'Team 2';

    console.log(`  Map ${index + 1}: ${mapName}`);
    console.log(`    ${name1} (${score1}) vs (${score2}) ${name2}`);
    maps.push({ mapName, score1, score2 });
  });

  const success = maps.length >= 2 && maps[0].mapName.includes('Pearl') && maps[0].score1 === 13 && maps[0].score2 === 6;
  if (success) {
    console.log('✅ Map Details Parser Matches Expected Values!');
  } else {
    console.error('❌ Map Details Parser MISMATCHED Expected Values!');
  }
  return success;
}

// Run tests
const bgOk = verifyBackgroundParser();
const mapsOk = verifyMapDetailsParser();

if (bgOk && mapsOk) {
  console.log('\n🎉 ALL OFF-LINE PARSER TESTS PASSED!');
  process.exit(0);
} else {
  console.error('\n⚠️ SOME PARSER TESTS FAILED. CHECK REGEX RULES!');
  process.exit(1);
}
