package com.example

import com.example.engine.TournamentEngine
import com.example.model.ChampionRushStatus
import com.example.model.MatchRecord
import com.example.model.MatchTeamEntry
import com.example.model.PlayerKillEntry
import com.example.model.PlayerMember
import com.example.model.Team
import com.example.model.Tournament
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TournamentEngineTest {

    private fun team(id: String, name: String, p1: String, p2: String) = Team(
        id = id,
        name = name,
        tag = name.take(3).uppercase(),
        players = listOf(
            PlayerMember(playerId = "${id}_p1", name = p1, role = "MAIN"),
            PlayerMember(playerId = "${id}_p2", name = p2, role = "MAIN")
        )
    )

    @Test
    fun defaultScoring_calculatesPlacementAndKillPointsCorrectly() {
        val tourney = Tournament(
            id = "t1",
            name = "FF Pro League",
            killPointValue = 1.0,
            placementPoints = Tournament.DEFAULT_PLACEMENT_POINTS
        )
        val entry1 = TournamentEngine.recalculateMatchEntry(
            tourney,
            MatchTeamEntry(teamId = "a", teamName = "Alpha", placement = 1L, teamKills = 10L)
        )
        val entry2 = TournamentEngine.recalculateMatchEntry(
            tourney,
            MatchTeamEntry(teamId = "b", teamName = "Bravo", placement = 2L, teamKills = 6L)
        )
        val entry11 = TournamentEngine.recalculateMatchEntry(
            tourney,
            MatchTeamEntry(teamId = "c", teamName = "Charlie", placement = 11L, teamKills = 4L)
        )

        assertEquals(12.0, entry1.placementPoints, 0.001)
        assertEquals(10.0, entry1.killPoints, 0.001)
        assertEquals(22.0, entry1.totalPoints, 0.001)
        assertTrue(entry1.booyah)

        assertEquals(9.0, entry2.placementPoints, 0.001)
        assertEquals(15.0, entry2.totalPoints, 0.001)
        assertFalse(entry2.booyah)

        assertEquals(0.0, entry11.placementPoints, 0.001)
        assertEquals(4.0, entry11.totalPoints, 0.001)
    }

    @Test
    fun championRush_nextMatchEligibility_crownsLowerRankedTeamWhenItWinsBooyah() {
        // Target = 40 pts. Team A has 45 pts (Rank 1) & Team B has 42 pts (Rank 2) & Team C has 40 pts (Rank 3) after Match 2.
        // In Match 3, Team C wins Booyah while Team A/B score 2nd & 3rd with more kills so Team C stays #3 in total points,
        // yet Team C MUST be crowned Official Champion!
        val tourney = Tournament(
            id = "t_rush",
            name = "Champion Rush Cup",
            championRushEnabled = true,
            targetPoints = 40L,
            maxMatches = 6L,
            championRushStartMatch = 1L,
            sameMatchBooyahEligible = false
        )
        val teamA = team("a", "Apex", "A1", "A2")
        val teamB = team("b", "Blaze", "B1", "B2")
        val teamC = team("c", "Cobra", "C1", "C2")
        val teams = listOf(teamA, teamB, teamC)

        val match1 = MatchRecord(
            id = "m1",
            matchNumber = 1L,
            entries = listOf(
                MatchTeamEntry(teamId = "a", teamName = "Apex", placement = 1L, teamKills = 18L, booyah = true), // 12 + 18 = 30
                MatchTeamEntry(teamId = "b", teamName = "Blaze", placement = 2L, teamKills = 15L), // 9 + 15 = 24
                MatchTeamEntry(teamId = "c", teamName = "Cobra", placement = 3L, teamKills = 12L) // 8 + 12 = 20
            )
        )
        // Match 2: Cobra crosses 40 pts (now 40 pts). If sameMatchBooyahEligible=false, winning Match 2 does NOT win Championship yet!
        val match2 = MatchRecord(
            id = "m2",
            matchNumber = 2L,
            entries = listOf(
                MatchTeamEntry(teamId = "c", teamName = "Cobra", placement = 1L, teamKills = 8L, booyah = true), // 20 + 20 = 40
                MatchTeamEntry(teamId = "a", teamName = "Apex", placement = 2L, teamKills = 16L), // 30 + 25 = 55
                MatchTeamEntry(teamId = "b", teamName = "Blaze", placement = 3L, teamKills = 15L) // 24 + 23 = 47
            )
        )

        val midResult = TournamentEngine.computeStandings(tourney, teams, listOf(match1, match2))
        assertNull("Team reaching target in Match 2 with Booyah should not win same match when sameMatchBooyahEligible=false", midResult.championRush.championTeam)
        assertEquals(3, midResult.championRush.eligibleTeams.size)

        // Match 3: Cobra (ranked #3) gets Booyah with 0 kills (40 + 12 = 52), while Apex & Blaze get 2nd/3rd with high kills
        val match3 = MatchRecord(
            id = "m3",
            matchNumber = 3L,
            entries = listOf(
                MatchTeamEntry(teamId = "c", teamName = "Cobra", placement = 1L, teamKills = 0L, booyah = true), // 40 + 12 = 52
                MatchTeamEntry(teamId = "a", teamName = "Apex", placement = 2L, teamKills = 12L), // 55 + 21 = 76 (#1)
                MatchTeamEntry(teamId = "b", teamName = "Blaze", placement = 3L, teamKills = 10L) // 47 + 18 = 65 (#2)
            )
        )

        val finalResult = TournamentEngine.computeStandings(tourney, teams, listOf(match1, match2, match3))
        val champ = finalResult.championRush.championTeam
        assertNotNull(champ)
        assertEquals("c", champ!!.team.id)
        assertEquals(3, champ.rank)
        assertEquals(ChampionRushStatus.CHAMPION, finalResult.standings.first { it.team.id == "c" }.championRushStatus)
        assertFalse(finalResult.championRush.championByFallback)
    }

    @Test
    fun sameMatchBooyahToggle_allowsWinningSameMatchWhenTargetReached() {
        val tourney = Tournament(
            id = "t_same",
            name = "Instant Rush",
            championRushEnabled = true,
            targetPoints = 20L,
            sameMatchBooyahEligible = true
        )
        val teamA = team("a", "Nova", "N1", "N2")
        val match1 = MatchRecord(
            id = "m1",
            matchNumber = 1L,
            entries = listOf(
                MatchTeamEntry(teamId = "a", teamName = "Nova", placement = 1L, teamKills = 10L, booyah = true) // 22 >= 20
            )
        )
        val res = TournamentEngine.computeStandings(tourney, listOf(teamA), listOf(match1))
        assertEquals("a", res.championRush.championTeam?.team?.id)
    }

    @Test
    fun fallbackChampion_andMvpTieBreakers_workAccurately() {
        val tourney = Tournament(
            id = "t_tie",
            name = "Tiebreaker Open",
            championRushEnabled = true,
            targetPoints = 200L,
            maxMatches = 2L,
            fallbackChampionRule = "MOST_BOOYAHS",
            tieBreakerOrder = listOf("TOTAL_BOOYAHS", "TOTAL_KILL_POINTS", "BEST_PLACEMENT"),
            mvpTieBreaker = "HIGHEST_AVG_KILLS"
        )
        val teamA = team("a", "Titans", "T1", "T2")
        val teamB = team("b", "Reapers", "R1", "R2")

        // Both teams finish with exact same points (20 each), but Titans have 1 Booyah while Reapers have 0
        val m1 = MatchRecord(
            id = "m1",
            matchNumber = 1L,
            entries = listOf(
                MatchTeamEntry(
                    teamId = "a", teamName = "Titans", placement = 1L, teamKills = 3L, booyah = true,
                    playerKills = listOf(PlayerKillEntry("a_p1", "T1", 3L))
                ), // 15 pts
                MatchTeamEntry(
                    teamId = "b", teamName = "Reapers", placement = 2L, teamKills = 6L,
                    playerKills = listOf(PlayerKillEntry("b_p1", "R1", 6L))
                ) // 15 pts
            )
        )
        val m2 = MatchRecord(
            id = "m2",
            matchNumber = 2L,
            entries = listOf(
                MatchTeamEntry(teamId = "a", teamName = "Titans", placement = 6L, teamKills = 0L), // +5 = 20 pts
                MatchTeamEntry(
                    teamId = "b", teamName = "Reapers", placement = 6L, teamKills = 0L,
                    playerKills = listOf(PlayerKillEntry("b_p1", "R1", 0L))
                ) // +5 = 20 pts
            )
        )

        val res = TournamentEngine.computeStandings(tourney, listOf(teamA, teamB), listOf(m1, m2))
        assertEquals("a", res.standings.first().team.id)
        assertTrue(res.championRush.championByFallback)
        assertEquals("a", res.championRush.championTeam?.team?.id)
        assertEquals("R1", res.mvpPlayer?.playerName)
        assertEquals(6, res.mvpPlayer?.totalKills)
    }
}
