package com.example.valoranttracker.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

data class MatchItem(
    val id: String,
    val team1Name: String,
    val team2Name: String,
    val team1Score: String,
    val team2Score: String,
    val time: String,
    val status: String,
    val event: String,
    val flag1: String,
    val flag2: String
)

data class MapScore(
    val name: String,
    val score1: Int,
    val score2: Int,
    val status: String // "live", "completed"
)

data class PlayerStats(
    val name: String,
    val team: String,
    val agent: String,
    val rating: String,
    val acs: String,
    val kills: Int,
    val deaths: Int,
    val assists: Int
)

data class MatchDetailExpanded(
    val matchId: String,
    val team1LogoUrl: String,
    val team2LogoUrl: String,
    val maps: List<MapScore>,
    val team1Players: List<PlayerStats>,
    val team2Players: List<PlayerStats>
)

data class MatchDetail(
    val matchId: String,
    val team1Name: String,
    val team2Name: String,
    val score1: Int,
    val score2: Int,
    val status: String
)

object MatchParser {

    private fun cleanTextNode(element: Element?): String {
        if (element == null) return ""
        val textNode = element.textNodes().firstOrNull()?.text()?.trim()
        if (!textNode.isNullOrEmpty()) {
            return textNode
        }
        return element.text().trim()
    }

    private fun parseFlagCode(element: Element?): String {
        val flagSpan = element?.selectFirst(".flag") ?: return "un"
        val classAttr = flagSpan.attr("class") ?: return "un"
        val parts = classAttr.split("\\s+".toRegex())
        for (part in parts) {
            if (part.startsWith("mod-") && part.length > 4) {
                return part.substring(4)
            }
        }
        return "un"
    }

    private fun normalizeUrl(url: String?): String {
        if (url.isNullOrEmpty()) return ""
        return when {
            url.startsWith("https:") -> url
            url.startsWith("http:") -> url
            url.startsWith("//") -> "https:$url"
            else -> "https://www.vlr.gg$url"
        }
    }

