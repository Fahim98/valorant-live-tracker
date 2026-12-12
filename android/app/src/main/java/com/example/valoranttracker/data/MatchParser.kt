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
    val flag2: String,
    val stage: String = "",
    val eta: String = "",
    val eventIconUrl: String = ""
)

data class MapScore(
    val name: String,
    val score1: Int,
    val score2: Int,
    val status: String, // "live", "completed", "upcoming"
    val duration: String = ""
)

data class PlayerStats(
    val name: String,
    val team: String,
    val agent: String,
    val rating: String,
    val acs: String,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val agentIconUrl: String = ""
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

    private val REGION_TO_UN = setOf("ap", "la", "na", "sea", "oce", "int", "emea", "gc")

    private fun cleanTextNode(element: Element?): String {
        if (element == null) return ""
        val textNode = element.textNodes().firstOrNull { it.text().isNotBlank() }?.text()?.trim()
        if (!textNode.isNullOrEmpty()) {
            return textNode
        }
        return element.text().trim()
    }

    private fun extractPlayerName(linkElement: Element?): String {
        if (linkElement == null) return ""
        val textOf = linkElement.selectFirst(".text-of")?.text()?.trim()
        if (!textOf.isNullOrEmpty()) return textOf

        val clone = linkElement.clone()
        clone.select(".ge-text-light").remove()
        return clone.text().replace(Regex("\\s+"), " ").trim()
    }

    private fun extractEventName(eventElement: Element?): String {
        if (eventElement == null) return ""
        val clone = eventElement.clone()
        clone.select(".match-item-event-series").remove()
        return clone.text().replace(Regex("\\s+"), " ").trim()
    }

    internal fun parseFlagCode(element: Element?): String {
        val flagSpan = element?.selectFirst(".flag") ?: return "un"
        val classAttr = flagSpan.attr("class")
        val parts = classAttr.split(Regex("\\s+"))
        for (part in parts) {
            if (part.startsWith("mod-") && part.length > 4) {
                val code = part.substring(4).lowercase()
                return when {
                    code in REGION_TO_UN -> "un"
                    code == "en" -> "gb-eng"
                    else -> code
                }
            }
        }
        return "un"
    }

    internal fun normalizeUrl(url: String?): String {
        if (url.isNullOrBlank()) return ""
        val trimmed = url.trim()
        return when {
            trimmed.startsWith("https:") -> trimmed
            trimmed.startsWith("http:") -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/") -> "https://www.vlr.gg$trimmed"
            else -> "https://www.vlr.gg/$trimmed"
        }
    }

    fun parseMatches(html: String): List<MatchItem> {
        val matches = mutableListOf<MatchItem>()
        val seenIds = HashSet<String>()
        try {
            val doc = Jsoup.parse(html)
            val cards = doc.select(".match-item")
            for (card in cards) {
                val href = card.attr("href")
                if (href.isBlank()) continue
                val matchId = href.split("/").firstOrNull { it.isNotEmpty() } ?: continue
                if (!seenIds.add(matchId)) continue

                val rawStatus = card.selectFirst(".ml-status")?.text()?.trim()?.lowercase() ?: ""
                val status = when {
                    card.hasClass("mod-live") || rawStatus.contains("live") -> "live"
                    card.hasClass("mod-completed") ||
                        rawStatus.contains("completed") ||
                        rawStatus.contains("final") -> "completed"
                    else -> "upcoming"
                }

                val time = card.selectFirst(".match-item-time")?.text()?.trim() ?: ""
                val eta = card.selectFirst(".ml-eta")?.text()?.trim() ?: ""
                val stage = card.selectFirst(".match-item-event-series")
                    ?.text()
                    ?.replace(Regex("\\s+"), " ")
                    ?.trim() ?: ""
                val event = extractEventName(card.selectFirst(".match-item-event"))
                val eventIconUrl = normalizeUrl(card.selectFirst(".match-item-icon img")?.attr("src"))

                val teamElements = card.select(".match-item-vs-team")
                if (teamElements.size < 2) continue

                val team1Name = cleanTextNode(teamElements[0].selectFirst(".match-item-vs-team-name"))
                    .ifEmpty { "TBD" }
                val team1Score = teamElements[0].selectFirst(".match-item-vs-team-score")?.text()?.trim() ?: ""
                val flag1 = parseFlagCode(teamElements[0])

                val team2Name = cleanTextNode(teamElements[1].selectFirst(".match-item-vs-team-name"))
                    .ifEmpty { "TBD" }
                val team2Score = teamElements[1].selectFirst(".match-item-vs-team-score")?.text()?.trim() ?: ""
                val flag2 = parseFlagCode(teamElements[1])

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
                        flag2 = flag2,
                        stage = stage,
                        eta = eta,
                        eventIconUrl = eventIconUrl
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

            // 2. Extract Maps List & Scores (skip "all" overall tab)
            val maps = mutableListOf<MapScore>()
            val gameContainers = doc.select(".vm-stats-game")
            val mapContainers = if (gameContainers.isNotEmpty()) {
                gameContainers.filter {
                    val gid = it.attr("data-game-id")
                    gid.isNotEmpty() && gid != "all"
                }
            } else {
                emptyList()
            }

            if (mapContainers.isNotEmpty()) {
                for (container in mapContainers) {
                    val header = container.selectFirst(".vm-stats-game-header") ?: continue
                    parseMapHeader(header, container)?.let { maps.add(it) }
                }
            } else {
                for (header in doc.select(".vm-stats-game-header")) {
                    parseMapHeader(header, null)?.let { maps.add(it) }
                }
            }

            // 3. Extract Player Stats from the "All Maps" Overview (tab data-game-id="all")
            val overviewSection = doc.selectFirst(".vm-stats-game[data-game-id=all]")
            val playerTables = overviewSection?.select(".wf-table-inset")
                ?: doc.select(".vm-stats-game .wf-table-inset").ifEmpty { doc.select(".wf-table-inset") }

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

    private fun parseMapHeader(header: Element, container: Element?): MapScore? {
        val mapName = cleanTextNode(header.selectFirst(".map span"))
            .ifEmpty { cleanTextNode(header.selectFirst(".map")) }
        if (mapName.isEmpty()) return null

        val teamElements = header.select(".team")
        val scoreElements = if (teamElements.size >= 2) {
            listOfNotNull(
                teamElements[0].selectFirst(".score"),
                teamElements[1].selectFirst(".score")
            )
        } else {
            header.select(".score")
        }
        if (scoreElements.size < 2) return null

        val score1Text = scoreElements[0].text().trim()
        val score2Text = scoreElements[1].text().trim()
        if (mapName.equals("tbd", ignoreCase = true) && score1Text.isEmpty() && score2Text.isEmpty()) {
            return null
        }

        val score1 = score1Text.toIntOrNull() ?: 0
        val score2 = score2Text.toIntOrNull() ?: 0
        val t1Win = scoreElements[0].hasClass("mod-win")
        val t2Win = scoreElements[1].hasClass("mod-win")
        val hasLiveIndicator =
            header.selectFirst(".live-tag") != null ||
                header.hasClass("mod-live") ||
                container?.selectFirst(".live-tag") != null

        val status = when {
            t1Win || t2Win -> "completed"
            score1 > 0 || score2 > 0 || hasLiveIndicator -> "live"
            else -> "upcoming"
        }

        val rawDuration = header.selectFirst(".map-duration")?.text()?.trim() ?: ""
        val duration = if (rawDuration == "-") "" else rawDuration

        return MapScore(
            name = mapName,
            score1 = score1,
            score2 = score2,
            status = status,
            duration = duration
        )
    }

    fun parseMatchDetail(
        html: String,
        matchId: String,
        fallbackTeam1: String = "Team 1",
        fallbackTeam2: String = "Team 2"
    ): MatchDetail? {
        return try {
            val doc = Jsoup.parse(html)

            val t1Link = doc.selectFirst(".match-header-link.mod-1")
            val t1Title = t1Link?.selectFirst(".wf-title-med")
            val team1Name = cleanTextNode(t1Title).ifEmpty { fallbackTeam1 }

            val t2Link = doc.selectFirst(".match-header-link.mod-2")
            val t2Title = t2Link?.selectFirst(".wf-title-med")
            val team2Name = cleanTextNode(t2Title).ifEmpty { fallbackTeam2 }

            val scoreBox = doc.selectFirst(".match-header-vs-score")
            val statusBox = scoreBox?.selectFirst(".match-header-vs-note")
            val statusText = statusBox?.text()?.trim()?.lowercase() ?: "upcoming"
            val status = when {
                statusText.contains("final") || statusText.contains("completed") -> "completed"
                statusText.contains("live") -> "live"
                else -> "upcoming"
            }

            val jsSpoiler = scoreBox?.selectFirst(".js-spoiler")
            var score1 = 0
            var score2 = 0
            if (jsSpoiler != null) {
                val numbers = Regex("\\d+").findAll(jsSpoiler.text()).map { it.value.toInt() }.toList()
                if (numbers.size >= 2) {
                    score1 = numbers[0]
                    score2 = numbers[1]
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
            val playerName = extractPlayerName(nameElement.selectFirst("a"))
            val teamAbbr = nameElement.selectFirst(".ge-text-light")?.text()?.trim() ?: ""

            val agentImg = row.selectFirst(".mod-agents img")
            val srcAttr = agentImg?.attr("src") ?: ""
            var agentName = agentImg?.attr("title")?.takeIf { it.isNotEmpty() }
                ?: agentImg?.attr("alt")?.takeIf { it.isNotEmpty() }
                ?: ""

            if (agentName.isEmpty() && srcAttr.isNotEmpty()) {
                val lastSlash = srcAttr.lastIndexOf('/')
                val lastDot = srcAttr.lastIndexOf('.')
                if (lastSlash != -1 && lastDot > lastSlash) {
                    agentName = srcAttr.substring(lastSlash + 1, lastDot)
                }
            }

            val normalizedAgentSlug = agentName.lowercase().replace("/", "").replace(" ", "")
            val agentIconUrl = normalizeUrl(srcAttr).ifEmpty {
                if (normalizedAgentSlug.isNotEmpty()) {
                    "https://www.vlr.gg/img/vlr/game/agents/$normalizedAgentSlug.png"
                } else {
                    ""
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
                    assists = assists,
                    agentIconUrl = agentIconUrl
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
