package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class Tournament(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val tagline: String = "",
    val status: String = "ACTIVE", // ACTIVE, COMPLETED, ARCHIVED
    val logoBase64: String? = null,
    val maxTeams: Long = 12L,
    val maxMatches: Long = 6L,
    val killPointValue: Double = 1.0,
    val placementPoints: List<Long> = DEFAULT_PLACEMENT_POINTS,
    val tieBreakerOrder: List<String> = DEFAULT_TIE_BREAKERS,
    val championRushEnabled: Boolean = true,
    val targetPoints: Long = 80L,
    val championRushStartMatch: Long = 1L,
    val sameMatchBooyahEligible: Boolean = false,
    val fallbackChampionRule: String = "HIGHEST_POINTS", // HIGHEST_POINTS, MOST_BOOYAHS, MOST_KILLS
    val mvpTieBreaker: String = "HIGHEST_AVG_KILLS", // HIGHEST_AVG_KILLS, MOST_MATCHES, TEAM_RANK
    val championTeamId: String? = null,
    val championLocked: Boolean = false,
    val bannerTheme: String = "OBSIDIAN_GOLD", // OBSIDIAN_GOLD, CYBER_NEON, ROYAL_EMBER, CRIMSON_ELITE
    val bannerFontStyle: String = "ESPORTS_BOLD", // ESPORTS_BOLD, CYBER_TECH, CLASSIC_PRO
    val bannerTextAlignment: String = "CENTER", // LEFT, CENTER, RIGHT
    val bannerLogoPosition: String = "TOP_LEFT", // TOP_LEFT, TOP_CENTER, TOP_RIGHT
    val bannerAccentHex: String = "#F5B82E",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        val DEFAULT_PLACEMENT_POINTS = listOf(12L, 9L, 8L, 7L, 6L, 5L, 4L, 3L, 2L, 1L, 0L, 0L)
        val DEFAULT_TIE_BREAKERS = listOf(
            "TOTAL_BOOYAHS",
            "TOTAL_KILL_POINTS",
            "BEST_PLACEMENT",
            "RECENT_MATCH_POINTS"
        )
    }
}

@Keep
@IgnoreExtraProperties
data class PlayerMember(
    val playerId: String = "",
    val name: String = "",
    val role: String = "MAIN", // MAIN or SUB
    val photoBase64: String? = null
)

@Keep
@IgnoreExtraProperties
data class Team(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tournamentId: String = "",
    val name: String = "",
    val tag: String = "",
    val logoBase64: String? = null,
    val players: List<PlayerMember> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayerKillEntry(
    val playerId: String = "",
    val playerName: String = "",
    val kills: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class MatchTeamEntry(
    val teamId: String = "",
    val teamName: String = "",
    val placement: Long = 1L,
    val teamKills: Long = 0L,
    val placementPoints: Double = 0.0,
    val killPoints: Double = 0.0,
    val totalPoints: Double = 0.0,
    val booyah: Boolean = false,
    val playerKills: List<PlayerKillEntry> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class MatchRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tournamentId: String = "",
    val matchNumber: Long = 1L,
    val mapName: String = "Bermuda",
    val sourceType: String = "MANUAL", // MANUAL, AI_OCR, HYBRID
    val screenshotCount: Long = 0L,
    val booyahTeamId: String? = null,
    val booyahTeamName: String = "",
    val entries: List<MatchTeamEntry> = emptyList(),
    val championRushEvents: List<String> = emptyList(),
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tournamentId: String = "",
    val action: String = "",
    val summary: String = "",
    val matchNumber: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

// --- COMPUTED ENGINE MODELS ---

enum class ChampionRushStatus(val label: String) {
    NOT_ELIGIBLE("NOT ELIGIBLE"),
    TARGET_REACHED("TARGET REACHED"),
    CHAMPION_RUSH_ACTIVE("CHAMPION RUSH ACTIVE"),
    CHAMPION("CHAMPION")
}

data class TeamStanding(
    val rank: Int,
    val team: Team,
    val matchesPlayed: Int,
    val booyahs: Int,
    val totalKills: Int,
    val placementPoints: Double,
    val killPoints: Double,
    val totalPoints: Double,
    val bestPlacement: Int,
    val recentMatchPoints: Double,
    val championRushStatus: ChampionRushStatus,
    val isChampion: Boolean
)

data class PlayerMatchPerformance(
    val matchNumber: Int,
    val mapName: String,
    val kills: Int,
    val teamPlacement: Int
)

data class PlayerStats(
    val playerId: String,
    val playerName: String,
    val role: String,
    val photoBase64: String?,
    val teamId: String,
    val teamName: String,
    val teamTag: String,
    val teamLogoBase64: String?,
    val teamRank: Int,
    val totalKills: Int,
    val matchesPlayed: Int,
    val averageKillsPerMatch: Double,
    val bestMatchKills: Int,
    val isMvp: Boolean,
    val history: List<PlayerMatchPerformance>
)

data class ChampionRushTimelineEvent(
    val matchNumber: Int,
    val teamName: String,
    val message: String,
    val isChampionshipWin: Boolean
)

data class ChampionRushSummary(
    val enabled: Boolean,
    val targetPoints: Long,
    val maxMatches: Long,
    val startMatch: Long,
    val sameMatchEligible: Boolean,
    val fallbackRule: String,
    val championTeam: TeamStanding?,
    val championDeclaredMatch: Int?,
    val championByFallback: Boolean,
    val eligibleTeams: List<TeamStanding>,
    val targetReachedTeams: List<TeamStanding>,
    val timelineEvents: List<ChampionRushTimelineEvent>,
    val statusHeadline: String
)

data class TournamentStandingsResult(
    val standings: List<TeamStanding>,
    val top3: List<TeamStanding>,
    val championRush: ChampionRushSummary,
    val playerStats: List<PlayerStats>,
    val mvpPlayer: PlayerStats?,
    val matchesCompleted: Int,
    val nextMatchNumber: Int,
    val totalKillsTournament: Int
)

// --- AI OCR DRAFT MODELS (UNCONFIRMED UNTIL ADMIN SAVES) ---

data class OcrPlayerDraft(
    val detectedName: String,
    val matchedPlayerId: String?,
    val matchedPlayerName: String,
    val kills: Int,
    val uncertain: Boolean
)

data class OcrTeamDraft(
    val detectedTeamName: String,
    val matchedTeamId: String?,
    val matchedTeamName: String,
    val placement: Int,
    val totalKills: Int,
    val booyah: Boolean,
    val uncertain: Boolean,
    val uncertaintyReason: String,
    val players: List<OcrPlayerDraft>
)

data class OcrMatchDraft(
    val matchNumber: Int,
    val mapName: String,
    val screenshotCount: Int,
    val teams: List<OcrTeamDraft>,
    val warnings: List<String>
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