    fun parseMatches(html: String): List<MatchItem> {
        val matches = mutableListOf<MatchItem>()
        try {
            val doc = Jsoup.parse(html)
            val cards = doc.select(".match-item")
            for (card in cards) {
                val href = card.attr("href") ?: continue
                val matchId = href.split("/").filter { it.isNotEmpty() }.firstOrNull() ?: continue

                val status = when {
                    card.hasClass("mod-live") -> "live"
                    card.hasClass("mod-completed") -> "completed"
                    else -> "upcoming"
                }

                val time = card.selectFirst(".match-item-time")?.text()?.trim() ?: ""
                val event = card.selectFirst(".match-item-event")?.text()?.trim() ?: ""

                val teamElements = card.select(".match-item-vs-team")
                if (teamElements.size < 2) continue

                val team1Name = cleanTextNode(teamElements[0].selectFirst(".match-item-vs-team-name"))
                val team1Score = teamElements[0].selectFirst(".match-item-vs-team-score")?.text()?.trim() ?: ""
                val flag1 = parseFlagCode(teamElements[0].selectFirst(".match-item-vs-team-name"))

                val team2Name = cleanTextNode(teamElements[1].selectFirst(".match-item-vs-team-name"))
                val team2Score = teamElements[1].selectFirst(".match-item-vs-team-score")?.text()?.trim() ?: ""
                val flag2 = parseFlagCode(teamElements[1].selectFirst(".match-item-vs-team-name"))

                matches.add(
                    MatchItem(
                        id = matchId,
                        team1Name = team1Name,
                        team2Name = team2Name,
                        team1Score = team1Score,
                        team2Score = team2Score,
                        time = time,
                        status = status,
                        event = event,
                        flag1 = flag1,
                        flag2 = flag2
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return matches
    }

    fun parseMatchDetailExpanded(html: String, matchId: String): MatchDetailExpanded? {
        return try {
            val doc = Jsoup.parse(html)

            // 1. Extract Team Logos
            val t1LogoImg = doc.selectFirst(".match-header-link.mod-1 img")
            val team1LogoUrl = normalizeUrl(t1LogoImg?.attr("src"))

            val t2LogoImg = doc.selectFirst(".match-header-link.mod-2 img")
            val team2LogoUrl = normalizeUrl(t2LogoImg?.attr("src"))

            // 2. Extract Maps List & Scores
            val maps = mutableListOf<MapScore>()
            val mapHeaders = doc.select(".vm-stats-game-header")
            for (header in mapHeaders) {
                val mapName = header.selectFirst(".map span")?.text()?.trim() ?: continue
                val teamScores = header.select(".score")
                if (teamScores.size < 2) continue
                val score1 = teamScores[0].text().trim().toIntOrNull() ?: 0
                val score2 = teamScores[1].text().trim().toIntOrNull() ?: 0
                val isLive = header.selectFirst(".live-tag") != null || header.hasClass("mod-live")
                
                maps.add(
                    MapScore(
                        name = mapName,
                        score1 = score1,
                        score2 = score2,
                        status = if (isLive) "live" else "completed"
                    )
                )
            }

            // 3. Extract Player Stats from the "All Maps" Overview (tab data-game-id="all")
            val overviewSection = doc.selectFirst(".vm-stats-game[data-game-id=all]")
            val playerTables = overviewSection?.select(".wf-table-inset") ?: doc.select(".wf-table-inset")

            val team1Players = mutableListOf<PlayerStats>()
            val team2Players = mutableListOf<PlayerStats>()

            if (playerTables.size >= 2) {
                parseTablePlayers(playerTables[0], team1Players)
                parseTablePlayers(playerTables[1], team2Players)
            }

            MatchDetailExpanded(
                matchId = matchId,
                team1LogoUrl = team1LogoUrl,
                team2LogoUrl = team2LogoUrl,
                maps = maps,
                team1Players = team1Players,
                team2Players = team2Players
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun parseMatchDetail(html: String, matchId: String): MatchDetail? {
        return try {
            val doc = Jsoup.parse(html)
            
            // Extract Team 1 Name
            val t1Link = doc.selectFirst(".match-header-link.mod-1")
            val t1Title = t1Link?.selectFirst(".wf-title-med")
            val team1Name = cleanTextNode(t1Title).ifEmpty { "Team 1" }

            // Extract Team 2 Name
            val t2Link = doc.selectFirst(".match-header-link.mod-2")
            val t2Title = t2Link?.selectFirst(".wf-title-med")
            val team2Name = cleanTextNode(t2Title).ifEmpty { "Team 2" }

            // Extract status
            val scoreBox = doc.selectFirst(".match-header-vs-score")
            val statusBox = scoreBox?.selectFirst(".match-header-vs-note")
            val statusText = statusBox?.text()?.trim()?.lowercase() ?: "upcoming"
            val status = when {
                statusText.contains("final") -> "completed"
                statusText.contains("live") -> "live"
                else -> "upcoming"
            }

            // Extract scores
            val jsSpoiler = scoreBox?.selectFirst(".js-spoiler")
            var score1 = 0
            var score2 = 0
            if (jsSpoiler != null) {
                val scoreParts = jsSpoiler.text().split("-").map { it.trim() }
                if (scoreParts.size >= 2) {
                    score1 = scoreParts[0].toIntOrNull() ?: 0
                    score2 = scoreParts[1].toIntOrNull() ?: 0
                }
            }

            MatchDetail(
                matchId = matchId,
                team1Name = team1Name,
                team2Name = team2Name,
                score1 = score1,
                score2 = score2,
                status = status
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun parseTablePlayers(table: Element, list: MutableList<PlayerStats>) {
        val rows = table.select("tbody tr")
        for (row in rows) {
            if (row.selectFirst("td") == null) continue

            val nameElement = row.selectFirst(".mod-player") ?: continue
            val playerName = cleanTextNode(nameElement.selectFirst("a"))
            val teamAbbr = nameElement.selectFirst(".ge-text-light")?.text()?.trim() ?: ""

            // Agent name parsing (handles titles, alts, and image path fallback)
            val agentImg = row.selectFirst(".mod-agents img")
            var agentName = agentImg?.attr("title") ?: agentImg?.attr("alt") ?: ""
            if (agentName.isEmpty()) {
                val src = agentImg?.attr("src") ?: ""
                val lastSlash = src.lastIndexOf('/')
                val lastDot = src.lastIndexOf('.')
                if (lastSlash != -1 && lastDot != -1 && lastDot > lastSlash) {
                    agentName = src.substring(lastSlash + 1, lastDot)
                }
            }

            val rating = parseStatCell(row.selectFirst(".mod-rating"))
            val acs = parseStatCell(row.selectFirst(".mod-acs"))
            val kills = parseStatCell(row.selectFirst(".mod-k")).toIntOrNull() ?: 0
            val deaths = parseStatCell(row.selectFirst(".mod-d")).toIntOrNull() ?: 0
            val assists = parseStatCell(row.selectFirst(".mod-a")).toIntOrNull() ?: 0

            list.add(
                PlayerStats(
                    name = playerName,
                    team = teamAbbr,
                    agent = agentName.lowercase(),
                    rating = rating,
                    acs = acs,
                    kills = kills,
                    deaths = deaths,
                    assists = assists
                )
            )
        }
    }

    private fun parseStatCell(cell: Element?): String {
        if (cell == null) return ""
        val bothVal = cell.selectFirst(".stats-sq.mod-both")
        if (bothVal != null) {
            return bothVal.text().trim()
        }
        return cell.text().trim()
    }
}
