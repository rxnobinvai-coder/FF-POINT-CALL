package com.example.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.engine.TournamentEngine
import com.example.model.MatchRecord
import com.example.model.Tournament
import com.example.model.TournamentStandingsResult
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale

enum class ExportImageFormat(val ext: String, val mime: String, val compressFormat: Bitmap.CompressFormat) {
    PNG("png", "image/png", Bitmap.CompressFormat.PNG),
    JPG("jpg", "image/jpeg", Bitmap.CompressFormat.JPEG)
}

enum class CsvExportType(val label: String) {
    POINT_TABLE("Full Point Table CSV"),
    MATCH_RESULTS("Full Match Results CSV"),
    PLAYER_STATS("Player Statistics CSV"),
    TOURNAMENT_STATS("Tournament Summary CSV")
}

data class ExportedArtifact(
    val fileName: String,
    val uri: Uri,
    val mimeType: String,
    val destinationLabel: String
)

object ExportManager {

    fun exportBitmap(
        context: Context,
        bitmap: Bitmap,
        baseName: String,
        format: ExportImageFormat
    ): Result<ExportedArtifact> {
        return try {
            val safeName = sanitizeFileName(baseName) + ".${format.ext}"
            val saved = saveBytes(context, safeName, format.mime) { out ->
                bitmap.compress(format.compressFormat, 95, out)
            }
            Result.success(saved)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportPdfReport(
        context: Context,
        tournament: Tournament,
        result: TournamentStandingsResult,
        matches: List<MatchRecord>,
        featuredBanner: Bitmap?
    ): Result<ExportedArtifact> {
        return try {
            val safeName = sanitizeFileName("${tournament.name}_Official_Report") + ".pdf"
            val pdf = PdfDocument()

            // Page 1: Cover Graphic + Champion & MVP Summary (A4 Landscape-ish 1120x792)
            val pageW = 1120
            val pageH = 792
            val page1Info = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
            val page1 = pdf.startPage(page1Info)
            drawPdfCoverPage(page1.canvas, pageW, pageH, tournament, result, featuredBanner)
            pdf.finishPage(page1)

            // Page 2: Full Standings Point Table
            val page2Info = PdfDocument.PageInfo.Builder(pageW, pageH, 2).create()
            val page2 = pdf.startPage(page2Info)
            drawPdfStandingsPage(page2.canvas, pageW, pageH, tournament, result)
            pdf.finishPage(page2)

            // Page 3: Player Statistics & Match History
            val page3Info = PdfDocument.PageInfo.Builder(pageW, pageH, 3).create()
            val page3 = pdf.startPage(page3Info)
            drawPdfPlayersAndMatchesPage(page3.canvas, pageW, pageH, result, matches)
            pdf.finishPage(page3)

            val artifact = saveBytes(context, safeName, "application/pdf") { out ->
                pdf.writeTo(out)
            }
            pdf.close()
            Result.success(artifact)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportCsv(
        context: Context,
        csvType: CsvExportType,
        tournament: Tournament,
        result: TournamentStandingsResult,
        matches: List<MatchRecord>
    ): Result<ExportedArtifact> {
        return try {
            val csvText = when (csvType) {
                CsvExportType.POINT_TABLE -> buildPointTableCsv(result)
                CsvExportType.MATCH_RESULTS -> buildMatchesCsv(matches)
                CsvExportType.PLAYER_STATS -> buildPlayersCsv(result)
                CsvExportType.TOURNAMENT_STATS -> buildTournamentStatsCsv(tournament, result, matches)
            }
            val safeName = sanitizeFileName("${tournament.name}_${csvType.name.lowercase()}") + ".csv"
            val artifact = saveBytes(context, safeName, "text/csv") { out ->
                out.write(csvText.toByteArray(Charsets.UTF_8))
            }
            Result.success(artifact)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareArtifact(context: Context, artifact: ExportedArtifact) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = artifact.mimeType
            putExtra(Intent.EXTRA_STREAM, artifact.uri)
            putExtra(Intent.EXTRA_SUBJECT, artifact.fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${artifact.fileName}"))
    }

    private fun saveBytes(
        context: Context,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit
    ): ExportedArtifact {
        // Always write a shareable copy to FileProvider cache so Share works seamlessly on all API levels
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val cacheFile = File(exportDir, fileName)
        FileOutputStream(cacheFile).use { writer(it) }
        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            cacheFile
        )

        // On Android 10+ (API 29+), also persist directly into public Downloads/FFEsportsPro via MediaStore (zero storage permission!)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/FFEsportsPro")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val itemUri = resolver.insert(collection, values)
            if (itemUri != null) {
                resolver.openOutputStream(itemUri)?.use { out ->
                    cacheFile.inputStream().use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                return ExportedArtifact(
                    fileName = fileName,
                    uri = shareUri,
                    mimeType = mimeType,
                    destinationLabel = "Downloads/FFEsportsPro/$fileName"
                )
            }
        }

        return ExportedArtifact(
            fileName = fileName,
            uri = shareUri,
            mimeType = mimeType,
            destinationLabel = "App Exports ($fileName)"
        )
    }

    private fun drawPdfCoverPage(
        canvas: Canvas,
        w: Int,
        h: Int,
        tournament: Tournament,
        result: TournamentStandingsResult,
        featuredBanner: Bitmap?
    ) {
        val bg = Paint().apply { color = Color.parseColor("#0A0C12") }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5B82E")
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText("FF POINT CALL — TOURNAMENT REPORT", 48f, 52f, titleP)

        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText("${tournament.name}  •  Status: ${tournament.status}  •  Matches: ${result.matchesCompleted}/${tournament.maxMatches}", 48f, 84f, subP)

        if (featuredBanner != null) {
            val aspect = featuredBanner.width.toFloat() / featuredBanner.height.toFloat()
            val targetW = w - 96f
            val targetH = (targetW / aspect).coerceAtMost(480f)
            val drawW = targetH * aspect
            val left = (w - drawW) / 2f
            canvas.drawBitmap(
                featuredBanner,
                null,
                RectF(left, 110f, left + drawW, 110f + targetH),
                Paint(Paint.ANTI_ALIAS_FLAG)
            )
        }

        val infoP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCE2F0")
            textSize = 16f
        }
        val champName = result.championRush.championTeam?.team?.name ?: "Pending"
        val mvpText = result.mvpPlayer?.let { "${it.playerName} (${it.totalKills} kills)" } ?: "Pending"
        canvas.drawText("Champion Rush Status: ${result.championRush.statusHeadline}", 48f, h - 105f, infoP)
        canvas.drawText("Declared Champion: $champName    |    Tournament MVP: $mvpText    |    Total Eliminations: ${result.totalKillsTournament}", 48f, h - 75f, infoP)
    }

    private fun drawPdfStandingsPage(
        canvas: Canvas,
        w: Int,
        h: Int,
        tournament: Tournament,
        result: TournamentStandingsResult
    ) {
        canvas.drawColor(Color.WHITE)
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#11141D")
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText("${tournament.name} — Official Point Table", 40f, 48f, titleP)

        val headerP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C58A12")
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
        }
        val rowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E222E")
            textSize = 13f
        }

        var y = 90f
        canvas.drawText("RANK", 40f, y, headerP)
        canvas.drawText("TEAM", 100f, y, headerP)
        canvas.drawText("MATCHES", 360f, y, headerP)
        canvas.drawText("BOOYAH", 445f, y, headerP)
        canvas.drawText("KILLS", 525f, y, headerP)
        canvas.drawText("PLACE PTS", 600f, y, headerP)
        canvas.drawText("KILL PTS", 695f, y, headerP)
        canvas.drawText("TOTAL", 785f, y, headerP)
        canvas.drawText("CHAMPION RUSH", 865f, y, headerP)
        y += 24f

        result.standings.take(22).forEach { s ->
            val crown = if (s.isChampion) " [CHAMPION]" else ""
            canvas.drawText("#${s.rank}", 40f, y, rowP)
            canvas.drawText((s.team.name + crown).take(32), 100f, y, rowP)
            canvas.drawText(s.matchesPlayed.toString(), 375f, y, rowP)
            canvas.drawText(s.booyahs.toString(), 460f, y, rowP)
            canvas.drawText(s.totalKills.toString(), 535f, y, rowP)
            canvas.drawText(TournamentEngine.formatPoints(s.placementPoints), 615f, y, rowP)
            canvas.drawText(TournamentEngine.formatPoints(s.killPoints), 705f, y, rowP)
            canvas.drawText(TournamentEngine.formatPoints(s.totalPoints), 790f, y, rowP)
            canvas.drawText(s.championRushStatus.label, 865f, y, rowP)
            y += 26f
        }
    }

    private fun drawPdfPlayersAndMatchesPage(
        canvas: Canvas,
        w: Int,
        h: Int,
        result: TournamentStandingsResult,
        matches: List<MatchRecord>
    ) {
        canvas.drawColor(Color.WHITE)
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#11141D")
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
        }
        val rowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E222E")
            textSize = 12f
        }

        canvas.drawText("Top Players & MVP Leaderboard", 40f, 44f, titleP)
        var y = 76f
        result.playerStats.take(12).forEachIndexed { idx, p ->
            val mvpTag = if (p.isMvp) " [MVP]" else ""
            canvas.drawText(
                "${idx + 1}. ${p.playerName}$mvpTag (${p.teamName}) — ${p.totalKills} Kills • ${p.matchesPlayed} Matches • Avg ${String.format(Locale.US, "%.2f", p.averageKillsPerMatch)}",
                40f, y, rowP
            )
            y += 22f
        }

        y += 24f
        canvas.drawText("Match History Summary", 40f, y, titleP)
        y += 28f
        matches.sortedBy { it.matchNumber }.take(14).forEach { m ->
            canvas.drawText(
                "Match #${m.matchNumber} (${m.mapName}) • Source: ${m.sourceType} • Booyah: ${m.booyahTeamName.ifBlank { "N/A" }} • Teams: ${m.entries.size}",
                40f, y, rowP
            )
            y += 22f
        }
    }

