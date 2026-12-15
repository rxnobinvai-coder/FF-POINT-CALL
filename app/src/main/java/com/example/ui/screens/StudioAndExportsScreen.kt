package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.export.BannerCanvasRenderer
import com.example.export.BannerGraphicType
import com.example.export.CsvExportType
import com.example.export.ExportImageFormat
import com.example.export.ExportManager
import com.example.export.ExportedArtifact
import com.example.model.MatchRecord
import com.example.model.Tournament
import com.example.model.TournamentStandingsResult
import com.example.ui.components.EmptyEsportsState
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
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class StudioSubTab(val label: String) {
    LIVE_PREVIEW("BANNER STUDIO"),
    DOWNLOAD_CENTER("DOWNLOAD CENTER")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioAndExportsScreen(
    activeTournament: Tournament?,
    standingsResult: TournamentStandingsResult?,
    matches: List<MatchRecord>,
    initialSubTab: StudioSubTab = StudioSubTab.LIVE_PREVIEW,
    initialGraphicType: BannerGraphicType = BannerGraphicType.CHAMPION_BANNER,
    initialTeamId: String? = null,
    initialMatchId: String? = null,
    onSaveCustomization: (Tournament) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab.ordinal) }
    var graphicType by remember(initialGraphicType) { mutableStateOf(initialGraphicType) }
    var selectedTeamId by remember(initialTeamId) { mutableStateOf(initialTeamId) }
    var selectedMatchId by remember(initialMatchId) { mutableStateOf(initialMatchId) }
    var showEditPanel by remember { mutableStateOf(false) }
    var lastExported by remember { mutableStateOf<ExportedArtifact?>(null) }

    if (activeTournament == null || standingsResult == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            EmptyEsportsState(
                icon = Icons.Filled.Brush,
                title = "No Active Tournament",
                message = "Create or select a tournament first to preview live esports banners and export reports."
            )
        }
        return
    }

    // Live editable design state synced immediately in preview
    var draftDesign by remember(activeTournament.id, activeTournament.updatedAt) {
        mutableStateOf(activeTournament)
    }

    val selectedTeamStanding = remember(selectedTeamId, standingsResult) {
        standingsResult.standings.firstOrNull { it.team.id == selectedTeamId }
            ?: standingsResult.standings.firstOrNull()
    }
    val selectedMatch = remember(selectedMatchId, matches) {
        matches.firstOrNull { it.id == selectedMatchId }
            ?: matches.maxByOrNull { it.matchNumber }
    }

    val previewBitmap: Bitmap = remember(
        graphicType,
        draftDesign,
        standingsResult,
        selectedTeamStanding,
        selectedMatch
    ) {
        BannerCanvasRenderer.renderGraphic(
            context = context,
            type = graphicType,
            tournament = draftDesign,
            result = standingsResult,
            selectedTeam = selectedTeamStanding,
            selectedMatch = selectedMatch
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        SecondaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = CarbonCard,
            contentColor = GoldBright
        ) {
            StudioSubTab.entries.forEachIndexed { idx, tab ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(tab.label, style = MaterialTheme.typography.labelLarge) }
                )
            }
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Live Banner Studio",
                        subtitle = "Instant preview of all tournament graphics with theme, font, layout & color controls"
                    )
                }

                // Graphic Type Selector
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BannerGraphicType.entries) { type ->
                            FilterChip(
                                selected = graphicType == type,
                                onClick = { graphicType = type },
                                label = { Text(type.title, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldPrimary,
                                    selectedLabelColor = ObsidianBg
                                )
                            )
                        }
                    }
                }

                // Context picker for Team Banner or Match Result Banner
                if (graphicType == BannerGraphicType.TEAM_BANNER && standingsResult.standings.isNotEmpty()) {
                    item {
                        var teamMenu by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(
                                onClick = { teamMenu = true },
                                border = BorderStroke(1.dp, NeonCyan),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Target Team: ${selectedTeamStanding?.team?.name ?: "Select Team"}", color = NeonCyan)
                            }
                            DropdownMenu(
                                expanded = teamMenu,
                                onDismissRequest = { teamMenu = false },
                                modifier = Modifier.background(CarbonElevated)
                            ) {
                                standingsResult.standings.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text("#${s.rank} ${s.team.name}", color = TextPrimary) },
                                        onClick = {
                                            selectedTeamId = s.team.id
                                            teamMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (graphicType == BannerGraphicType.MATCH_RESULT_BANNER && matches.isNotEmpty()) {
                    item {
                        var matchMenu by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(
                                onClick = { matchMenu = true },
                                border = BorderStroke(1.dp, NeonCyan),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Target Match: Match #${selectedMatch?.matchNumber ?: 1} (${selectedMatch?.mapName ?: ""})",
                                    color = NeonCyan
                                )
                            }
                            DropdownMenu(
                                expanded = matchMenu,
                                onDismissRequest = { matchMenu = false },
                                modifier = Modifier.background(CarbonElevated)
                            ) {
                                matches.sortedBy { it.matchNumber }.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text("Match #${m.matchNumber} (${m.mapName})", color = TextPrimary) },
                                        onClick = {
                                            selectedMatchId = m.id
                                            matchMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Preview Canvas
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CarbonCard),
                        border = BorderStroke(1.5.dp, GoldBright.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Image(
                                bitmap = previewBitmap.asImageBitmap(),
                                contentDescription = graphicType.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(previewBitmap.width.toFloat() / previewBitmap.height.toFloat())
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { showEditPanel = !showEditPanel },
                                    border = BorderStroke(1.dp, NeonCyan),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (showEditPanel) "HIDE EDIT" else "EDIT DESIGN", color = NeonCyan, style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = {
                                        draftDesign = draftDesign.copy(
                                            bannerTheme = "OBSIDIAN_GOLD",
                                            bannerFontStyle = "ESPORTS_BOLD",
                                            bannerTextAlignment = "CENTER",
                                            bannerLogoPosition = "TOP_LEFT",
                                            bannerAccentHex = "#F5B82E"
                                        )
                                        onSaveCustomization(draftDesign)
                                    },
                                    border = BorderStroke(1.dp, TextSecondary),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("RESET", color = TextSecondary, style = MaterialTheme.typography.labelMedium)
                                }
                                Button(
                                    onClick = {
                                        val res = ExportManager.exportBitmap(
                                            context = context,
                                            bitmap = previewBitmap,
                                            baseName = "${draftDesign.name}_${graphicType.name.lowercase()}",
                                            format = ExportImageFormat.PNG
                                        )
                                        res.onSuccess { art ->
                                            lastExported = art
                                            onShowMessage("Saved PNG to ${art.destinationLabel}")
                                        }.onFailure {
                                            onShowMessage("Export failed: ${it.localizedMessage}")
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianBg),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("studio_download_png_button")
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("PNG", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                // Live Customization Panel
                if (showEditPanel) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = CarbonCard),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Banner Theme", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("OBSIDIAN_GOLD", "CYBER_NEON", "ROYAL_EMBER", "CRIMSON_ELITE").forEach { theme ->
                                        val sel = draftDesign.bannerTheme == theme
                                        OutlinedButton(
                                            onClick = { draftDesign = draftDesign.copy(bannerTheme = theme) },
                                            border = BorderStroke(1.dp, if (sel) GoldBright else CarbonBorder),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(theme.substringBefore('_'), style = MaterialTheme.typography.labelSmall, color = if (sel) GoldBright else TextSecondary)
                                        }
                                    }
                                }

                                Text("Font Style", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("ESPORTS_BOLD", "CYBER_TECH", "CLASSIC_PRO").forEach { font ->
                                        val sel = draftDesign.bannerFontStyle == font
                                        OutlinedButton(
                                            onClick = { draftDesign = draftDesign.copy(bannerFontStyle = font) },
                                            border = BorderStroke(1.dp, if (sel) NeonCyan else CarbonBorder),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(font.substringBefore('_'), style = MaterialTheme.typography.labelSmall, color = if (sel) NeonCyan else TextSecondary)
                                        }
                                    }
                                }

                                Text("Logo Position & Text Alignment", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("TOP_LEFT", "TOP_CENTER", "TOP_RIGHT").forEach { pos ->
                                        val sel = draftDesign.bannerLogoPosition == pos
                                        OutlinedButton(
                                            onClick = { draftDesign = draftDesign.copy(bannerLogoPosition = pos) },
                                            border = BorderStroke(1.dp, if (sel) GoldBright else CarbonBorder),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(pos.removePrefix("TOP_"), style = MaterialTheme.typography.labelSmall, color = if (sel) GoldBright else TextSecondary)
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("LEFT", "CENTER", "RIGHT").forEach { align ->
                                        val sel = draftDesign.bannerTextAlignment == align
                                        OutlinedButton(
                                            onClick = { draftDesign = draftDesign.copy(bannerTextAlignment = align) },
                                            border = BorderStroke(1.dp, if (sel) NeonCyan else CarbonBorder),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("TXT $align", style = MaterialTheme.typography.labelSmall, color = if (sel) NeonCyan else TextSecondary)
                                        }
                                    }
                                }

                                Text("Accent Color", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    listOf("#F5B82E", "#00E5FF", "#10E88A", "#FF3B5C", "#FF9100").forEach { hex ->
                                        val col = Color(android.graphics.Color.parseColor(hex))
                                        val sel = draftDesign.bannerAccentHex.equals(hex, ignoreCase = true)
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(col)
                                                .border(if (sel) 3.dp else 1.dp, if (sel) Color.White else CarbonBorder, CircleShape)
                                                .clickable { draftDesign = draftDesign.copy(bannerAccentHex = hex) }
                                        )
                                    }
                                }

                                Button(
                                    onClick = { onSaveCustomization(draftDesign) },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = ObsidianBg),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("SAVE DESIGN FOR TOURNAMENT", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }

                lastExported?.let { art ->
                    item {
                        ExportSuccessCard(
                            artifact = art,
                            onShare = { ExportManager.shareArtifact(context, art) }
                        )
                    }
                }
            }
        } else {
            // DOWNLOAD CENTER TAB
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Download Center",
                        subtitle = "High-resolution PNG, JPG, multi-page PDF & CSV exports saved to Downloads/FFEsportsPro"
                    )
                }

                lastExported?.let { art ->
                    item {
                        ExportSuccessCard(
                            artifact = art,
                            onShare = { ExportManager.shareArtifact(context, art) }
                        )
                    }
                }

                // 1. Official PDF & Combined Bundle
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CarbonElevated),
                        border = BorderStroke(1.5.dp, GoldBright),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("COMPLETE TOURNAMENT REPORTS", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val cover = BannerCanvasRenderer.renderGraphic(
                                            context, BannerGraphicType.TOP_3_POSTER, draftDesign, standingsResult
                                        )
                                        ExportManager.exportPdfReport(context, draftDesign, standingsResult, matches, cover)
                                            .onSuccess { art ->
                                                lastExported = art
                                                onShowMessage("Saved PDF to ${art.destinationLabel}")
                                            }.onFailure {
                                                onShowMessage("PDF export failed: ${it.localizedMessage}")
                                            }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianBg),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_pdf_button")
                                ) {
                                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("PDF REPORT", style = MaterialTheme.typography.labelLarge)
                                }
                                Button(
                                    onClick = {
                                        // Batch export PNG + PDF + CSV
                                        var count = 0
                                        BannerGraphicType.entries.take(6).forEach { type ->
                                            val bmp = BannerCanvasRenderer.renderGraphic(context, type, draftDesign, standingsResult, selectedTeamStanding, selectedMatch)
                                            if (ExportManager.exportBitmap(context, bmp, "${draftDesign.name}_${type.name.lowercase()}", ExportImageFormat.PNG).isSuccess) count++
                                        }
                                        val cover = BannerCanvasRenderer.renderGraphic(context, BannerGraphicType.TOP_3_POSTER, draftDesign, standingsResult)
                                        ExportManager.exportPdfReport(context, draftDesign, standingsResult, matches, cover).onSuccess {
                                            lastExported = it
                                            count++
                                        }
                                        CsvExportType.entries.forEach { csvT ->
                                            if (ExportManager.exportCsv(context, csvT, draftDesign, standingsResult, matches).isSuccess) count++
                                        }
                                        onShowMessage("Exported $count files (PNG banners, PDF report, and CSV datasets) to Downloads/FFEsportsPro!")
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBg),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("BUNDLE ALL", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }

                // 2. High-Resolution Graphics Exports (PNG & JPG)
                item {
                    SectionHeader(title = "Esports Graphics (PNG / JPG)")
                }
                items(BannerGraphicType.entries) { type ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = CarbonCard),
                        border = BorderStroke(1.dp, CarbonBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(type.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text("1600px High-Res Graphic", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            OutlinedButton(
                                onClick = {
                                    val bmp = BannerCanvasRenderer.renderGraphic(context, type, draftDesign, standingsResult, selectedTeamStanding, selectedMatch)
                                    ExportManager.exportBitmap(context, bmp, "${draftDesign.name}_${type.name.lowercase()}", ExportImageFormat.PNG)
                                        .onSuccess {
                                            lastExported = it
                                            onShowMessage("Saved ${it.fileName}")
                                        }
                                        .onFailure { onShowMessage("Export failed: ${it.localizedMessage}") }
                                },
                                border = BorderStroke(1.dp, GoldPrimary),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("PNG", color = GoldBright, style = MaterialTheme.typography.labelMedium)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            OutlinedButton(
                                onClick = {
                                    val bmp = BannerCanvasRenderer.renderGraphic(context, type, draftDesign, standingsResult, selectedTeamStanding, selectedMatch)
                                    ExportManager.exportBitmap(context, bmp, "${draftDesign.name}_${type.name.lowercase()}", ExportImageFormat.JPG)
                                        .onSuccess {
                                            lastExported = it
                                            onShowMessage("Saved ${it.fileName}")
                                        }
                                        .onFailure { onShowMessage("Export failed: ${it.localizedMessage}") }
                                },
                                border = BorderStroke(1.dp, NeonCyan),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("JPG", color = NeonCyan, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                // 3. CSV Data Exports
                item {
                    SectionHeader(title = "Spreadsheet Exports (CSV)")
                }
                items(CsvExportType.entries) { csvType ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = CarbonCard),
                        border = BorderStroke(1.dp, CarbonBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.TableChart, contentDescription = null, tint = NeonEmerald)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(csvType.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                            Button(
                                onClick = {
                                    ExportManager.exportCsv(context, csvType, draftDesign, standingsResult, matches)
                                        .onSuccess {
                                            lastExported = it
                                            onShowMessage("Saved ${it.fileName}")
                                        }
                                        .onFailure { onShowMessage("CSV export failed: ${it.localizedMessage}") }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = ObsidianBg),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("CSV", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportSuccessCard(
    artifact: ExportedArtifact,
    onShare: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = NeonEmerald.copy(alpha = 0.14f)),
        border = BorderStroke(1.dp, NeonEmerald),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Export Ready", style = MaterialTheme.typography.labelLarge, color = NeonEmerald)
                Text(artifact.destinationLabel, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            }
            Button(
                onClick = onShare,
                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = ObsidianBg)
            ) {
                Icon(Icons.Filled.Share, contentDescription = "Share File", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("SHARE", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
