package com.example.engine

import com.example.model.ChampionRushStatus
import com.example.model.ChampionRushSummary
import com.example.model.ChampionRushTimelineEvent
import com.example.model.MatchRecord
import com.example.model.MatchTeamEntry
import com.example.model.PlayerMatchPerformance
import com.example.model.PlayerStats
import com.example.model.Team
import com.example.model.TeamStanding
import com.example.model.Tournament
import com.example.model.TournamentStandingsResult
import kotlin.math.roundToInt

object TournamentEngine {

    fun calculatePlacementPoints(tournament: Tournament, placement: Int): Double {
        if (placement <= 0) return 0.0
        val index = placement - 1
        return tournament.placementPoints.getOrNull(index)?.toDouble() ?: 0.0
    }

    fun calculateKillPoints(tournament: Tournament, kills: Int): Double {
        return kills.coerceAtLeast(0) * tournament.killPointValue
    }

    fun recalculateMatchEntry(
        tournament: Tournament,
        entry: MatchTeamEntry
    ): MatchTeamEntry {
        val placement = entry.placement.toInt().coerceAtLeast(1)
        val kills = if (entry.playerKills.isNotEmpty()) {
            val playerSum = entry.playerKills.sumOf { it.kills.toInt().coerceAtLeast(0) }
            maxOf(entry.teamKills.toInt().coerceAtLeast(0), playerSum)
        } else {
            entry.teamKills.toInt().coerceAtLeast(0)
        }
        val pPts = calculatePlacementPoints(tournament, placement)
        val kPts = calculateKillPoints(tournament, kills)
        val isBooyah = entry.booyah || placement == 1
        return entry.copy(
            teamKills = kills.toLong(),
            placementPoints = pPts,
            killPoints = kPts,
            totalPoints = pPts + kPts,
            booyah = isBooyah
        )
    }