    private fun buildPointTableCsv(result: TournamentStandingsResult): String {
        val sb = StringBuilder()
        sb.appendLine("Rank,Team,Tag,Players,PlayedMatches,Booyahs,TotalKills,PlacementPoints,KillPoints,TotalPoints,ChampionRushStatus,IsChampion")
        result.standings.forEach { s ->
            val players = s.team.players.joinToString(" | ") { it.name }
            sb.appendLine(
                listOf(
                    s.rank.toString(),
                    csvEscape(s.team.name),
                    csvEscape(s.team.tag),
                    csvEscape(players),
                    s.matchesPlayed.toString(),
                    s.booyahs.toString(),
                    s.totalKills.toString(),
                    TournamentEngine.formatPoints(s.placementPoints),
                    TournamentEngine.formatPoints(s.killPoints),
                    TournamentEngine.formatPoints(s.totalPoints),
                    csvEscape(s.championRushStatus.label),
                    s.isChampion.toString()
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun buildMatchesCsv(matches: List<MatchRecord>): String {
        val sb = StringBuilder()
        sb.appendLine("MatchNumber,Map,SourceType,Team,Placement,TeamKills,PlacementPoints,KillPoints,TotalPoints,Booyah")
        matches.sortedBy { it.matchNumber }.forEach { m ->
            m.entries.sortedBy { it.placement }.forEach { e ->
                sb.appendLine(
                    listOf(
                        m.matchNumber.toString(),
                        csvEscape(m.mapName),
                        m.sourceType,
                        csvEscape(e.teamName),
                        e.placement.toString(),
                        e.teamKills.toString(),
                        TournamentEngine.formatPoints(e.placementPoints),
                        TournamentEngine.formatPoints(e.killPoints),
                        TournamentEngine.formatPoints(e.totalPoints),
                        e.booyah.toString()
                    ).joinToString(",")
                )
            }
        }
        return sb.toString()
    }

    private fun buildPlayersCsv(result: TournamentStandingsResult): String {
        val sb = StringBuilder()
        sb.appendLine("PlayerName,TeamName,Role,MatchesPlayed,TotalKills,AvgKillsPerMatch,BestMatchKills,IsMVP")
        result.playerStats.forEach { p ->
            sb.appendLine(
                listOf(
                    csvEscape(p.playerName),
                    csvEscape(p.teamName),
                    p.role,
                    p.matchesPlayed.toString(),
                    p.totalKills.toString(),
                    String.format(Locale.US, "%.2f", p.averageKillsPerMatch),
                    p.bestMatchKills.toString(),
                    p.isMvp.toString()
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun buildTournamentStatsCsv(
        tournament: Tournament,
        result: TournamentStandingsResult,
        matches: List<MatchRecord>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Metric,Value")
        sb.appendLine("TournamentName,${csvEscape(tournament.name)}")
        sb.appendLine("Status,${tournament.status}")
        sb.appendLine("RegisteredTeams,${result.standings.size}")
        sb.appendLine("MatchesCompleted,${matches.size}")
        sb.appendLine("MaxMatches,${tournament.maxMatches}")
        sb.appendLine("ChampionRushEnabled,${tournament.championRushEnabled}")
        sb.appendLine("TargetPoints,${tournament.targetPoints}")
        sb.appendLine("DeclaredChampion,${csvEscape(result.championRush.championTeam?.team?.name ?: "None")}")
        sb.appendLine("TournamentMVP,${csvEscape(result.mvpPlayer?.playerName ?: "None")}")
        sb.appendLine("TotalEliminations,${result.totalKillsTournament}")
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.trim()
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .ifBlank { "FF_Esports_Export" }
    }
}
