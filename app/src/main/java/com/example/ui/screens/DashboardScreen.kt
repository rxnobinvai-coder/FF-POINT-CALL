package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.TournamentEngine
import com.example.model.Team
import com.example.model.Tournament
import com.example.model.TournamentStandingsResult
import com.example.ui.components.ChampionRushStatusPill
import com.example.ui.components.EmptyEsportsState
import com.example.ui.components.EsportsKpiCard
import com.example.ui.components.GoldenCrownBadge
import com.example.ui.components.LogoAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.components.TournamentProgressBar
import com.example.ui.components.TournamentSelectorBar
import com.example.ui.theme.BronzeMedal
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverMedal
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

enum class QuickActionTarget {
    CREATE_TOURNAMENT,
    MANAGE_TEAMS,
    UPLOAD_SCREENSHOT,
    MANUAL_ENTRY,
    POINT_TABLE,
    CHAMPION_RUSH,
    MATCH_HISTORY,
    BANNER_GENERATOR,
    DOWNLOAD_CENTER
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    tournaments: List<Tournament>,
    activeTournament: Tournament?,
    teams: List<Team>,
    standingsResult: TournamentStandingsResult?,
    onSelectTournament: (Tournament) -> Unit,
    onQuickAction: (QuickActionTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalTournaments = tournaments.size
    val activeCount = tournaments.count { it.status == "ACTIVE" }
    val completedCount = tournaments.count { it.status == "COMPLETED" }
    val matchesDone = standingsResult?.matchesCompleted ?: 0
    val currentMatchNo = if (activeTournament != null) {
        (standingsResult?.nextMatchNumber ?: 1).coerceAtMost(activeTournament.maxMatches.toInt())
    } else 0

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hero Esports Arena Banner
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CarbonCard),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_esports),
                        contentDescription = "Free Fire Esports Arena",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        ObsidianBg.copy(alpha = 0.35f),
                                        ObsidianBg.copy(alpha = 0.85f),
                                        ObsidianBg.copy(alpha = 0.96f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = GoldPrimary.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = "LIVE ESPORTS COMMAND",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldBright,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            if (standingsResult?.championRush?.championTeam != null) {
                                GoldenCrownBadge("CROWNED")
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "FF POINT CALL",
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "THE ULTIMATE ESPORTS TOURNAMENT MANAGEMENT SYSTEM",
                            style = MaterialTheme.typography.labelMedium,
                            color = GoldPrimary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        if (activeTournament != null) {
                            TournamentProgressBar(
                                current = matchesDone,
                                target = activeTournament.maxMatches.toInt(),
                                label = "TOURNAMENT PROGRESS (${activeTournament.name})",
                                accent = NeonCyan
                            )
                        }
                    }
                }
            }
        }

        // 2. Active Tournament Switcher
        item {
            TournamentSelectorBar(
                tournaments = tournaments,
                activeTournament = activeTournament,
                onSelect = onSelectTournament,
                onManageClick = { onQuickAction(QuickActionTarget.CREATE_TOURNAMENT) }
            )
        }

        // 3. Global & Tournament KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EsportsKpiCard(
                        title = "Total Tourneys",
                        value = totalTournaments.toString(),
                        icon = Icons.Filled.EmojiEvents,
                        accent = GoldPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    EsportsKpiCard(
                        title = "Active",
                        value = activeCount.toString(),
                        icon = Icons.Filled.Bolt,
                        accent = NeonEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    EsportsKpiCard(
                        title = "Completed",
                        value = completedCount.toString(),
                        icon = Icons.Filled.CheckCircle,
                        accent = NeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EsportsKpiCard(
                        title = "Reg. Teams",
                        value = teams.size.toString(),
                        icon = Icons.Filled.Groups,
                        accent = GoldBright,
                        modifier = Modifier.weight(1f)
                    )
                    EsportsKpiCard(
                        title = "Total Matches",
                        value = matchesDone.toString(),
                        icon = Icons.Filled.SportsEsports,
                        accent = NeonAmber,
                        modifier = Modifier.weight(1f)
                    )
                    EsportsKpiCard(
                        title = "Current Match",
                        value = if (activeTournament != null) "#$currentMatchNo" else "-",
                        icon = Icons.Filled.Leaderboard,
                        accent = NeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Quick Navigation Grid (All 9 requested buttons)
        item {
            SectionHeader(
                title = "Quick Command Center",
                subtitle = "Jump straight into any tournament workflow"
            )
            Spacer(modifier = Modifier.height(10.dp))
            val quickButtons = listOf(
                Triple("Create Tournament", Icons.Filled.AddCircle, QuickActionTarget.CREATE_TOURNAMENT),
                Triple("Manage Teams", Icons.Filled.Groups, QuickActionTarget.MANAGE_TEAMS),
                Triple("Upload Screenshot", Icons.Filled.AutoAwesome, QuickActionTarget.UPLOAD_SCREENSHOT),
                Triple("Manual Entry", Icons.Filled.EditNote, QuickActionTarget.MANUAL_ENTRY),
                Triple("Point Table", Icons.Filled.Leaderboard, QuickActionTarget.POINT_TABLE),
                Triple("Champion Rush", Icons.Filled.Bolt, QuickActionTarget.CHAMPION_RUSH),
                Triple("Match History", Icons.Filled.History, QuickActionTarget.MATCH_HISTORY),
                Triple("Banner Studio", Icons.Filled.Brush, QuickActionTarget.BANNER_GENERATOR),
                Triple("Download Center", Icons.Filled.Download, QuickActionTarget.DOWNLOAD_CENTER)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 3,
                modifier = Modifier.fillMaxWidth()
            ) {
                quickButtons.forEach { (label, icon, target) ->
                    QuickActionButton(
                        label = label,
                        icon = icon,
                        onClick = { onQuickAction(target) },
                        modifier = Modifier
                            .weight(1f, fill = true)
                            .testTag("quick_${target.name.lowercase()}")
                    )
                }
            }
        }

        if (activeTournament == null) {
            item {
                EmptyEsportsState(
                    icon = Icons.Filled.EmojiEvents,
                    title = "Create Your First Tournament",
                    message = "Launch an isolated Free Fire tournament with custom scoring, AI screenshot OCR, Champion Rush rules, and instant winner banners.",
                    actionLabel = "CREATE TOURNAMENT",
                    onAction = { onQuickAction(QuickActionTarget.CREATE_TOURNAMENT) }
                )
            }
        } else if (standingsResult != null) {
            // 5. Champion Rush Live Status & Declared Champion Card
            item {
                val rush = standingsResult.championRush
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CarbonCard),
                    border = BorderStroke(
                        1.5.dp,
                        if (rush.championTeam != null) GoldBright else NeonEmerald.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "CHAMPION RUSH ENGINE",
                                style = MaterialTheme.typography.titleLarge,
                                color = GoldBright
                            )
                            Surface(
                                color = if (rush.enabled) NeonEmerald.copy(alpha = 0.18f) else CarbonElevated,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (rush.enabled) "TARGET ${rush.targetPoints} PTS" else "STANDARD MODE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (rush.enabled) NeonEmerald else TextMuted,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = rush.statusHeadline,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )

                        if (rush.championTeam != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                color = GoldPrimary.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, GoldBright)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LogoAvatar(
                                        base64 = rush.championTeam.team.logoBase64,
                                        fallbackText = rush.championTeam.team.name,
                                        size = 48.dp,
                                        borderColor = GoldBright
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "👑 ${rush.championTeam.team.name}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = GoldBright
                                        )
                                        Text(
                                            text = "Rank #${rush.championTeam.rank} • ${TournamentEngine.formatPoints(rush.championTeam.totalPoints)} pts • ${rush.championTeam.booyahs} Booyahs",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary
                                        )
                                    }
                                    Button(
                                        onClick = { onQuickAction(QuickActionTarget.BANNER_GENERATOR) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = GoldPrimary,
                                            contentColor = ObsidianBg
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("BANNER", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        } else if (rush.eligibleTeams.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Eligible Now (Booyah Wins): ${rush.eligibleTeams.joinToString(", ") { it.team.name }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonEmerald
                            )
                        }
                    }
                }
            }

            // 6. Top 3 Teams Podium + Tournament MVP
            item {
                SectionHeader(
                    title = "Top 3 Teams & MVP",
                    subtitle = "Live rankings & elimination leader"
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (standingsResult.top3.isEmpty()) {
                    EmptyEsportsState(
                        icon = Icons.Filled.Groups,
                        title = "No Teams Registered",
                        message = "Add teams to ${activeTournament.name} to generate the Top 3 podium and leaderboard.",
                        actionLabel = "ADD TEAMS",
                        onAction = { onQuickAction(QuickActionTarget.MANAGE_TEAMS) }
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val medalColors = listOf(GoldBright, SilverMedal, BronzeMedal)
                        standingsResult.top3.forEachIndexed { idx, standing ->
                            val medal = medalColors.getOrElse(idx) { GoldPrimary }
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = CarbonCard),
                                border = BorderStroke(1.dp, medal.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = medal.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "#${standing.rank}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = medal,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    LogoAvatar(
                                        base64 = standing.team.logoBase64,
                                        fallbackText = standing.team.name,
                                        size = 42.dp,
                                        borderColor = medal
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = (if (standing.isChampion) "👑 " else "") + standing.team.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${standing.booyahs} Booyahs • ${standing.totalKills} Kills • ${standing.matchesPlayed} Matches",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                    Text(
                                        text = "${TournamentEngine.formatPoints(standing.totalPoints)} pts",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = medal
                                    )
                                }
                            }
                        }
                    }
                }

                // Tournament MVP Card
                Spacer(modifier = Modifier.height(12.dp))
                val mvp = standingsResult.mvpPlayer
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CarbonElevated),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LogoAvatar(
                            base64 = mvp?.photoBase64 ?: mvp?.teamLogoBase64,
                            fallbackText = mvp?.playerName ?: "MVP",
                            size = 50.dp,
                            borderColor = NeonCyan
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.MilitaryTech,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "TOURNAMENT MVP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan
                                )
                            }
                            Text(
                                text = mvp?.playerName ?: "Pending Player Kills",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = if (mvp != null) {
                                    "${mvp.teamName} • ${mvp.totalKills} Kills (${String.format(Locale.US, "%.2f", mvp.averageKillsPerMatch)} avg)"
                                } else {
                                    "Enter player eliminations in OCR or Manual Entry to crown MVP"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // 7. Current Leaderboard Snapshot
            if (standingsResult.standings.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Current Leaderboard",
                        subtitle = "Tap Point Table for all 11 columns & tie-breakers",
                        trailing = {
                            Surface(
                                color = GoldPrimary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.clickable { onQuickAction(QuickActionTarget.POINT_TABLE) }
                            ) {
                                Text(
                                    text = "FULL TABLE",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GoldBright,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CarbonCard),
                        border = BorderStroke(1.dp, CarbonBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            standingsResult.standings.take(6).forEachIndexed { idx, s ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "#${s.rank}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (s.rank <= 3) GoldBright else TextSecondary,
                                        modifier = Modifier.width(34.dp)
                                    )
                                    LogoAvatar(
                                        base64 = s.team.logoBase64,
                                        fallbackText = s.team.name,
                                        size = 32.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = (if (s.isChampion) "👑 " else "") + s.team.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${s.booyahs} Booyah • ${s.totalKills} Kills",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted
                                        )
                                    }
                                    ChampionRushStatusPill(s.championRushStatus)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = TournamentEngine.formatPoints(s.totalPoints),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = GoldBright
                                    )
                                }
                                if (idx < minOf(5, standingsResult.standings.lastIndex)) {
                                    HorizontalDivider(color = CarbonBorder.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CarbonCard,
        border = BorderStroke(1.dp, CarbonBorder),
        modifier = modifier
            .height(78.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = GoldPrimary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
