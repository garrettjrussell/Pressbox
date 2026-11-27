package com.scorecheck.app.ui

import com.scorecheck.app.data.Conference
import com.scorecheck.app.data.ScoreboardParser
import org.junit.Assert.assertEquals
import org.junit.Test

class FiltersTest {
    private val games = ScoreboardParser.parse(javaClass.classLoader!!.getResource("scoreboard.json")!!.readText()).games
    private val fbs = Conference("80", "All FBS")

    @Test fun favoritesOnlyKeepsGamesWithAStarredTeam() {
        val shown = Filters(fbs, favoritesOnly = true).apply(games, setOf("2"))
        assertEquals(listOf("402"), shown.map { it.id })
    }

    @Test fun favoritesOnlyWithNoFavoritesShowsNothing() {
        assertEquals(0, Filters(fbs, favoritesOnly = true).apply(games, emptySet()).size)
    }

    @Test fun favoritesAndTop25Combine() {
        // Team 2 isn't ranked, so favorites + Top 25 together hide its game.
        assertEquals(0, Filters(fbs, topTwentyFiveOnly = true, favoritesOnly = true).apply(games, setOf("2")).size)
        assertEquals(listOf("401"), Filters(fbs, topTwentyFiveOnly = true, favoritesOnly = true).apply(games, setOf("130")).map { it.id })
    }

    @Test fun favoritesIgnoredWhenFilterOff() {
        assertEquals(games.size, Filters(fbs).apply(games, setOf("2")).size)
    }
}
