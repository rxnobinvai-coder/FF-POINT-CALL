package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.ImageCodec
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
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TournamentsScreen(
    tournaments: List<Tournament>,
    activeTournamentId: String?,
    onSelectTournament: (Tournament) -> Unit,
    onCreateTournament: (Tournament) -> Unit,
    onUpdateTournament: (Tournament) -> Unit,
    onDuplicateTournament: (Tournament) -> Unit,
    onUpdateStatus: (Tournament, String) -> Unit,
    onDeleteTournament: (Tournament) -> Unit,
    onExportReport: (Tournament) -> Unit,
    onBuildBackupJson: () -> String?,
    onRestoreBackupJson: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var filterStatus by remember { mutableStateOf("ALL") }
    var editingTournament by remember { mutableStateOf<Tournament?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Tournament?>(null) }
    var showBackupRestoreDialog by remember { mutableStateOf(false) }
    var restoreJsonInput by remember { mutableStateOf("") }

    val filtered = remember(tournaments, filterStatus) {
        if (filterStatus == "ALL") tournaments else tournaments.filter { it.status == filterStatus }
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "Tournament Vault",
                    subtitle = "Completely isolated databases & rules per tournament",
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    restoreJsonInput = onBuildBackupJson().orEmpty()
                                    showBackupRestoreDialog = true
                                },
                                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f))
                            ) {
                                Icon(Icons.Filled.UploadFile, contentDescription = "Backup", tint = NeonCyan, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("BACKUP", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                            }
                            Button(
                                onClick = { showCreateDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianBg),
                                modifier = Modifier.testTag("create_tournament_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("NEW", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL", "ACTIVE", "COMPLETED", "ARCHIVED").forEach { status ->
                        FilterChip(
                            selected = filterStatus == status,
                            onClick = { filterStatus = status },
                            label = { Text(status, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GoldPrimary,
                                selectedLabelColor = ObsidianBg
                            )
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyEsportsState(
                        icon = Icons.Filled.EmojiEvents,
                        title = "No Tournaments Found",
                        message = "Create a new tournament or switch filter to view existing championships.",
                        actionLabel = "CREATE TOURNAMENT",
                        onAction = { showCreateDialog = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { t ->
                    val isActiveSelected = t.id == activeTournamentId
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isActiveSelected) CarbonElevated else CarbonCard
                        ),
                        border = BorderStroke(
                            if (isActiveSelected) 1.5.dp else 1.dp,
                            if (isActiveSelected) GoldBright else CarbonBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LogoAvatar(
                                    base64 = t.logoBase64,
                                    fallbackText = t.name,
                                    size = 48.dp,
                                    borderColor = if (isActiveSelected) GoldBright else GoldPrimary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = t.name,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isActiveSelected) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Surface(
                                                color = GoldPrimary.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "OPEN",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = GoldBright,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${t.status} • Target ${t.targetPoints} pts • ${t.maxMatches} Matches • Kill ${t.killPointValue} pt",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onSelectTournament(t) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isActiveSelected) NeonEmerald else GoldPrimary,
                                        contentColor = ObsidianBg
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (isActiveSelected) "ACTIVE WORKSPACE" else "OPEN",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Row {
                                    IconButton(onClick = { editingTournament = t }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit Tournament", tint = GoldBright)
                                    }
                                    IconButton(onClick = { onDuplicateTournament(t) }) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate Tournament", tint = NeonCyan)
                                    }
                                    if (t.status == "ARCHIVED") {
                                        IconButton(onClick = { onUpdateStatus(t, "ACTIVE") }) {
                                            Icon(Icons.Filled.Restore, contentDescription = "Restore Tournament", tint = NeonEmerald)
                                        }
                                    } else {
                                        IconButton(onClick = { onUpdateStatus(t, "ARCHIVED") }) {
                                            Icon(Icons.Filled.Archive, contentDescription = "Archive Tournament", tint = TextSecondary)
                                        }
                                    }
                                    IconButton(onClick = {
                                        onSelectTournament(t)
                                        onExportReport(t)
                                    }) {
                                        Icon(Icons.Filled.Download, contentDescription = "Download Report", tint = GoldPrimary)
                                    }
                                    IconButton(onClick = { deleteTarget = t }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete Tournament", tint = NeonCrimson)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingTournament != null) {
        TournamentEditorDialog(
            initial = editingTournament,
            onDismiss = {
                showCreateDialog = false
                editingTournament = null
            },
            onSave = { t ->
                if (editingTournament == null) onCreateTournament(t) else onUpdateTournament(t)
                showCreateDialog = false
                editingTournament = null
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Tournament?",
            message = "This permanently removes '${target.name}', all registered teams, logos, match results, and audit history. This cannot be undone.",
            onConfirm = {
                onDeleteTournament(target)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }

    if (showBackupRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showBackupRestoreDialog = false },
            containerColor = CarbonElevated,
            title = { Text("Backup & Restore Tournament JSON", style = MaterialTheme.typography.headlineSmall, color = GoldBright) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Copy the active tournament JSON below for backup, or paste a tournament backup JSON and tap Restore to import it as a fresh isolated tournament.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = restoreJsonInput,
                        onValueChange = { restoreJsonInput = it },
                        label = { Text("Tournament Backup JSON") },
                        minLines = 6,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (restoreJsonInput.isNotBlank()) {
                            onRestoreBackupJson(restoreJsonInput)
                            showBackupRestoreDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianBg)
                ) {
                    Text("RESTORE BACKUP")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupRestoreDialog = false }) {
                    Text("CLOSE", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun TournamentEditorDialog(
    initial: Tournament?,
    onDismiss: () -> Unit,
    onSave: (Tournament) -> Unit
) {
    val context = LocalContext.current
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var tagline by remember(initial) { mutableStateOf(initial?.tagline ?: "Season Grand Finals") }
    var maxTeams by remember(initial) { mutableStateOf((initial?.maxTeams ?: 12L).toString()) }
    var maxMatches by remember(initial) { mutableStateOf((initial?.maxMatches ?: 6L).toString()) }
    var targetPoints by remember(initial) { mutableStateOf((initial?.targetPoints ?: 80L).toString()) }
    var killPointValue by remember(initial) { mutableStateOf((initial?.killPointValue ?: 1.0).toString()) }
    var rushEnabled by remember(initial) { mutableStateOf(initial?.championRushEnabled ?: true) }
    var logoBase64 by remember(initial) { mutableStateOf(initial?.logoBase64) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            ImageCodec.uriToCompressedBase64(context, uri, maxDimension = 220)?.let {
                logoBase64 = it
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonElevated,
        title = {
            Text(
                text = if (initial == null) "CREATE TOURNAMENT" else "EDIT TOURNAMENT",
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
                    LogoAvatar(base64 = logoBase64, fallbackText = name.ifBlank { "FF" }, size = 56.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedButton(
                        onClick = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        border = BorderStroke(1.dp, GoldPrimary)
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("UPLOAD LOGO", color = GoldBright)
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tournament Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it },
                    label = { Text("Tagline / Season") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = targetPoints,
                        onValueChange = { targetPoints = it.filter { c -> c.isDigit() } },
                        label = { Text("Rush Target Pts") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = killPointValue,
                        onValueChange = { killPointValue = it },
                        label = { Text("Pts / Kill") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Enable Champion Rush Engine", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Switch(checked = rushEnabled, onCheckedChange = { rushEnabled = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    val base = initial ?: Tournament()
                    onSave(
                        base.copy(
                            name = name.trim(),
                            tagline = tagline.trim(),
                            logoBase64 = logoBase64,
                            maxTeams = (maxTeams.toLongOrNull() ?: 12L).coerceIn(2L, 48L),
                            maxMatches = (maxMatches.toLongOrNull() ?: 6L).coerceIn(1L, 50L),
                            targetPoints = (targetPoints.toLongOrNull() ?: 80L).coerceIn(1L, 1000L),
                            killPointValue = (killPointValue.toDoubleOrNull() ?: 1.0).coerceIn(0.0, 10.0),
                            championRushEnabled = rushEnabled
                        )
                    )
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianBg)
            ) {
                Text(if (initial == null) "CREATE" else "SAVE CHANGES")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = TextSecondary)
            }
        }
    )
}
