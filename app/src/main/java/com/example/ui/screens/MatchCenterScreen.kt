package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.material.icons.filled.Brush
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.ImageCodec
import com.example.engine.TournamentEngine
import com.example.model.AuditLog
import com.example.model.MatchRecord
import com.example.model.MatchTeamEntry
import com.example.model.OcrMatchDraft
import com.example.model.OcrTeamDraft
import com.example.model.PlayerKillEntry
import com.example.model.Team
import com.example.model.Tournament
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyEsportsState
import com.example.ui.components.LogoAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.OcrScanState

enum class MatchCenterSubTab(val label: String) {
    AI_OCR("AI OCR"),
    MANUAL("MANUAL ENTRY"),
    HISTORY("HISTORY"),
    AUDIT("AUDIT LOG")
}

@Composable
fun MatchCenterScreen(
    activeTournament: Tournament?,
    teams: List<Team>,
    matches: List<MatchRecord>,
    auditLogs: List<AuditLog>,
    ocrState: OcrScanState,
    initialSubTab: MatchCenterSubTab = MatchCenterSubTab.AI_OCR,
    onScanScreenshots: (List<Bitmap>, Int) -> Unit,
    onUpdateOcrDraft: (OcrMatchDraft) -> Unit,
    onConfirmOcrDraft: (OcrMatchDraft) -> Unit,
    onResetOcr: () -> Unit,
    onSaveManualMatch: (MatchRecord) -> Unit,
    onDeleteMatch: (MatchRecord) -> Unit,
    onOpenMatchBanner: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab.ordinal) }
    var editingMatch by remember { mutableStateOf<MatchRecord?>(null) }

    if (activeTournament == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            EmptyEsportsState(
                icon = Icons.Filled.AutoAwesome,
                title = "No Active Tournament",
                message = "Create or select a tournament first to scan match screenshots or record match results."
            )
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = CarbonCard,
            contentColor = GoldBright,
            edgePadding = 12.dp
        ) {
            MatchCenterSubTab.entries.forEachIndexed { idx, tab ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(tab.label, style = MaterialTheme.typography.labelLarge) }
                )
            }
        }

        when (MatchCenterSubTab.entries[selectedTab]) {
            MatchCenterSubTab.AI_OCR -> {
                AiOcrScannerSection(
                    tournament = activeTournament,
                    teams = teams,
                    matches = matches,
                    ocrState = ocrState,
                    onScanScreenshots = onScanScreenshots,
                    onUpdateOcrDraft = onUpdateOcrDraft,
                    onConfirmOcrDraft = onConfirmOcrDraft,
                    onResetOcr = onResetOcr
                )
            }
            MatchCenterSubTab.MANUAL -> {
                ManualMatchEntrySection(
                    tournament = activeTournament,
                    teams = teams,
                    existingMatches = matches,
                    editingMatch = editingMatch,
                    onSaveMatch = { m ->
                        onSaveManualMatch(m)
                        editingMatch = null
                    },
                    onCancelEdit = { editingMatch = null }
                )
            }
            MatchCenterSubTab.HISTORY -> {
                MatchHistorySection(
                    matches = matches,
                    teams = teams,
                    onEditMatch = { m ->
                        editingMatch = m
                        selectedTab = MatchCenterSubTab.MANUAL.ordinal
                    },
                    onDeleteMatch = onDeleteMatch,
                    onOpenMatchBanner = onOpenMatchBanner
                )
            }
            MatchCenterSubTab.AUDIT -> {
                AuditLogSection(auditLogs = auditLogs)
            }
        }
    }
}

