package com.scorecheck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ESPN standings and polls, from trimmed copies of real responses. */
class StandingsTest {
    private fun text(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    @Test fun collegeConference() {
        val groups = StandingsParser.parse(text("standings_cfb.json"))
        assertEquals(1, groups.size)
        val big10 = groups.single()
        assertEquals("Big Ten Conference", big10.name)
        assertEquals(18, big10.rows.size)
        val first = big10.rows.first()
        assertEquals("IU", first.abbreviation)
        assertEquals(1, first.position)
        assertEquals("7-2", first.stats["vsconf"])
        assertEquals("10-2", first.stats["total"])
        assertTrue(big10.rows.map { it.position }.zipWithNext().all { (a, b) -> a!! <= b!! })
    }

    @Test fun nflDivisions() {
        val groups = StandingsParser.parse(text("standings_nfl.json"))
        assertEquals(8, groups.size)
        assertEquals("AFC East", groups.first().name)
        assertTrue(groups.all { it.rows.size == 4 })
        val cols = League.NFL.standingsColumns().map { it.label }
        assertEquals(listOf("W-L", "Pct", "Div", "Strk"), cols)
    }

    @Test fun mlsConferences() {
        val groups = StandingsParser.parse(text("standings_mls.json"))
        assertEquals(listOf("Eastern Conference", "Western Conference"), groups.map { it.name })
        assertNotNull(groups.first().rows.first().stats["points"])
    }

    @Test fun polls() {
        val polls = RankingsParser.parse(text("rankings_cfb.json"))
        assertEquals(listOf("Playoff Committee Rankings", "AP Top 25", "AFCA Coaches Poll"), polls.map { it.name })
        val top = polls.first().ranks.first()
        assertEquals(1, top.rank)
        assertEquals("Georgia", top.name)
        assertEquals("10-1", top.record)
    }

    @Test fun standingsUrls() {
        val base = "https://site.api.espn.com/apis/v2/sports"
        assertEquals("$base/football/college-football/standings?group=5", ScoresRepository(League.COLLEGE_FOOTBALL).standingsUrl("5"))
        assertEquals("$base/football/nfl/standings?level=3", ScoresRepository(League.NFL).standingsUrl(null))
        assertEquals("$base/basketball/nba/standings", ScoresRepository(League.NBA).standingsUrl(null))
    }

    @Test fun postseasonNotesAndLocations() {
        val games = ScoreboardParser.parse(text("postseason_cfb.json")).games
        assertTrue(games.count { it.note?.contains("College Football Playoff") == true } >= 5)
        assertTrue(games.all { it.location != null })
    }

    @Test fun divisionRaceFromStandings() {
        val groups = StandingsParser.parse(javaClass.classLoader!!.getResource("standings_nfl.json")!!.readText())
        val race = ScoresRepository.divisionRaceOf(groups)
        // Every division has its leader in the race; nobody more than a game back is.
        groups.filter { it.rows.isNotEmpty() }.forEach { g -> org.junit.Assert.assertTrue(g.name, g.rows.any { it.teamId in race }) }
        groups.flatMap { it.rows }.filter { it.teamId in race }.forEach { r ->
            val gb = r.stats["gamesbehind"]!!.let { if (it.trim() == "-") 0.0 else it.toDouble() }
            org.junit.Assert.assertTrue(gb <= 1.0)
        }
    }

    @Test fun conferenceRaceFromStandings() {
        val groups = StandingsParser.parse(javaClass.classLoader!!.getResource("standings_cfb.json")!!.readText())
        val race = ScoresRepository.conferenceRaceOf(groups, 5)
        // The Big Ten leader is in; anyone in has at most one more conference loss than the leader.
        org.junit.Assert.assertTrue(race.isNotEmpty())
        groups.forEach { g ->
            val losses = g.rows.mapNotNull { r -> r.stats["vsconf"]?.split("-")?.getOrNull(1)?.toIntOrNull()?.let { r.teamId to it } }.toMap()
            val best = losses.values.minOrNull() ?: return@forEach
            losses.filterKeys { it in race }.values.forEach { org.junit.Assert.assertTrue(it <= best + 1) }
        }
        // Too early (leader under the minimum): nobody.
        org.junit.Assert.assertTrue(ScoresRepository.conferenceRaceOf(groups, 99).isEmpty())
    }

    @Test fun playoffPicture() {
        val p = Playoff(mapOf("a" to 4, "b" to 11, "c" to 17, "d" to 23), field = 12)
        org.junit.Assert.assertEquals(Playoff.Status.IN, p.statusOf(4))
        org.junit.Assert.assertEquals(Playoff.Status.BUBBLE, p.statusOf(11))       // 10-16 in a 12-team year
        org.junit.Assert.assertEquals(Playoff.Status.BUBBLE, p.statusOf(16))
        org.junit.Assert.assertNull(p.statusOf(17))
        val p24 = Playoff(emptyMap(), field = Playoff.fieldFor(2027))
        org.junit.Assert.assertEquals(24, p24.field)
        org.junit.Assert.assertEquals(Playoff.Status.IN, p24.statusOf(17))
        org.junit.Assert.assertEquals(Playoff.Status.BUBBLE, p24.statusOf(23))     // 22-25 from 2027
        org.junit.Assert.assertEquals(12, Playoff.fieldFor(2026))
    }
}
