package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ImageCodec
import com.example.engine.TournamentEngine
import com.example.model.PlayerMember
import com.example.model.PlayerStats
import com.example.model.Team
import com.example.model.Tournament
import com.example.model.TournamentStandingsResult
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyEsportsState
import com.example.ui.components.LogoAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamsAndPlayersScreen(
    activeTournament: Tournament?,
    teams: List<Team>,
    standingsResult: TournamentStandingsResult?,
    onSaveTeam: (Team) -> Unit,
    onDeleteTeam: (Team) -> Unit,
    onOpenTeamBanner: (String) -> Unit,
    onOpenMvpBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showTeamEditor by remember { mutableStateOf(false) }
    var editingTeam by remember { mutableStateOf<Team?>(null) }
    var viewingTeam by remember { mutableStateOf<Team?>(null) }
    var deleteTarget by remember { mutableStateOf<Team?>(null) }
    var viewingPlayer by remember { mutableStateOf<PlayerStats?>(null) }

    if (activeTournament == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            EmptyEsportsState(
                icon = Icons.Filled.Groups,
                title = "No Active Tournament",
                message = "Create or select a tournament first to manage teams, logos, and player rosters."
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
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("SQUADS (${teams.size})", style = MaterialTheme.typography.labelLarge) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("PLAYERS & MVP", style = MaterialTheme.typography.labelLarge) }
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = "${activeTournament.name} — Teams",
                        subtitle = "4 Main Players + 1 Substitute • Logos sync to Point Table & Banners",
                        trailing = {
                            Button(
                                onClick = {
                                    editingTeam = null
                                    showTeamEditor = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianBg),
                                modifier = Modifier.testTag("add_team_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("ADD TEAM", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    )
                }

                if (teams.isEmpty()) {
                    item {
                        EmptyEsportsState(
                            icon = Icons.Filled.Groups,
                            title = "No Squads Registered",
                            message = "Register unlimited teams with individual logos, 4 main players, 1 substitute, and player photos.",
                            actionLabel = "REGISTER FIRST TEAM",
                            onAction = {
                                editingTeam = null
                                showTeamEditor = true
                            }
                        )
                    }
                } else {
                    items(teams, key = { it.id }) { team ->
                        val standing = standingsResult?.standings?.firstOrNull { it.team.id == team.id }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = CarbonCard),
                            border = BorderStroke(
                                1.dp,
                                if (standing?.isChampion == true) GoldBright else CarbonBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewingTeam = team }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    LogoAvatar(
                                        base64 = team.logoBase64,
                                        fallbackText = team.tag.ifBlank { team.name },
                                        size = 48.dp,
                                        borderColor = if (standing?.isChampion == true) GoldBright else GoldPrimary
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = (if (standing?.isChampion == true) "👑 " else "") +
                                                team.name +
                                                (if (team.tag.isNotBlank()) " [${team.tag}]" else ""),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (standing != null) {
                                                "Rank #${standing.rank} • ${TournamentEngine.formatPoints(standing.totalPoints)} pts • ${standing.totalKills} kills"
                                            } else {
                                                "${team.players.size} players registered"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = GoldPrimary
                                        )
                                    }
                                    IconButton(onClick = { onOpenTeamBanner(team.id) }) {
                                        Icon(Icons.Filled.Brush, contentDescription = "Team Banner", tint = NeonCyan)
                                    }
                                    IconButton(onClick = {
                                        editingTeam = team
                                        showTeamEditor = true
                                    }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit Team", tint = GoldBright)
                                    }
                                    IconButton(onClick = { deleteTarget = team }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete Team", tint = NeonCrimson)
                                    }
                                }
                                if (team.players.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        team.players.filter { it.name.isNotBlank() }.take(5).forEach { player ->
                                            Surface(
                                                color = CarbonElevated,
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (player.role == "SUB") NeonCyan.copy(alpha = 0.4f) else CarbonBorder
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    LogoAvatar(
                                                        base64 = player.photoBase64,
                                                        fallbackText = player.name,
                                                        size = 20.dp
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = if (player.role == "SUB") "${player.name} (S)" else player.name,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TextSecondary,
                                                        maxLines = 1
                                                    )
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
        } else {
            // Player Stats & MVP Tab
            val players = standingsResult?.playerStats.orEmpty()
            val mvp = standingsResult?.mvpPlayer
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = "MVP & Player Statistics",
                        subtitle = "Eliminations, averages, and individual match performance history",
                        trailing = {
                            Button(
                                onClick = onOpenMvpBanner,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBg)
                            ) {
                                Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("MVP BANNER", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    )
                }

                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = CarbonElevated),
                        border = BorderStroke(1.5.dp, if (mvp != null) GoldBright else CarbonBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LogoAvatar(
                                base64 = mvp?.photoBase64 ?: mvp?.teamLogoBase64,
                                fallbackText = mvp?.playerName ?: "MVP",
                                size = 62.dp,
                                borderColor = GoldBright
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.MilitaryTech, contentDescription = null, tint = GoldBright, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("CURRENT TOURNAMENT MVP", style = MaterialTheme.typography.labelSmall, color = GoldBright)
                                }
                                Text(
                                    text = mvp?.playerName ?: "No MVP Yet",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (mvp != null) {
                                        "${mvp.teamName} • ${mvp.totalKills} Kills • ${mvp.matchesPlayed} Matches • Avg ${String.format(Locale.US, "%.2f", mvp.averageKillsPerMatch)}"
                                    } else {
                                        "Record player kills in matches to automatically identify MVP."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                if (players.isEmpty()) {
                    item {
                        EmptyEsportsState(
                            icon = Icons.Filled.Person,
                            title = "No Player Profiles Yet",
                            message = "Add players inside Squads to track individual eliminations, match activity, and MVP standings."
                        )
                    }
                } else {
                    items(players, key = { "${it.teamId}_${it.playerId}_${it.playerName}" }) { p ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = CarbonCard),
                            border = BorderStroke(1.dp, if (p.isMvp) GoldBright else CarbonBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewingPlayer = p }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LogoAvatar(
                                    base64 = p.photoBase64 ?: p.teamLogoBase64,
                                    fallbackText = p.playerName,
                                    size = 44.dp,
                                    borderColor = if (p.isMvp) GoldBright else NeonCyan
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = p.playerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary
                                        )
                                        if (p.isMvp) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(color = GoldPrimary.copy(alpha = 0.22f), shape = RoundedCornerShape(6.dp)) {
                                                Text(
                                                    text = "MVP",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = GoldBright,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${p.teamName} • ${p.role} • ${p.matchesPlayed} Matches",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${p.totalKills} KILLS",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = NeonEmerald
                                    )
                                    Text(
                                        text = "Avg ${String.format(Locale.US, "%.2f", p.averageKillsPerMatch)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTeamEditor) {
        TeamEditorDialog(
            initial = editingTeam,
            tournamentId = activeTournament.id,
            onDismiss = { showTeamEditor = false },
            onSave = { team ->
                onSaveTeam(team)
                showTeamEditor = false
            }
        )
    }

    viewingTeam?.let { team ->
        AlertDialog(
            onDismissRequest = { viewingTeam = null },
            containerColor = CarbonElevated,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LogoAvatar(base64 = team.logoBase64, fallbackText = team.name, size = 44.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(team.name, style = MaterialTheme.typography.headlineSmall, color = GoldBright)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Squad Roster", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                    team.players.forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LogoAvatar(base64 = p.photoBase64, fallbackText = p.name, size = 32.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("${p.name} (${p.role})", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val tid = team.id
                        viewingTeam = null
                        onOpenTeamBanner(tid)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianBg)
                ) {
                    Text("OPEN TEAM BANNER")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewingTeam = null }) {
                    Text("CLOSE", color = TextSecondary)
                }
            }
        )
    }

    viewingPlayer?.let { p ->
        AlertDialog(
            onDismissRequest = { viewingPlayer = null },
            containerColor = CarbonElevated,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LogoAvatar(base64 = p.photoBase64 ?: p.teamLogoBase64, fallbackText = p.playerName, size = 48.dp, borderColor = NeonCyan)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(p.playerName, style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                        Text("${p.teamName} • ${p.role}", style = MaterialTheme.typography.bodySmall, color = GoldPrimary)
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Tournament: ${activeTournament.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Total Kills: ${p.totalKills}", color = NeonEmerald, fontWeight = FontWeight.Bold)
                        Text("Matches: ${p.matchesPlayed}", color = TextPrimary)
                        Text("Avg: ${String.format(Locale.US, "%.2f", p.averageKillsPerMatch)}", color = NeonCyan)
                    }
                    HorizontalDivider(color = CarbonBorder)
                    Text("Match Activity Log", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                    if (p.history.isEmpty()) {
                        Text("No recorded matches yet.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    } else {
                        p.history.forEach { h ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Match #${h.matchNumber} (${h.mapName})", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                Text("${h.kills} Kills • Rank #${h.teamPlacement}", style = MaterialTheme.typography.bodySmall, color = GoldPrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingPlayer = null }) {
                    Text("CLOSE", color = GoldBright)
                }
            }
        )
    }

    deleteTarget?.let { t ->
        ConfirmDeleteDialog(
            title = "Remove Squad?",
            message = "Remove '${t.name}' from this tournament?",
            onConfirm = {
                onDeleteTeam(t)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun TeamEditorDialog(
    initial: Team?,
    tournamentId: String,
    onDismiss: () -> Unit,
    onSave: (Team) -> Unit
) {
    val context = LocalContext.current
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var tag by remember(initial) { mutableStateOf(initial?.tag ?: "") }
    var logoBase64 by remember(initial) { mutableStateOf(initial?.logoBase64) }

    val initialPlayers = remember(initial) {
        val list = initial?.players.orEmpty().toMutableList()
        while (list.size < 4) {
            list.add(PlayerMember(playerId = "p_${list.size + 1}", name = "", role = "MAIN"))
        }
        if (list.size < 5) {
            list.add(PlayerMember(playerId = "p_5", name = "", role = "SUB"))
        }
        list.take(5)
    }
    val playerStates = remember(initial) { mutableStateListOf(*initialPlayers.toTypedArray()) }
    var pickingPlayerIndex by remember { mutableIntStateOf(-1) }

    val teamLogoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            ImageCodec.uriToCompressedBase64(context, uri, maxDimension = 200)?.let {
                logoBase64 = it
            }
        }
    }

    val playerPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && pickingPlayerIndex in playerStates.indices) {
            ImageCodec.uriToCompressedBase64(context, uri, maxDimension = 160)?.let { b64 ->
                playerStates[pickingPlayerIndex] = playerStates[pickingPlayerIndex].copy(photoBase64 = b64)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonElevated,
        title = {
            Text(
                text = if (initial == null) "REGISTER TEAM" else "EDIT TEAM & ROSTER",
                style = MaterialTheme.typography.headlineSmall,
                color = GoldBright
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LogoAvatar(base64 = logoBase64, fallbackText = tag.ifBlank { name }, size = 54.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedButton(
                        onClick = {
                            teamLogoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        border = BorderStroke(1.dp, GoldPrimary)
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("TEAM LOGO", color = GoldBright)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Team Name *") },
                        singleLine = true,
                        modifier = Modifier.weight(2f)
                    )
                    OutlinedTextField(
                        value = tag,
                        onValueChange = { tag = it.take(10) },
                        label = { Text("Tag") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = CarbonBorder)
                Text("Roster (4 Main + 1 Substitute)", style = MaterialTheme.typography.labelLarge, color = NeonCyan)

                playerStates.forEachIndexed { idx, p ->
                    val label = if (idx < 4) "Main Player ${idx + 1}" else "Substitute Player"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LogoAvatar(
                            base64 = p.photoBase64,
                            fallbackText = p.name.ifBlank { "P${idx + 1}" },
                            size = 38.dp,
                            borderColor = if (idx == 4) NeonCyan else GoldPrimary
                        )
                        OutlinedTextField(
                            value = p.name,
                            onValueChange = { newName ->
                                playerStates[idx] = p.copy(name = newName)
                            },
                            label = { Text(label) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                pickingPlayerIndex = idx
                                playerPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = "Upload Player Photo", tint = GoldPrimary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    val cleanPlayers = playerStates.mapIndexedNotNull { idx, p ->
                        val trimmed = p.name.trim()
                        if (trimmed.isBlank() && p.photoBase64 == null) null
                        else p.copy(
                            playerId = p.playerId.ifBlank { "p_${idx + 1}" },
                            name = trimmed.ifBlank { if (idx == 4) "Sub" else "Player ${idx + 1}" },
                            role = if (idx == 4) "SUB" else "MAIN"
                        )
                    }
                    onSave(
                        (initial ?: Team()).copy(
                            tournamentId = tournamentId,
                            name = name.trim(),
                            tag = tag.trim().uppercase(),
                            logoBase64 = logoBase64,
                            players = cleanPlayers
                        )
                    )
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianBg)
            ) {
                Text("SAVE TEAM")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = TextSecondary)
            }
        }
    )
}
