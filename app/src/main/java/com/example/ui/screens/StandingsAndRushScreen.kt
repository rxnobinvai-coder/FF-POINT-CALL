package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.TournamentEngine
import com.example.model.ChampionRushStatus
import com.example.model.Tournament
import com.example.model.TournamentStandingsResult
import com.example.ui.components.ChampionRushStatusPill
import com.example.ui.components.EmptyEsportsState
import com.example.ui.components.GoldenCrownBadge
import com.example.ui.components.LogoAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.components.TournamentProgressBar
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class StandingsSubTab(val label: String) {
    POINT_TABLE("POINT TABLE"),
    CHAMPION_RUSH("CHAMPION RUSH"),
    SCORING_RULES("SCORING RULES")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StandingsAndRushScreen(
    activeTournament: Tournament?,
    standingsResult: TournamentStandingsResult?,
    initialSubTab: StandingsSubTab = StandingsSubTab.POINT_TABLE,
    onUpdateTournament: (Tournament) -> Unit,
    onOpenPointTableBanner: () -> Unit,
    onOpenChampionBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab.ordinal) }

    if (activeTournament == null || standingsResult == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            EmptyEsportsState(
                icon = Icons.Filled.Leaderboard,
                title = "No Active Tournament",
                message = "Create or select a tournament first to view the live Point Table, Champion Rush engine, and scoring rulebook."
            )
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        SecondaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = CarbonCard,
            contentColor = GoldBright
        ) {
            StandingsSubTab.entries.forEachIndexed { idx, tab ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(tab.label, style = MaterialTheme.typography.labelLarge) }
                )
            }
        }

        when (StandingsSubTab.entries[selectedTab]) {
            StandingsSubTab.POINT_TABLE -> PointTableSection(
                tournament = activeTournament,
                result = standingsResult,
                onOpenBanner = onOpenPointTableBanner
            )
            StandingsSubTab.CHAMPION_RUSH -> ChampionRushSection(
                tournament = activeTournament,
                result = standingsResult,
                onUpdateTournament = onUpdateTournament,
                onOpenChampionBanner = onOpenChampionBanner
            )
            StandingsSubTab.SCORING_RULES -> ScoringRulesSection(
                tournament = activeTournament,
                onUpdateTournament = onUpdateTournament
            )
        }
    }
}

@Composable
private fun PointTableSection(
    tournament: Tournament,
    result: TournamentStandingsResult,
    onOpenBanner: () -> Unit
) {
    val hScroll = rememberScrollState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Live Point Table",
                subtitle = "${tournament.name} • Scroll horizontally for all 11 columns",
                trailing = {
                    Button(
                        onClick = onOpenBanner,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianBg)
                    ) {
                        Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("POSTER", style = MaterialTheme.typography.labelMedium)
                    }
                }
            )
        }

        if (result.standings.isEmpty()) {
            item {
                EmptyEsportsState(
                    icon = Icons.Filled.Leaderboard,
                    title = "No Teams Registered",
                    message = "Add teams in Squads to generate the live 11-column point table."
                )
            }
        } else {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CarbonCard),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(hScroll)
                            .padding(12.dp)
                    ) {
                        // Table Header (All 11 columns!)
                        Surface(
                            color = GoldPrimary,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TableHeaderCell("RANK", 56.dp)
                                TableHeaderCell("LOGO", 52.dp)
                                TableHeaderCell("TEAM NAME", 160.dp)
                                TableHeaderCell("PLAYERS", 210.dp)
                                TableHeaderCell("PLAYED", 68.dp)
                                TableHeaderCell("BOOYAH", 72.dp)
                                TableHeaderCell("KILLS", 64.dp)
                                TableHeaderCell("PLACE PTS", 86.dp)
                                TableHeaderCell("KILL PTS", 78.dp)
                                TableHeaderCell("TOTAL", 78.dp)
                                TableHeaderCell("CHAMPION RUSH", 170.dp)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        result.standings.forEach { s ->
                            val rowBg = when {
                                s.isChampion -> GoldPrimary.copy(alpha = 0.16f)
                                s.rank <= 3 -> CarbonElevated
                                else -> CarbonCard
                            }
                            Surface(
                                color = rowBg,
                                shape = RoundedCornerShape(10.dp),
                                border = if (s.isChampion) BorderStroke(1.dp, GoldBright) else null,
                                modifier = Modifier.padding(vertical = 3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "#${s.rank}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (s.rank <= 3) GoldBright else TextPrimary,
                                        modifier = Modifier.width(56.dp)
                                    )
                                    Box(modifier = Modifier.width(52.dp)) {
                                        LogoAvatar(
                                            base64 = s.team.logoBase64,
                                            fallbackText = s.team.tag.ifBlank { s.team.name },
                                            size = 34.dp,
                                            borderColor = if (s.isChampion) GoldBright else GoldPrimary
                                        )
                                    }
                                    Text(
                                        text = (if (s.isChampion) "👑 " else "") + s.team.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (s.isChampion) GoldBright else TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(160.dp)
                                    )
                                    Text(
                                        text = s.team.players.filter { it.name.isNotBlank() }.joinToString(", ") { it.name }.ifBlank { "—" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(210.dp)
                                    )
                                    TableValueCell(s.matchesPlayed.toString(), 68.dp)
                                    TableValueCell(s.booyahs.toString(), 72.dp, color = NeonEmerald)
                                    TableValueCell(s.totalKills.toString(), 64.dp)
                                    TableValueCell(TournamentEngine.formatPoints(s.placementPoints), 86.dp)
                                    TableValueCell(TournamentEngine.formatPoints(s.killPoints), 78.dp)
                                    TableValueCell(
                                        TournamentEngine.formatPoints(s.totalPoints),
                                        78.dp,
                                        color = GoldBright,
                                        bold = true
                                    )
                                    Box(modifier = Modifier.width(170.dp)) {
                                        ChampionRushStatusPill(s.championRushStatus)
                                    }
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
private fun TableHeaderCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = ObsidianBg,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.width(width)
    )
}

@Composable
private fun TableValueCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    color: androidx.compose.ui.graphics.Color = TextPrimary,
    bold: Boolean = false
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium),
        color = color,
        modifier = Modifier.width(width)
    )
}