@Composable
private fun AiOcrScannerSection(
    tournament: Tournament,
    teams: List<Team>,
    matches: List<MatchRecord>,
    ocrState: OcrScanState,
    onScanScreenshots: (List<Bitmap>, Int) -> Unit,
    onUpdateOcrDraft: (OcrMatchDraft) -> Unit,
    onConfirmOcrDraft: (OcrMatchDraft) -> Unit,
    onResetOcr: () -> Unit
) {
    val context = LocalContext.current
    val nextMatchDefault = (matches.maxOfOrNull { it.matchNumber.toInt() } ?: 0) + 1
    var matchNumberInput by remember(matches.size) { mutableStateOf(nextMatchDefault.toString()) }
    val selectedBitmaps = remember { mutableStateListOf<Bitmap>() }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                ImageCodec.decodeScaledBitmapFromUri(context, uri, maxDimension = 1600)?.let { bmp ->
                    selectedBitmaps.add(bmp)
                }
            }
        }
    }

    val matchNum = matchNumberInput.toIntOrNull() ?: nextMatchDefault
    val isDuplicateMatch = matches.any { it.matchNumber.toInt() == matchNum }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "AI Screenshot Result Reader",
                subtitle = "Upload 1 or multiple Free Fire scoreboard screenshots from Gallery • Never saves without confirmation"
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CarbonCard),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = matchNumberInput,
                            onValueChange = { matchNumberInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Match #") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = isDuplicateMatch,
                            modifier = Modifier.width(110.dp)
                        )
                        OutlinedButton(
                            onClick = {
                                multiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            border = BorderStroke(1.dp, NeonCyan),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("pick_screenshots_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = NeonCyan)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("GALLERY (${selectedBitmaps.size})", color = NeonCyan)
                        }
                    }

                    if (isDuplicateMatch) {
                        Text(
                            text = "Duplicate warning: Match #$matchNum already exists. Change Match # or edit it in Match History.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonCrimson
                        )
                    }

                    if (selectedBitmaps.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(selectedBitmaps) { idx, bmp ->
                                Box {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Screenshot ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(92.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    IconButton(
                                        onClick = { selectedBitmaps.removeAt(idx) },
                                        modifier = Modifier.align(Alignment.TopEnd)
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove Screenshot", tint = NeonCrimson)
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onScanScreenshots(selectedBitmaps.toList(), matchNum) },
                        enabled = selectedBitmaps.isNotEmpty() && ocrState !is OcrScanState.Scanning && !isDuplicateMatch,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianBg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("scan_ocr_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SCAN & EXTRACT WITH AI OCR", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        when (ocrState) {
            is OcrScanState.Idle -> {
                item {
                    EmptyEsportsState(
                        icon = Icons.Filled.PhotoLibrary,
                        title = "Ready to Scan Match Screenshots",
                        message = "Select one or multiple scoreboard screenshots. Gemini AI extracts team names, placements, player kills, Booyah winner, and flags uncertain cells for your review."
                    )
                }
            }
            is OcrScanState.Scanning -> {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CarbonElevated),
                        border = BorderStroke(1.dp, NeonCyan),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = GoldPrimary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Analyzing ${selectedBitmaps.size} screenshot(s)...", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Matching squads, extracting kills, calculating points...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
            is OcrScanState.Error -> {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = NeonCrimson.copy(alpha = 0.14f)),
                        border = BorderStroke(1.dp, NeonCrimson),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("OCR Extraction Failed", style = MaterialTheme.typography.titleMedium, color = NeonCrimson)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(ocrState.message, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(onClick = onResetOcr) {
                                Text("DISMISS", color = TextPrimary)
                            }
                        }
                    }
                }
            }
            is OcrScanState.ReviewReady -> {
                val draft = ocrState.draft
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CarbonElevated),
                        border = BorderStroke(1.5.dp, NeonCyan),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = NeonCyan)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "REVIEW & CONFIRM OCR RESULTS (MATCH #${draft.matchNumber})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NeonCyan
                                )
                            }
                            OutlinedTextField(
                                value = draft.mapName,
                                onValueChange = { onUpdateOcrDraft(draft.copy(mapName = it)) },
                                label = { Text("Detected Map") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (draft.warnings.isNotEmpty()) {
                                Surface(
                                    color = NeonAmber.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, NeonAmber)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("AI Uncertainty Warnings:", style = MaterialTheme.typography.labelMedium, color = NeonAmber)
                                        draft.warnings.forEach { w ->
                                            Text("• $w", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                itemsIndexed(draft.teams) { idx, td ->
                    OcrTeamReviewCard(
                        tournament = tournament,
                        teamDraft = td,
                        registeredTeams = teams,
                        onChange = { updatedTeam ->
                            val updatedList = draft.teams.toMutableList().apply { set(idx, updatedTeam) }
                            onUpdateOcrDraft(draft.copy(teams = updatedList))
                        },
                        onRemove = {
                            val updatedList = draft.teams.toMutableList().apply { removeAt(idx) }
                            onUpdateOcrDraft(draft.copy(teams = updatedList))
                        }
                    )
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onResetOcr,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("DISCARD", color = TextSecondary)
                        }
                        Button(
                            onClick = { onConfirmOcrDraft(draft) },
                            enabled = !isDuplicateMatch && draft.teams.any { it.matchedTeamId != null },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = ObsidianBg),
                            modifier = Modifier
                                .weight(2f)
                                .height(50.dp)
                                .testTag("confirm_ocr_save_button")
                        ) {
                            Text("CONFIRM & SAVE MATCH", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OcrTeamReviewCard(
    tournament: Tournament,
    teamDraft: OcrTeamDraft,
    registeredTeams: List<Team>,
    onChange: (OcrTeamDraft) -> Unit,
    onRemove: () -> Unit
) {
    var teamDropdown by remember { mutableStateOf(false) }
    val pPts = TournamentEngine.calculatePlacementPoints(tournament, teamDraft.placement)
    val kPts = TournamentEngine.calculateKillPoints(tournament, teamDraft.totalKills)
    val total = pPts + kPts

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonCard),
        border = BorderStroke(
            1.5.dp,
            if (teamDraft.uncertain || teamDraft.matchedTeamId == null) NeonAmber else CarbonBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (teamDraft.uncertain || teamDraft.matchedTeamId == null) {
                    Icon(Icons.Filled.Warning, contentDescription = "Uncertain", tint = NeonAmber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = "Detected: \"${teamDraft.detectedTeamName}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove Row", tint = NeonCrimson)
                }
            }

            if (teamDraft.uncertaintyReason.isNotBlank()) {
                Text(
                    text = "Flag: ${teamDraft.uncertaintyReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonAmber
                )
            }

            Box {
                OutlinedButton(
                    onClick = { teamDropdown = true },
                    border = BorderStroke(1.dp, if (teamDraft.matchedTeamId == null) NeonAmber else GoldPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (teamDraft.matchedTeamId != null) {
                            "Matched Squad: ${teamDraft.matchedTeamName}"
                        } else {
                            "Select Registered Squad *"
                        },
                        color = if (teamDraft.matchedTeamId == null) NeonAmber else GoldBright
                    )
                }
                DropdownMenu(
                    expanded = teamDropdown,
                    onDismissRequest = { teamDropdown = false },
                    modifier = Modifier.background(CarbonElevated)
                ) {
                    registeredTeams.forEach { reg ->
                        DropdownMenuItem(
                            text = { Text(reg.name, color = TextPrimary) },
                            onClick = {
                                teamDropdown = false
                                onChange(
                                    teamDraft.copy(
                                        matchedTeamId = reg.id,
                                        matchedTeamName = reg.name,
                                        uncertain = false,
                                        uncertaintyReason = ""
                                    )
                                )
                            }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = teamDraft.placement.toString(),
                    onValueChange = { v ->
                        val pl = v.filter { c -> c.isDigit() }.toIntOrNull() ?: 1
                        onChange(teamDraft.copy(placement = pl, booyah = pl == 1, uncertain = false))
                    },
                    label = { Text("Rank") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = teamDraft.totalKills.toString(),
                    onValueChange = { v ->
                        val kl = v.filter { c -> c.isDigit() }.toIntOrNull() ?: 0
                        onChange(teamDraft.copy(totalKills = kl, uncertain = false))
                    },
                    label = { Text("Team Kills") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Booyah", style = MaterialTheme.typography.labelSmall, color = GoldBright)
                    Switch(
                        checked = teamDraft.booyah,
                        onCheckedChange = { onChange(teamDraft.copy(booyah = it)) }
                    )
                }
            }

            if (teamDraft.players.isNotEmpty()) {
                HorizontalDivider(color = CarbonBorder)
                Text("Detected Player Kills (editable)", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                teamDraft.players.forEachIndexed { pIdx, pd ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = pd.matchedPlayerName,
                            onValueChange = { newName ->
                                val list = teamDraft.players.toMutableList()
                                list[pIdx] = pd.copy(matchedPlayerName = newName, uncertain = false)
                                onChange(teamDraft.copy(players = list))
                            },
                            label = { Text("Player") },
                            singleLine = true,
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = pd.kills.toString(),
                            onValueChange = { newK ->
                                val k = newK.filter { c -> c.isDigit() }.toIntOrNull() ?: 0
                                val list = teamDraft.players.toMutableList()
                                list[pIdx] = pd.copy(kills = k, uncertain = false)
                                val sumK = list.sumOf { it.kills }
                                onChange(teamDraft.copy(players = list, totalKills = maxOf(teamDraft.totalKills, sumK)))
                            },
                            label = { Text("Kills") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Surface(
                color = CarbonElevated,
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Place: ${TournamentEngine.formatPoints(pPts)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Kills: ${TournamentEngine.formatPoints(kPts)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Total: ${TournamentEngine.formatPoints(total)} pts", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                }
            }
        }
    }
}

@Composable
private fun ManualMatchEntrySection(
    tournament: Tournament,
    teams: List<Team>,
    existingMatches: List<MatchRecord>,
    editingMatch: MatchRecord?,
    onSaveMatch: (MatchRecord) -> Unit,
    onCancelEdit: () -> Unit
) {
    val defaultMatchNo = editingMatch?.matchNumber?.toInt()
        ?: ((existingMatches.maxOfOrNull { it.matchNumber.toInt() } ?: 0) + 1)

    var matchNumber by remember(editingMatch, existingMatches.size) { mutableStateOf(defaultMatchNo.toString()) }
    var mapName by remember(editingMatch) { mutableStateOf(editingMatch?.mapName ?: "Bermuda") }
    var notes by remember(editingMatch) { mutableStateOf(editingMatch?.notes ?: "") }
    val entries = remember(editingMatch, teams) {
        mutableStateListOf<MatchTeamEntry>().apply {
            if (editingMatch != null) {
                addAll(editingMatch.entries.sortedBy { it.placement })
            } else if (teams.isNotEmpty()) {
                // Pre-seed quick entry rows for first registered teams or allow adding
                teams.take(12).forEachIndexed { idx, team ->
                    add(
                        TournamentEngine.recalculateMatchEntry(
                            tournament,
                            MatchTeamEntry(
                                teamId = team.id,
                                teamName = team.name,
                                placement = (idx + 1).toLong(),
                                teamKills = 0L,
                                booyah = idx == 0,
                                playerKills = team.players.filter { it.name.isNotBlank() }.map {
                                    PlayerKillEntry(playerId = it.playerId, playerName = it.name, kills = 0L)
                                }
                            )
                        )
                    )
                }
            }
        }
    }

    val parsedMatchNum = matchNumber.toIntOrNull() ?: 1
    val duplicateError = existingMatches.any {
        it.matchNumber.toInt() == parsedMatchNum && it.id != (editingMatch?.id ?: "")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = if (editingMatch == null) "Manual Match Result Entry" else "Edit Match #${editingMatch.matchNumber}",
                subtitle = "Points auto-calculate using tournament placement & kill rules"
            )
        }

        if (teams.isEmpty()) {
            item {
                EmptyEsportsState(
                    icon = Icons.Filled.Edit,
                    title = "Register Teams First",
                    message = "Add teams in Squads before recording manual match results."
                )
            }
        } else {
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
                                value = matchNumber,
                                onValueChange = { matchNumber = it.filter { c -> c.isDigit() } },
                                label = { Text("Match #") },
                                isError = duplicateError,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = mapName,
                                onValueChange = { mapName = it },
                                label = { Text("Map (Bermuda, etc.)") },
                                singleLine = true,
                                modifier = Modifier.weight(2f)
                            )
                        }
                        if (duplicateError) {
                            Text(
                                text = "Match #$parsedMatchNum already exists! Pick another match number or edit it from History.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonCrimson
                            )
                        }
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Match Notes (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            itemsIndexed(entries) { idx, entry ->
                val recalc = TournamentEngine.recalculateMatchEntry(tournament, entry)
                val teamObj = teams.firstOrNull { it.id == recalc.teamId }
                var expandPlayers by remember { mutableStateOf(false) }

                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CarbonCard),
                    border = BorderStroke(1.dp, if (recalc.booyah) GoldBright else CarbonBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LogoAvatar(base64 = teamObj?.logoBase64, fallbackText = recalc.teamName, size = 34.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = recalc.teamName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${TournamentEngine.formatPoints(recalc.totalPoints)} pts",
                                style = MaterialTheme.typography.titleMedium,
                                color = GoldBright
                            )
                            IconButton(onClick = { entries.removeAt(idx) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove Entry", tint = NeonCrimson)
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = recalc.placement.toString(),
                                onValueChange = { v ->
                                    val p = (v.filter { c -> c.isDigit() }.toLongOrNull() ?: 1L).coerceAtLeast(1L)
                                    entries[idx] = TournamentEngine.recalculateMatchEntry(
                                        tournament,
                                        recalc.copy(placement = p, booyah = p == 1L)
                                    )
                                },
                                label = { Text("Place") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = recalc.teamKills.toString(),
                                onValueChange = { v ->
                                    val k = (v.filter { c -> c.isDigit() }.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                                    entries[idx] = TournamentEngine.recalculateMatchEntry(
                                        tournament,
                                        recalc.copy(teamKills = k)
                                    )
                                },
                                label = { Text("Kills") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Booyah", style = MaterialTheme.typography.labelSmall, color = GoldBright)
                                Switch(
                                    checked = recalc.booyah,
                                    onCheckedChange = { b ->
                                        entries[idx] = TournamentEngine.recalculateMatchEntry(
                                            tournament,
                                            recalc.copy(booyah = b)
                                        )
                                    }
                                )
                            }
                        }

                        if (recalc.playerKills.isNotEmpty()) {
                            Text(
                                text = if (expandPlayers) "Hide Player Kills ▲" else "Enter Individual Player Kills (${recalc.playerKills.size}) ▼",
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonCyan,
                                modifier = Modifier.clickable { expandPlayers = !expandPlayers }
                            )
                            if (expandPlayers) {
                                recalc.playerKills.forEachIndexed { pkIdx, pk ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = pk.playerName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1.5f)
                                        )
                                        OutlinedTextField(
                                            value = pk.kills.toString(),
                                            onValueChange = { v ->
                                                val k = (v.filter { c -> c.isDigit() }.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                                                val pkList = recalc.playerKills.toMutableList()
                                                pkList[pkIdx] = pk.copy(kills = k)
                                                val sumK = pkList.sumOf { it.kills }
                                                entries[idx] = TournamentEngine.recalculateMatchEntry(
                                                    tournament,
                                                    recalc.copy(playerKills = pkList, teamKills = sumK)
                                                )
                                            },
                                            label = { Text("Kills") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Add missing team row dropdown
            val unaddedTeams = teams.filter { t -> entries.none { it.teamId == t.id } }
            if (unaddedTeams.isNotEmpty()) {
                item {
                    var addDropdown by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(
                            onClick = { addDropdown = true },
                            border = BorderStroke(1.dp, NeonCyan),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = NeonCyan)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ADD TEAM TO MATCH (${unaddedTeams.size} available)", color = NeonCyan)
                        }
                        DropdownMenu(
                            expanded = addDropdown,
                            onDismissRequest = { addDropdown = false },
                            modifier = Modifier.background(CarbonElevated)
                        ) {
                            unaddedTeams.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(t.name, color = TextPrimary) },
                                    onClick = {
                                        addDropdown = false
                                        val nextPlace = (entries.size + 1).toLong()
                                        entries.add(
                                            TournamentEngine.recalculateMatchEntry(
                                                tournament,
                                                MatchTeamEntry(
                                                    teamId = t.id,
                                                    teamName = t.name,
                                                    placement = nextPlace,
                                                    booyah = nextPlace == 1L,
                                                    playerKills = t.players.filter { it.name.isNotBlank() }.map {
                                                        PlayerKillEntry(playerId = it.playerId, playerName = it.name, kills = 0L)
                                                    }
                                                )
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (editingMatch != null) {
                        OutlinedButton(onClick = onCancelEdit, modifier = Modifier.weight(1f)) {
                            Text("CANCEL EDIT", color = TextSecondary)
                        }
                    }
                    Button(
                        onClick = {
                            val cleanEntries = entries.map { TournamentEngine.recalculateMatchEntry(tournament, it) }
                            val booyah = cleanEntries.firstOrNull { it.booyah } ?: cleanEntries.minByOrNull { it.placement }
                            onSaveMatch(
                                (editingMatch ?: MatchRecord()).copy(
                                    tournamentId = tournament.id,
                                    matchNumber = parsedMatchNum.toLong(),
                                    mapName = mapName.ifBlank { "Bermuda" },
                                    sourceType = editingMatch?.sourceType ?: "MANUAL",
                                    booyahTeamId = booyah?.teamId,
                                    booyahTeamName = booyah?.teamName.orEmpty(),
                                    entries = cleanEntries,
                                    notes = notes.trim()
                                )
                            )
                        },
                        enabled = !duplicateError && entries.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianBg),
                        modifier = Modifier
                            .weight(2f)
                            .height(52.dp)
                            .testTag("save_manual_match_button")
                    ) {
                        Text("SAVE MATCH & RECALCULATE", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchHistorySection(
    matches: List<MatchRecord>,
    teams: List<Team>,
    onEditMatch: (MatchRecord) -> Unit,
    onDeleteMatch: (MatchRecord) -> Unit,
    onOpenMatchBanner: (String) -> Unit
) {
    var deleteTarget by remember { mutableStateOf<MatchRecord?>(null) }
    val logoByTeamId = remember(teams) { teams.associate { it.id to it.logoBase64 } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Match History (${matches.size})",
                subtitle = "Placements, kills, Booyah winners, and Champion Rush changes"
            )
        }

        if (matches.isEmpty()) {
            item {
                EmptyEsportsState(
                    icon = Icons.Filled.History,
                    title = "No Matches Recorded",
                    message = "Upload match screenshots via AI OCR or enter results manually to build Match History."
                )
            }
        } else {
            items(matches.sortedBy { it.matchNumber }, key = { it.id }) { match ->
                var expanded by remember { mutableStateOf(false) }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CarbonCard),
                    border = BorderStroke(1.dp, CarbonBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = GoldPrimary.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "M${match.matchNumber}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = GoldBright,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Match #${match.matchNumber} • ${match.mapName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Booyah: ${match.booyahTeamName.ifBlank { "N/A" }} • ${match.sourceType}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NeonEmerald
                                )
                            }
                            IconButton(onClick = { onOpenMatchBanner(match.id) }) {
                                Icon(Icons.Filled.Brush, contentDescription = "Match Graphic", tint = NeonCyan)
                            }
                            IconButton(onClick = { onEditMatch(match) }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit Match", tint = GoldBright)
                            }
                            IconButton(onClick = { deleteTarget = match }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete Match", tint = NeonCrimson)
                            }
                        }

                        if (match.championRushEvents.isNotEmpty()) {
                            Surface(
                                color = GoldPrimary.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f))
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    match.championRushEvents.forEach { ev ->
                                        Text(
                                            text = "⚡ $ev",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = GoldBright
                                        )
                                    }
                                }
                            }
                        }

                        if (expanded) {
                            HorizontalDivider(color = CarbonBorder)
                            match.entries.sortedBy { it.placement }.forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("#${entry.placement}", style = MaterialTheme.typography.labelLarge, color = GoldPrimary, modifier = Modifier.width(30.dp))
                                    LogoAvatar(base64 = logoByTeamId[entry.teamId], fallbackText = entry.teamName, size = 24.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = entry.teamName + if (entry.booyah) " (Booyah)" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${entry.teamKills}K | P:${TournamentEngine.formatPoints(entry.placementPoints)} | T:${TournamentEngine.formatPoints(entry.totalPoints)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Tap to inspect ${match.entries.size} team breakdowns",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { m ->
        ConfirmDeleteDialog(
            title = "Delete Match #${m.matchNumber}?",
            message = "Deleting this match will automatically recalculate the Point Table, Champion Rush status, and MVP standings.",
            onConfirm = {
                onDeleteMatch(m)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun AuditLogSection(auditLogs: List<AuditLog>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Audit History",
                subtitle = "Immutable log of OCR confirmations, manual edits, deletions, and rule updates"
            )
        }
        if (auditLogs.isEmpty()) {
            item {
                EmptyEsportsState(
                    icon = Icons.Filled.History,
                    title = "No Audit Entries Yet",
                    message = "Changes to matches, teams, and tournament settings are automatically logged here."
                )
            }
        } else {
            items(auditLogs, key = { it.id }) { log ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CarbonCard),
                    border = BorderStroke(1.dp, CarbonBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = log.action.replace('_', ' '),
                            style = MaterialTheme.typography.labelMedium,
                            color = GoldBright
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = log.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}