    fun computeStandings(
        tournament: Tournament,
        teams: List<Team>,
        matches: List<MatchRecord>
    ): TournamentStandingsResult {
        val sortedMatches = matches.sortedBy { it.matchNumber }

        // Accumulators per teamId
        val matchesPlayedMap = mutableMapOf<String, Int>()
        val booyahsMap = mutableMapOf<String, Int>()
        val totalKillsMap = mutableMapOf<String, Int>()
        val placementPtsMap = mutableMapOf<String, Double>()
        val killPtsMap = mutableMapOf<String, Double>()
        val totalPtsMap = mutableMapOf<String, Double>()
        val bestPlacementMap = mutableMapOf<String, Int>()
        val recentPointsMap = mutableMapOf<String, Double>()

        // Champion Rush state tracking chronologically
        val statusMap = mutableMapOf<String, ChampionRushStatus>()
        teams.forEach { statusMap[it.id] = ChampionRushStatus.NOT_ELIGIBLE }

        var declaredChampionTeamId: String? = null
        var championDeclaredMatch: Int? = null
        var championByFallback = false
        val timelineEvents = mutableListOf<ChampionRushTimelineEvent>()

        // Player stats accumulators
        data class PlayerAcc(
            val playerId: String,
            var playerName: String,
            val role: String,
            val photoBase64: String?,
            val teamId: String,
            var kills: Int = 0,
            var matchesPlayed: Int = 0,
            var bestKills: Int = 0,
            val history: MutableList<PlayerMatchPerformance> = mutableListOf()
        )
        val playerAccMap = mutableMapOf<String, PlayerAcc>()
        teams.forEach { team ->
            team.players.forEach { p ->
                val key = "${team.id}::${p.playerId.ifBlank { p.name.lowercase() }}"
                playerAccMap[key] = PlayerAcc(
                    playerId = p.playerId.ifBlank { key },
                    playerName = p.name,
                    role = p.role,
                    photoBase64 = p.photoBase64,
                    teamId = team.id
                )
            }
        }

        val teamById = teams.associateBy { it.id }

        for (match in sortedMatches) {
            val matchNum = match.matchNumber.toInt()
            // Before processing this match, any team that reached target previously is now CHAMPION_RUSH_ACTIVE
            // (provided matchNum >= championRushStartMatch) if no champion has been declared yet.
            if (tournament.championRushEnabled && declaredChampionTeamId == null &&
                matchNum >= tournament.championRushStartMatch.toInt()
            ) {
                teams.forEach { team ->
                    if (statusMap[team.id] == ChampionRushStatus.TARGET_REACHED) {
                        statusMap[team.id] = ChampionRushStatus.CHAMPION_RUSH_ACTIVE
                    }
                }
            }

            // Track teams newly reaching target in THIS match
            val booyahWinnersThisMatch = mutableListOf<String>()

            for (rawEntry in match.entries) {
                val entry = recalculateMatchEntry(tournament, rawEntry)
                val tid = entry.teamId
                matchesPlayedMap[tid] = (matchesPlayedMap[tid] ?: 0) + 1
                if (entry.booyah) {
                    booyahsMap[tid] = (booyahsMap[tid] ?: 0) + 1
                    booyahWinnersThisMatch.add(tid)
                }
                totalKillsMap[tid] = (totalKillsMap[tid] ?: 0) + entry.teamKills.toInt()
                placementPtsMap[tid] = (placementPtsMap[tid] ?: 0.0) + entry.placementPoints
                killPtsMap[tid] = (killPtsMap[tid] ?: 0.0) + entry.killPoints
                totalPtsMap[tid] = (totalPtsMap[tid] ?: 0.0) + entry.totalPoints
                val prevBest = bestPlacementMap[tid] ?: Int.MAX_VALUE
                bestPlacementMap[tid] = minOf(prevBest, entry.placement.toInt().coerceAtLeast(1))
                recentPointsMap[tid] = entry.totalPoints

                // Accumulate player stats strictly from recorded entries (never invent missing stats)
                val teamName = teamById[tid]?.name ?: entry.teamName
                for (pk in entry.playerKills) {
                    val pKey = if (pk.playerId.isNotBlank()) {
                        "$tid::${pk.playerId}"
                    } else {
                        val found = playerAccMap.entries.firstOrNull {
                            it.value.teamId == tid && it.value.playerName.equals(pk.playerName, ignoreCase = true)
                        }?.key
                        found ?: "$tid::${pk.playerName.lowercase()}"
                    }
                    val acc = playerAccMap.getOrPut(pKey) {
                        PlayerAcc(
                            playerId = pk.playerId.ifBlank { pKey },
                            playerName = pk.playerName,
                            role = "MAIN",
                            photoBase64 = null,
                            teamId = tid
                        )
                    }
                    val kInt = pk.kills.toInt().coerceAtLeast(0)
                    acc.kills += kInt
                    acc.matchesPlayed += 1
                    if (kInt > acc.bestKills) acc.bestKills = kInt
                    acc.history.add(
                        PlayerMatchPerformance(
                            matchNumber = matchNum,
                            mapName = match.mapName,
                            kills = kInt,
                            teamPlacement = entry.placement.toInt()
                        )
                    )
                }
            }

            if (tournament.championRushEnabled && declaredChampionTeamId == null) {
                val rushStarted = matchNum >= tournament.championRushStartMatch.toInt()

                // Check Booyah winner(s) in this match for Champion Rush win
                for (winnerTid in booyahWinnersThisMatch) {
                    val currentStatus = statusMap[winnerTid] ?: ChampionRushStatus.NOT_ELIGIBLE
                    val ptsAfterMatch = totalPtsMap[winnerTid] ?: 0.0
                    val reachedTargetNow = ptsAfterMatch >= tournament.targetPoints.toDouble()

                    val eligibleNow = when {
                        !rushStarted -> false
                        currentStatus == ChampionRushStatus.CHAMPION_RUSH_ACTIVE -> true
                        tournament.sameMatchBooyahEligible && reachedTargetNow -> true
                        else -> false
                    }

                    if (eligibleNow) {
                        declaredChampionTeamId = winnerTid
                        championDeclaredMatch = matchNum
                        statusMap[winnerTid] = ChampionRushStatus.CHAMPION
                        val winnerName = teamById[winnerTid]?.name ?: winnerTid
                        timelineEvents.add(
                            ChampionRushTimelineEvent(
                                matchNumber = matchNum,
                                teamName = winnerName,
                                message = "$winnerName secured Booyah while Champion Rush Eligible — CROWNED CHAMPION!",
                                isChampionshipWin = true
                            )
                        )
                        break
                    }
                }

                // If still no Champion declared, evaluate teams that crossed targetPoints in this match
                if (declaredChampionTeamId == null) {
                    for (team in teams) {
                        val tid = team.id
                        val pts = totalPtsMap[tid] ?: 0.0
                        val prevStatus = statusMap[tid] ?: ChampionRushStatus.NOT_ELIGIBLE
                        if (pts >= tournament.targetPoints.toDouble() && prevStatus == ChampionRushStatus.NOT_ELIGIBLE) {
                            statusMap[tid] = ChampionRushStatus.TARGET_REACHED
                            timelineEvents.add(
                                ChampionRushTimelineEvent(
                                    matchNumber = matchNum,
                                    teamName = team.name,
                                    message = "${team.name} reached ${formatPoints(pts)}/${tournament.targetPoints} pts — Champion Rush Eligible from next match.",
                                    isChampionshipWin = false
                                )
                            )
                        }
                    }
                }
            }
        }

        // After all played matches, if Champion not yet declared and tournament allows active rush for next match:
        if (tournament.championRushEnabled && declaredChampionTeamId == null) {
            val nextMatch = (sortedMatches.maxOfOrNull { it.matchNumber.toInt() } ?: 0) + 1
            if (nextMatch >= tournament.championRushStartMatch.toInt()) {
                teams.forEach { team ->
                    if (statusMap[team.id] == ChampionRushStatus.TARGET_REACHED) {
                        statusMap[team.id] = ChampionRushStatus.CHAMPION_RUSH_ACTIVE
                    }
                }
            }
        }

        // Build unsorted standings
        val rawStandings = teams.map { team ->
            val tid = team.id
            TeamStanding(
                rank = 0,
                team = team,
                matchesPlayed = matchesPlayedMap[tid] ?: 0,
                booyahs = booyahsMap[tid] ?: 0,
                totalKills = totalKillsMap[tid] ?: 0,
                placementPoints = placementPtsMap[tid] ?: 0.0,
                killPoints = killPtsMap[tid] ?: 0.0,
                totalPoints = totalPtsMap[tid] ?: 0.0,
                bestPlacement = bestPlacementMap[tid] ?: Int.MAX_VALUE,
                recentMatchPoints = recentPointsMap[tid] ?: 0.0,
                championRushStatus = statusMap[tid] ?: ChampionRushStatus.NOT_ELIGIBLE,
                isChampion = tid == declaredChampionTeamId
            )
        }

        // Sort using overall points + configurable tie-breaker order
        val comparator = buildStandingsComparator(tournament.tieBreakerOrder)
        val sortedStandings = rawStandings.sortedWith(comparator).mapIndexed { index, standing ->
            standing.copy(rank = index + 1)
        }

        // Rule 10: Fallback Champion Rule if maxMatches reached (or tournament marked COMPLETED) with no Rush Champion
        val matchesCompleted = sortedMatches.size
        if (declaredChampionTeamId == null && sortedStandings.isNotEmpty() &&
            matchesCompleted > 0 &&
            (matchesCompleted >= tournament.maxMatches.toInt() || tournament.status == "COMPLETED")
        ) {
            val fallbackWinner = when (tournament.fallbackChampionRule) {
                "MOST_BOOYAHS" -> sortedStandings.maxWithOrNull(
                    compareBy<TeamStanding> { it.booyahs }
                        .thenBy { it.totalPoints }
                        .thenBy { it.totalKills }
                )
                "MOST_KILLS" -> sortedStandings.maxWithOrNull(
                    compareBy<TeamStanding> { it.totalKills }
                        .thenBy { it.totalPoints }
                        .thenBy { it.booyahs }
                )
                else -> sortedStandings.firstOrNull()
            }
            if (fallbackWinner != null) {
                declaredChampionTeamId = fallbackWinner.team.id
                championByFallback = true
                timelineEvents.add(
                    ChampionRushTimelineEvent(
                        matchNumber = matchesCompleted,
                        teamName = fallbackWinner.team.name,
                        message = "Max match limit reached — ${fallbackWinner.team.name} declared Champion via fallback (${tournament.fallbackChampionRule.replace('_', ' ')}).",
                        isChampionshipWin = true
                    )
                )
            }
        }

        val finalStandings = sortedStandings.map { s ->
            val isChamp = s.team.id == declaredChampionTeamId
            s.copy(
                isChampion = isChamp,
                championRushStatus = if (isChamp) ChampionRushStatus.CHAMPION else s.championRushStatus
            )
        }

        val championTeam = finalStandings.firstOrNull { it.isChampion }
        val eligibleTeams = finalStandings.filter { it.championRushStatus == ChampionRushStatus.CHAMPION_RUSH_ACTIVE }
        val targetReachedTeams = finalStandings.filter { it.championRushStatus == ChampionRushStatus.TARGET_REACHED }

        val statusHeadline = when {
            championTeam != null && !championByFallback ->
                "CHAMPION CROWNED: ${championTeam.team.name} (Match #${championDeclaredMatch ?: matchesCompleted})"
            championTeam != null && championByFallback ->
                "CHAMPION CROWNED (FALLBACK): ${championTeam.team.name}"
            !tournament.championRushEnabled ->
                "STANDARD POINTS FORMAT (${matchesCompleted}/${tournament.maxMatches} Matches)"
            eligibleTeams.isNotEmpty() ->
                "${eligibleTeams.size} TEAM(S) ON CHAMPION RUSH — NEXT BOOYAH WINS!"
            targetReachedTeams.isNotEmpty() ->
                "${targetReachedTeams.size} TEAM(S) REACHED TARGET — ELIGIBLE NEXT MATCH"
            else ->
                "RACE TO ${tournament.targetPoints} PTS (${matchesCompleted}/${tournament.maxMatches} Matches)"
        }

        val teamRankMap = finalStandings.associate { it.team.id to it.rank }

        // Compute Player Stats & MVP (never invent stats if 0 kills and 0 played)
        val rawPlayers = playerAccMap.values.map { acc ->
            val team = teamById[acc.teamId]
            val avg = if (acc.matchesPlayed > 0) acc.kills.toDouble() / acc.matchesPlayed else 0.0
            PlayerStats(
                playerId = acc.playerId,
                playerName = acc.playerName,
                role = acc.role,
                photoBase64 = acc.photoBase64,
                teamId = acc.teamId,
                teamName = team?.name ?: "Unknown Team",
                teamTag = team?.tag ?: "",
                teamLogoBase64 = team?.logoBase64,
                teamRank = teamRankMap[acc.teamId] ?: 99,
                totalKills = acc.kills,
                matchesPlayed = acc.matchesPlayed,
                averageKillsPerMatch = avg,
                bestMatchKills = acc.bestKills,
                isMvp = false,
                history = acc.history.sortedBy { it.matchNumber }
            )
        }

        val mvpComparator = buildMvpComparator(tournament.mvpTieBreaker)
        val eligibleForMvp = rawPlayers.filter { it.matchesPlayed > 0 && it.totalKills > 0 }
        val mvpCandidate = eligibleForMvp.sortedWith(mvpComparator).firstOrNull()

        val sortedPlayers = rawPlayers.sortedWith(mvpComparator).map { p ->
            p.copy(isMvp = mvpCandidate != null && p.playerId == mvpCandidate.playerId && p.teamId == mvpCandidate.teamId)
        }

        val mvpFinal = sortedPlayers.firstOrNull { it.isMvp }

        val nextMatchNumber = (sortedMatches.maxOfOrNull { it.matchNumber.toInt() } ?: 0) + 1
        val totalKillsTournament = finalStandings.sumOf { it.totalKills }

        return TournamentStandingsResult(
            standings = finalStandings,
            top3 = finalStandings.take(3),
            championRush = ChampionRushSummary(
                enabled = tournament.championRushEnabled,
                targetPoints = tournament.targetPoints,
                maxMatches = tournament.maxMatches,
                startMatch = tournament.championRushStartMatch,
                sameMatchEligible = tournament.sameMatchBooyahEligible,
                fallbackRule = tournament.fallbackChampionRule,
                championTeam = championTeam,
                championDeclaredMatch = championDeclaredMatch,
                championByFallback = championByFallback,
                eligibleTeams = eligibleTeams,
                targetReachedTeams = targetReachedTeams,
                timelineEvents = timelineEvents,
                statusHeadline = statusHeadline
            ),
            playerStats = sortedPlayers,
            mvpPlayer = mvpFinal,
            matchesCompleted = matchesCompleted,
            nextMatchNumber = nextMatchNumber,
            totalKillsTournament = totalKillsTournament
        )
    }