@Composable
private fun ChampionRushSection(
    tournament: Tournament,
    result: TournamentStandingsResult,
    onUpdateTournament: (Tournament) -> Unit,
    onOpenChampionBanner: () -> Unit
) {
    val rush = result.championRush
    var enabled by remember(tournament.id, tournament.championRushEnabled) { mutableStateOf(tournament.championRushEnabled) }
    var targetPts by remember(tournament.id, tournament.targetPoints) { mutableStateOf(tournament.targetPoints.toString()) }
    var maxMatches by remember(tournament.id, tournament.maxMatches) { mutableStateOf(tournament.maxMatches.toString()) }
    var startMatch by remember(tournament.id, tournament.championRushStartMatch) { mutableStateOf(tournament.championRushStartMatch.toString()) }
    var sameMatchEligible by remember(tournament.id, tournament.sameMatchBooyahEligible) { mutableStateOf(tournament.sameMatchBooyahEligible) }
    var fallbackRule by remember(tournament.id, tournament.fallbackChampionRule) { mutableStateOf(tournament.fallbackChampionRule) }
    var fallbackDropdown by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live Champion Announcement
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CarbonElevated),
                border = BorderStroke(1.5.dp, if (rush.championTeam != null) GoldBright else NeonEmerald),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = GoldBright)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CHAMPION RUSH LIVE STATUS", style = MaterialTheme.typography.titleLarge, color = GoldBright)
                    }
                    Text(rush.statusHeadline, style = MaterialTheme.typography.bodyLarge, color = TextPrimary, fontWeight = FontWeight.SemiBold)

                    if (rush.championTeam != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GoldenCrownBadge("OFFICIAL CHAMPION")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${rush.championTeam.team.name} (Rank #${rush.championTeam.rank})",
                                style = MaterialTheme.typography.titleMedium,
                                color = GoldBright
                            )
                        }
                        Button(
                            onClick = onOpenChampionBanner,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianBg)
                        ) {
                            Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("VIEW CHAMPION ANNOUNCEMENT BANNER")
                        }
                    }
                }
            }
        }

        // 2. Target Progress Bars for All Teams
        item {
            SectionHeader(
                title = "Target Points Progress (${rush.targetPoints} pts)",
                subtitle = "Teams reaching target become Eligible from the next match (unless Same-Match enabled)"
            )
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CarbonCard),
                border = BorderStroke(1.dp, CarbonBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (result.standings.isEmpty()) {
                        Text("Register teams to track Champion Rush progress.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    } else {
                        result.standings.forEach { s ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = (if (s.isChampion) "👑 " else "") + s.team.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary
                                    )
                                    ChampionRushStatusPill(s.championRushStatus)
                                }
                                TournamentProgressBar(
                                    current = s.totalPoints.toInt(),
                                    target = rush.targetPoints.toInt(),
                                    label = "Rank #${s.rank} • ${s.booyahs} Booyah",
                                    accent = when (s.championRushStatus) {
                                        ChampionRushStatus.CHAMPION -> GoldBright
                                        ChampionRushStatus.CHAMPION_RUSH_ACTIVE -> NeonEmerald
                                        ChampionRushStatus.TARGET_REACHED -> NeonCyan
                                        ChampionRushStatus.NOT_ELIGIBLE -> GoldPrimary
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Champion Rush Match History Events
        item {
            SectionHeader(title = "Champion Rush Match Timeline")
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CarbonCard),
                border = BorderStroke(1.dp, CarbonBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (rush.timelineEvents.isEmpty()) {
                        Text("No Champion Rush milestones reached yet.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    } else {
                        rush.timelineEvents.forEach { ev ->
                            Text(
                                text = "Match #${ev.matchNumber}: ${ev.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ev.isChampionshipWin) GoldBright else NeonCyan
                            )
                        }
                    }
                }
            }
        }

        // 4. Champion Rush Settings Panel
        item {
            SectionHeader(title = "Champion Rush Settings Panel")
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CarbonCard),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Champion Rush Active", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = targetPts,
                            onValueChange = { targetPts = it.filter { c -> c.isDigit() } },
                            label = { Text("Target Points") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxMatches,
                            onValueChange = { maxMatches = it.filter { c -> c.isDigit() } },
                            label = { Text("Max Matches") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = startMatch,
                            onValueChange = { startMatch = it.filter { c -> c.isDigit() } },
                            label = { Text("Start Match") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Same-Match Booyah Eligibility", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text(
                                text = "Default OFF: eligibility starts from NEXT match after reaching target",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                        Switch(checked = sameMatchEligible, onCheckedChange = { sameMatchEligible = it })
                    }

                    Box {
                        OutlinedButton(
                            onClick = { fallbackDropdown = true },
                            border = BorderStroke(1.dp, NeonCyan),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Fallback Champion Rule: ${fallbackRule.replace('_', ' ')}", color = NeonCyan)
                        }
                        DropdownMenu(
                            expanded = fallbackDropdown,
                            onDismissRequest = { fallbackDropdown = false },
                            modifier = Modifier.background(CarbonElevated)
                        ) {
                            listOf("HIGHEST_POINTS", "MOST_BOOYAHS", "MOST_KILLS").forEach { rule ->
                                DropdownMenuItem(
                                    text = { Text(rule.replace('_', ' '), color = TextPrimary) },
                                    onClick = {
                                        fallbackRule = rule
                                        fallbackDropdown = false
                                    }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onUpdateTournament(
                                tournament.copy(
                                    championRushEnabled = enabled,
                                    targetPoints = (targetPts.toLongOrNull() ?: 80L).coerceIn(1L, 1000L),
                                    maxMatches = (maxMatches.toLongOrNull() ?: 6L).coerceIn(1L, 50L),
                                    championRushStartMatch = (startMatch.toLongOrNull() ?: 1L).coerceIn(1L, 50L),
                                    sameMatchBooyahEligible = sameMatchEligible,
                                    fallbackChampionRule = fallbackRule
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianBg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_champion_rush_settings")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SAVE CHAMPION RUSH RULES", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoringRulesSection(
    tournament: Tournament,
    onUpdateTournament: (Tournament) -> Unit
) {
    val placementList = remember(tournament.id, tournament.placementPoints) {
        mutableStateListOf<Long>().apply {
            val base = tournament.placementPoints.toMutableList()
            while (base.size < 12) base.add(0L)
            addAll(base.take(16))
        }
    }
    var killPointVal by remember(tournament.id, tournament.killPointValue) {
        mutableStateOf(tournament.killPointValue.toString())
    }
    var maxTeams by remember(tournament.id, tournament.maxTeams) {
        mutableStateOf(tournament.maxTeams.toString())
    }
    var maxMatches by remember(tournament.id, tournament.maxMatches) {
        mutableStateOf(tournament.maxMatches.toString())
    }
    val tieOrder = remember(tournament.id, tournament.tieBreakerOrder) {
        mutableStateListOf<String>().apply {
            addAll(tournament.tieBreakerOrder.ifEmpty { Tournament.DEFAULT_TIE_BREAKERS })
        }
    }
    var mvpTie by remember(tournament.id, tournament.mvpTieBreaker) {
        mutableStateOf(tournament.mvpTieBreaker)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Configurable Scoring Rulebook",
                subtitle = "Customize placement table, kill multiplier, and exact tie-breaker order"
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CarbonCard),
                border = BorderStroke(1.dp, CarbonBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = killPointVal,
                            onValueChange = { killPointVal = it },
                            label = { Text("Pts / Elimination") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxTeams,
                            onValueChange = { maxTeams = it.filter { c -> c.isDigit() } },
                            label = { Text("Max Teams") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxMatches,
                            onValueChange = { maxMatches = it.filter { c -> c.isDigit() } },
                            label = { Text("Max Matches") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(color = CarbonBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Placement Points Template", style = MaterialTheme.typography.titleSmall, color = GoldBright)
                        OutlinedButton(
                            onClick = {
                                placementList.clear()
                                placementList.addAll(Tournament.DEFAULT_PLACEMENT_POINTS)
                                killPointVal = "1.0"
                            },
                            border = BorderStroke(1.dp, NeonCyan)
                        ) {
                            Text("RESET FF DEFAULT", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                        }
                    }

                    // Two-column grid of placement ranks
                    placementList.chunked(2).forEachIndexed { rowIdx, pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEachIndexed { colIdx, pts ->
                                val rankIdx = rowIdx * 2 + colIdx
                                OutlinedTextField(
                                    value = pts.toString(),
                                    onValueChange = { v ->
                                        placementList[rankIdx] = v.filter { c -> c.isDigit() }.toLongOrNull() ?: 0L
                                    },
                                    label = { Text("Rank #${rankIdx + 1}") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CarbonCard),
                border = BorderStroke(1.dp, CarbonBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tie-Breaker Priority Order", style = MaterialTheme.typography.titleSmall, color = GoldBright)
                    tieOrder.forEachIndexed { idx, rule ->
                        Surface(
                            color = CarbonElevated,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${idx + 1}. ${rule.replace('_', ' ')}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val tmp = tieOrder[idx - 1]
                                            tieOrder[idx - 1] = tieOrder[idx]
                                            tieOrder[idx] = tmp
                                        }
                                    },
                                    enabled = idx > 0
                                ) {
                                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Move Up", tint = GoldPrimary)
                                }
                                IconButton(
                                    onClick = {
                                        if (idx < tieOrder.lastIndex) {
                                            val tmp = tieOrder[idx + 1]
                                            tieOrder[idx + 1] = tieOrder[idx]
                                            tieOrder[idx] = tmp
                                        }
                                    },
                                    enabled = idx < tieOrder.lastIndex
                                ) {
                                    Icon(Icons.Filled.ArrowDownward, contentDescription = "Move Down", tint = GoldPrimary)
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = CarbonBorder)
                    Text("MVP Tie-Breaker Rule", style = MaterialTheme.typography.titleSmall, color = NeonCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("HIGHEST_AVG_KILLS", "MOST_MATCHES", "TEAM_RANK").forEach { opt ->
                            val selected = mvpTie == opt
                            OutlinedButton(
                                onClick = { mvpTie = opt },
                                border = BorderStroke(1.dp, if (selected) GoldBright else CarbonBorder),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = opt.replace('_', ' '),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) GoldBright else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            onUpdateTournament(
                                tournament.copy(
                                    killPointValue = (killPointVal.toDoubleOrNull() ?: 1.0).coerceIn(0.0, 10.0),
                                    maxTeams = (maxTeams.toLongOrNull() ?: 12L).coerceIn(2L, 48L),
                                    maxMatches = (maxMatches.toLongOrNull() ?: 6L).coerceIn(1L, 50L),
                                    placementPoints = placementList.toList(),
                                    tieBreakerOrder = tieOrder.toList(),
                                    mvpTieBreaker = mvpTie
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianBg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_scoring_rules_button")
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("APPLY SCORING RULEBOOK", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
