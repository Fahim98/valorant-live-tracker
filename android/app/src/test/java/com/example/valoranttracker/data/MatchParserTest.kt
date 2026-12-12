package com.example.valoranttracker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchParserTest {

    @Test
    fun parseMatches_extractsEventStageFlagsAndDeduplicates() {
        val html = """
            <a class="match-item mod-live" href="/1001/sen-vs-prx">
              <div class="match-item-time">5:00 PM</div>
              <div class="match-item-vs">
                <div class="match-item-vs-team">
                  <div class="match-item-vs-team-name"><span class="flag mod-na"></span> Sentinels</div>
                  <div class="match-item-vs-team-score">1</div>
                </div>
                <div class="match-item-vs-team">
                  <div class="match-item-vs-team-name"><span class="flag mod-ap"></span> Paper Rex</div>
                  <div class="match-item-vs-team-score">1</div>
                </div>
              </div>
              <div class="ml-status">LIVE</div>
              <div class="ml-eta"></div>
              <div class="match-item-icon"><img src="/img/vlr/tmp/vlr.png" /></div>
              <div class="match-item-event">
                <div class="match-item-event-series">Upper Final</div>
                VCT Masters
              </div>
            </a>
            <a class="match-item mod-live" href="/1001/sen-vs-prx"></a>
        """.trimIndent()

        val matches = MatchParser.parseMatches(html)
        assertEquals(1, matches.size)
        val m = matches[0]
        assertEquals("1001", m.id)
        assertEquals("Sentinels", m.team1Name)
        assertEquals("Paper Rex", m.team2Name)
        assertEquals("un", m.flag1)
        assertEquals("un", m.flag2)
        assertEquals("VCT Masters", m.event)
        assertEquals("Upper Final", m.stage)
        assertEquals("https://www.vlr.gg/img/vlr/tmp/vlr.png", m.eventIconUrl)
        assertEquals("live", m.status)
    }

    @Test
    fun parseMatchDetail_handlesColonOrHyphenSpoilers() {
        val html = """
            <div class="match-header-super">
              <a class="match-header-link mod-1"><div class="wf-title-med">Ninetails</div></a>
              <a class="match-header-link mod-2"><div class="wf-title-med">BLITZRAY GC</div></a>
              <div class="match-header-vs-score">
                <div class="js-spoiler"><span>2</span> : <span>0</span></div>
                <div class="match-header-vs-note">final</div>
              </div>
            </div>
        """.trimIndent()

        val detail = MatchParser.parseMatchDetail(html, "999")
        assertNotNull(detail)
        assertEquals("Ninetails", detail?.team1Name)
        assertEquals("BLITZRAY GC", detail?.team2Name)
        assertEquals(2, detail?.score1)
        assertEquals(0, detail?.score2)
        assertEquals("completed", detail?.status)
    }

    @Test
    fun parseMatchDetail_preservesFallbackTeamNamesWhenHeaderMissing() {
        val detail = MatchParser.parseMatchDetail(
            html = "<div>No header</div>",
            matchId = "999",
            fallbackTeam1 = "Sentinels",
            fallbackTeam2 = "Paper Rex"
        )
        assertNotNull(detail)
        assertEquals("Sentinels", detail?.team1Name)
        assertEquals("Paper Rex", detail?.team2Name)
    }

    @Test
    fun parseMatchDetailExpanded_detectsLiveCompletedMapsAndAgentUrl() {
        val html = """
            <div class="match-header-link mod-1"><img src="//owcdn.net/img/t1.png" /></div>
            <div class="match-header-link mod-2"><img src="/img/vlr/tmp/vlr.png" /></div>
            <div class="vm-stats-game" data-game-id="1">
              <div class="vm-stats-game-header">
                <div class="map"><span>Pearl <span class="picked">PICK</span></span></div>
                <div class="map-duration">42:10</div>
                <div class="team"><div class="score mod-win">13</div></div>
                <div class="team"><div class="score">6</div></div>
              </div>
            </div>
            <div class="vm-stats-game" data-game-id="2">
              <div class="vm-stats-game-header">
                <div class="map"><span>Ascent</span></div>
                <div class="map-duration">-</div>
                <div class="team"><div class="score">8</div></div>
                <div class="team"><div class="score">7</div></div>
              </div>
            </div>
            <div class="vm-stats-game" data-game-id="3">
              <div class="vm-stats-game-header">
                <div class="map"><span>TBD</span></div>
                <div class="team"><div class="score"></div></div>
                <div class="team"><div class="score"></div></div>
              </div>
            </div>
            <div class="vm-stats-game" data-game-id="all">
              <table class="wf-table-inset"><tbody>
                <tr>
                  <td class="mod-player"><a><div class="text-of">TenZ</div><div class="ge-text-light">SEN</div></a></td>
                  <td class="mod-agents"><img src="/img/vlr/game/agents/kayo.png" title="KAY/O" /></td>
                  <td class="mod-rating"><span class="stats-sq mod-both">1.25</span></td>
                  <td class="mod-acs"><span class="stats-sq mod-both">240</span></td>
                  <td class="mod-k"><span class="stats-sq mod-both">20</span></td>
                  <td class="mod-d"><span class="stats-sq mod-both">12</span></td>
                  <td class="mod-a"><span class="stats-sq mod-both">7</span></td>
                </tr>
              </tbody></table>
              <table class="wf-table-inset"><tbody>
                <tr>
                  <td class="mod-player"><a><div class="text-of">f0rsakeN</div><div class="ge-text-light">PRX</div></a></td>
                  <td class="mod-agents"><img alt="Jett" /></td>
                  <td class="mod-rating"><span class="stats-sq mod-both">1.10</span></td>
                  <td class="mod-acs"><span class="stats-sq mod-both">210</span></td>
                  <td class="mod-k"><span class="stats-sq mod-both">18</span></td>
                  <td class="mod-d"><span class="stats-sq mod-both">15</span></td>
                  <td class="mod-a"><span class="stats-sq mod-both">4</span></td>
                </tr>
              </tbody></table>
            </div>
        """.trimIndent()

        val expanded = MatchParser.parseMatchDetailExpanded(html, "1001")
        assertNotNull(expanded)
        assertEquals("https://owcdn.net/img/t1.png", expanded?.team1LogoUrl)
        assertEquals("https://www.vlr.gg/img/vlr/tmp/vlr.png", expanded?.team2LogoUrl)
        assertEquals(2, expanded?.maps?.size)

        assertEquals("Pearl", expanded?.maps?.get(0)?.name)
        assertEquals("completed", expanded?.maps?.get(0)?.status)
        assertEquals("42:10", expanded?.maps?.get(0)?.duration)

        assertEquals("Ascent", expanded?.maps?.get(1)?.name)
        assertEquals("live", expanded?.maps?.get(1)?.status)
        assertEquals("", expanded?.maps?.get(1)?.duration)

        assertEquals(1, expanded?.team1Players?.size)
        val p1 = expanded!!.team1Players[0]
        assertEquals("TenZ", p1.name)
        assertEquals("SEN", p1.team)
        assertEquals("https://www.vlr.gg/img/vlr/game/agents/kayo.png", p1.agentIconUrl)

        val p2 = expanded.team2Players[0]
        assertEquals("jett", p2.agent)
        assertTrue(p2.agentIconUrl.endsWith("/agents/jett.png"))
    }
}