    private fun buildStandingsComparator(tieBreakerOrder: List<String>): Comparator<TeamStanding> {
        return Comparator { a, b ->
            // Primary: Total Points descending
            val ptsCmp = b.totalPoints.compareTo(a.totalPoints)
            if (ptsCmp != 0) return@Comparator ptsCmp

            for (rule in tieBreakerOrder) {
                val cmp = when (rule) {
                    "TOTAL_BOOYAHS" -> b.booyahs.compareTo(a.booyahs)
                    "TOTAL_KILL_POINTS" -> b.killPoints.compareTo(a.killPoints)
                    "TOTAL_KILLS" -> b.totalKills.compareTo(a.totalKills)
                    "BEST_PLACEMENT" -> a.bestPlacement.compareTo(b.bestPlacement)
                    "RECENT_MATCH_POINTS" -> b.recentMatchPoints.compareTo(a.recentMatchPoints)
                    else -> 0
                }
                if (cmp != 0) return@Comparator cmp
            }

            a.team.name.compareTo(b.team.name, ignoreCase = true)
        }
    }

    private fun buildMvpComparator(mvpTieBreaker: String): Comparator<PlayerStats> {
        return Comparator { a, b ->
            val killsCmp = b.totalKills.compareTo(a.totalKills)
            if (killsCmp != 0) return@Comparator killsCmp

            val tieCmp = when (mvpTieBreaker) {
                "MOST_MATCHES" -> b.matchesPlayed.compareTo(a.matchesPlayed)
                "TEAM_RANK" -> a.teamRank.compareTo(b.teamRank)
                else -> b.averageKillsPerMatch.compareTo(a.averageKillsPerMatch)
            }
            if (tieCmp != 0) return@Comparator tieCmp

            val avgCmp = b.averageKillsPerMatch.compareTo(a.averageKillsPerMatch)
            if (avgCmp != 0) return@Comparator avgCmp

            a.playerName.compareTo(b.playerName, ignoreCase = true)
        }
    }

    fun formatPoints(value: Double): String {
        val rounded = (value * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            rounded.toString()
        }
    }
}
