package com.example.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.core.ImageCodec
import com.example.engine.TournamentEngine
import com.example.model.ChampionRushStatus
import com.example.model.MatchRecord
import com.example.model.PlayerStats
import com.example.model.TeamStanding
import com.example.model.Tournament
import com.example.model.TournamentStandingsResult
import java.util.Locale

enum class BannerGraphicType(val title: String) {
    CHAMPION_BANNER("Champion Banner"),
    TOP_3_POSTER("Top 3 Winner Poster"),
    FIRST_PLACE_GOLD("1st Place — Gold"),
    SECOND_PLACE_SILVER("2nd Place — Silver"),
    THIRD_PLACE_BRONZE("3rd Place — Bronze"),
    MVP_BANNER("MVP Award Banner"),
    POINT_TABLE_POSTER("Full Point Table Poster"),
    TEAM_BANNER("Individual Team Banner"),
    MATCH_RESULT_BANNER("Match Result Banner"),
    TOURNAMENT_FINISHED_POSTER("Tournament Finished Poster")
}

object BannerCanvasRenderer {

    private data class ThemePalette(
        val bgStart: Int,
        val bgEnd: Int,
        val cardBg: Int,
        val accent: Int,
        val secondaryNeon: Int,
        val border: Int
    )

    fun renderGraphic(
        context: Context,
        type: BannerGraphicType,
        tournament: Tournament,
        result: TournamentStandingsResult,
        selectedTeam: TeamStanding? = null,
        selectedMatch: MatchRecord? = null
    ): Bitmap {
        val width = 1600
        val height = when (type) {
            BannerGraphicType.POINT_TABLE_POSTER -> 1200 + (result.standings.size.coerceAtLeast(6) * 68)
            BannerGraphicType.TOP_3_POSTER, BannerGraphicType.TOURNAMENT_FINISHED_POSTER -> 1200
            else -> 1000
        }.coerceIn(960, 2400)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val palette = resolvePalette(tournament)
        val displayTypeface = resolveDisplayTypeface(context, tournament.bannerFontStyle)
        val bodyTypeface = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.SANS_SERIF
        val numericTypeface = ResourcesCompat.getFont(context, R.font.orbitron) ?: Typeface.DEFAULT_BOLD

        // 1. Draw luxury esports backdrop
        drawBackdrop(context, canvas, width, height, type, palette)

        // 2. Draw Tournament Header (respecting logo position & text alignment)
        val headerBottom = drawTournamentHeader(
            canvas = canvas,
            width = width,
            tournament = tournament,
            palette = palette,
            displayTf = displayTypeface,
            bodyTf = bodyTypeface,
            subtitle = type.title.uppercase()
        )

        // 3. Draw content per graphic type
        when (type) {
            BannerGraphicType.CHAMPION_BANNER -> {
                val champ = result.championRush.championTeam ?: result.standings.firstOrNull()
                drawWinnerSpotlight(
                    canvas, width, height, headerBottom,
                    standing = champ,
                    medalTitle = "OFFICIAL TOURNAMENT CHAMPION",
                    medalColor = Color.parseColor("#FFD86B"),
                    forceCrown = true,
                    palette = palette,
                    displayTf = displayTypeface,
                    bodyTf = bodyTypeface,
                    numTf = numericTypeface
                )
            }
            BannerGraphicType.FIRST_PLACE_GOLD -> {
                drawWinnerSpotlight(
                    canvas, width, height, headerBottom,
                    standing = result.standings.getOrNull(0),
                    medalTitle = "1ST PLACE — GOLD",
                    medalColor = Color.parseColor("#FFD86B"),
                    forceCrown = result.standings.getOrNull(0)?.isChampion == true,
                    palette = palette,
                    displayTf = displayTypeface,
                    bodyTf = bodyTypeface,
                    numTf = numericTypeface
                )
            }
            BannerGraphicType.SECOND_PLACE_SILVER -> {
                drawWinnerSpotlight(
                    canvas, width, height, headerBottom,
                    standing = result.standings.getOrNull(1),
                    medalTitle = "2ND PLACE — SILVER",
                    medalColor = Color.parseColor("#DCE3F0"),
                    forceCrown = result.standings.getOrNull(1)?.isChampion == true,
                    palette = palette,
                    displayTf = displayTypeface,
                    bodyTf = bodyTypeface,
                    numTf = numericTypeface
                )
            }
            BannerGraphicType.THIRD_PLACE_BRONZE -> {
                drawWinnerSpotlight(
                    canvas, width, height, headerBottom,
                    standing = result.standings.getOrNull(2),
                    medalTitle = "3RD PLACE — BRONZE",
                    medalColor = Color.parseColor("#E3965A"),
                    forceCrown = result.standings.getOrNull(2)?.isChampion == true,
                    palette = palette,
                    displayTf = displayTypeface,
                    bodyTf = bodyTypeface,
                    numTf = numericTypeface
                )
            }
            BannerGraphicType.TOP_3_POSTER -> {
                drawTop3Poster(
                    canvas, width, height, headerBottom,
                    top3 = result.top3,
                    palette = palette,
                    displayTf = displayTypeface,
                    bodyTf = bodyTypeface,
                    numTf = numericTypeface
                )
            }
            BannerGraphicType.MVP_BANNER -> {
                drawMvpSpotlight(
                    canvas, width, height, headerBottom,
                    mvp = result.mvpPlayer,
                    palette = palette,
                    displayTf = displayTypeface,
                    bodyTf = bodyTypeface,
                    numTf = numericTypeface
                )
            }
            BannerGraphicType.POINT_TABLE_POSTER -> {
                drawPointTablePoster(
                    canvas, width, height, headerBottom,
                    result = result,
                    palette = palette,
                    displayTf = displayTypeface,
                    bodyTf = bodyTypeface,
                    numTf = numericTypeface
                )
            }
            BannerGraphicType.TEAM_BANNER -> {
                val target = selectedTeam ?: result.standings.firstOrNull()
                drawWinnerSpotlight(
                    canvas, width, height, headerBottom,
                    standing = target,
                    medalTitle = if (target != null) "RANK #${target.rank} • TEAM PROFILE" else "TEAM BANNER",
                    medalColor = palette.accent,
                    forceCrown = target?.isChampion == true,
                    palette = palette,
                    displayTf = displayTypeface,
                    bodyTf = bodyTypeface,
                    numTf = numericTypeface
                )
            }
            BannerGraphicType.MATCH_RESULT_BANNER -> {
                drawMatchResultBanner(
                    canvas, width, height, headerBottom,
                    match = selectedMatch,
                    standings = result.standings,
                    palette = palette,
                    displayTf = displayTypeface,
                    bodyTf = bodyTypeface,
                    numTf = numericTypeface
                )
            }
            BannerGraphicType.TOURNAMENT_FINISHED_POSTER -> {
                drawTournamentFinishedPoster(
                    canvas, width, height, headerBottom,
                    tournament = tournament,
                    result = result,
                    palette = palette,
                    displayTf = displayTypeface,
                    bodyTf = bodyTypeface,
                    numTf = numericTypeface
                )
            }
        }

        // 4. Footer Watermark
        drawFooter(canvas, width, height, tournament, palette, bodyTypeface)
        return bitmap
    }

    private fun resolvePalette(t: Tournament): ThemePalette {
        val parsedAccent = try {
            Color.parseColor(t.bannerAccentHex)
        } catch (_: Exception) {
            Color.parseColor("#F5B82E")
        }
        return when (t.bannerTheme) {
            "CYBER_NEON" -> ThemePalette(
                bgStart = Color.parseColor("#060A14"),
                bgEnd = Color.parseColor("#0D1528"),
                cardBg = Color.parseColor("#CC11192D"),
                accent = parsedAccent,
                secondaryNeon = Color.parseColor("#00E5FF"),
                border = Color.parseColor("#00E5FF")
            )
            "ROYAL_EMBER" -> ThemePalette(
                bgStart = Color.parseColor("#120906"),
                bgEnd = Color.parseColor("#1E0F09"),
                cardBg = Color.parseColor("#CC22120C"),
                accent = parsedAccent,
                secondaryNeon = Color.parseColor("#FF7A18"),
                border = parsedAccent
            )
            "CRIMSON_ELITE" -> ThemePalette(
                bgStart = Color.parseColor("#11060A"),
                bgEnd = Color.parseColor("#1E0911"),
                cardBg = Color.parseColor("#CC200C15"),
                accent = parsedAccent,
                secondaryNeon = Color.parseColor("#FF3B5C"),
                border = Color.parseColor("#FF3B5C")
            )
            else -> ThemePalette(
                bgStart = Color.parseColor("#07080C"),
                bgEnd = Color.parseColor("#12151F"),
                cardBg = Color.parseColor("#CC141722"),
                accent = parsedAccent,
                secondaryNeon = Color.parseColor("#00E5FF"),
                border = parsedAccent
            )
        }
    }

    private fun resolveDisplayTypeface(context: Context, style: String): Typeface {
        return when (style) {
            "CYBER_TECH" -> ResourcesCompat.getFont(context, R.font.orbitron)
            "CLASSIC_PRO" -> ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
            else -> ResourcesCompat.getFont(context, R.font.rajdhani)
        } ?: Typeface.DEFAULT_BOLD
    }

    private fun drawBackdrop(
        context: Context,
        canvas: Canvas,
        width: Int,
        height: Int,
        type: BannerGraphicType,
        palette: ThemePalette
    ) {
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                palette.bgStart, palette.bgEnd, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Blend bundled high-res artwork subtly
        val resId = when (type) {
            BannerGraphicType.CHAMPION_BANNER,
            BannerGraphicType.TOP_3_POSTER,
            BannerGraphicType.TOURNAMENT_FINISHED_POSTER -> R.drawable.img_champion_stage
            BannerGraphicType.MVP_BANNER -> R.drawable.img_mvp_backdrop
            else -> R.drawable.img_hero_esports
        }
        val bgArt = BitmapFactory.decodeResource(context.resources, resId)
        if (bgArt != null) {
            val artPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 70 }
            val src = Rect(0, 0, bgArt.width, bgArt.height)
            val dst = RectF(0f, 0f, width.toFloat(), height.toFloat())
            canvas.drawBitmap(bgArt, src, dst, artPaint)
        }

        // Dark vignette overlay + golden/neon corner accent beams
        val vignette = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(Color.argb(170, 5, 6, 10), Color.argb(120, 8, 10, 16), Color.argb(215, 5, 6, 10)),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vignette)

        // Outer metallic frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = palette.accent
            alpha = 180
        }
        canvas.drawRoundRect(24f, 24f, width - 24f, height - 24f, 28f, 28f, framePaint)

        val innerFrame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = palette.secondaryNeon
            alpha = 90
        }
        canvas.drawRoundRect(36f, 36f, width - 36f, height - 36f, 22f, 22f, innerFrame)
    }

    private fun drawTournamentHeader(
        canvas: Canvas,
        width: Int,
        tournament: Tournament,
        palette: ThemePalette,
        displayTf: Typeface,
        bodyTf: Typeface,
        subtitle: String
    ): Float {
        val logoBitmap = ImageCodec.base64ToBitmap(tournament.logoBase64)
        val logoSize = 110f
        val logoY = 64f
        val logoX = when (tournament.bannerLogoPosition) {
            "TOP_CENTER" -> (width - logoSize) / 2f
            "TOP_RIGHT" -> width - 72f - logoSize
            else -> 72f
        }

        if (logoBitmap != null) {
            drawCircularImage(canvas, logoBitmap, logoX, logoY, logoSize, palette.accent)
        } else {
            drawEmblemBadge(canvas, logoX, logoY, logoSize, tournament.name.take(2).uppercase(), palette)
        }

        val textAlign = when (tournament.bannerTextAlignment) {
            "LEFT" -> Paint.Align.LEFT
            "RIGHT" -> Paint.Align.RIGHT
            else -> Paint.Align.CENTER
        }

        val textX = when {
            tournament.bannerLogoPosition == "TOP_CENTER" && tournament.bannerTextAlignment == "CENTER" -> width / 2f
            tournament.bannerTextAlignment == "LEFT" -> if (tournament.bannerLogoPosition == "TOP_LEFT") 210f else 76f
            tournament.bannerTextAlignment == "RIGHT" -> if (tournament.bannerLogoPosition == "TOP_RIGHT") width - 210f else width - 76f
            else -> width / 2f
        }
        val titleY = if (tournament.bannerLogoPosition == "TOP_CENTER") 224f else 118f

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.secondaryNeon
            textSize = 26f
            typeface = Typeface.create(bodyTf, Typeface.BOLD)
            this.textAlign = textAlign
            letterSpacing = 0.16f
        }
        canvas.drawText(subtitle, textX, titleY - 36f, subPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f
            typeface = Typeface.create(displayTf, Typeface.BOLD)
            this.textAlign = textAlign
            setShadowLayer(12f, 0f, 4f, Color.BLACK)
        }
        canvas.drawText(tournament.name.uppercase(), textX, titleY + 18f, titlePaint)

        val dividerY = titleY + 50f
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                80f, dividerY, (width - 80).toFloat(), dividerY,
                intArrayOf(Color.TRANSPARENT, palette.accent, palette.secondaryNeon, Color.TRANSPARENT),
                floatArrayOf(0f, 0.35f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
            strokeWidth = 3f
        }
        canvas.drawLine(80f, dividerY, (width - 80).toFloat(), dividerY, divPaint)

        return dividerY + 28f
    }

    private fun drawWinnerSpotlight(
        canvas: Canvas,
        width: Int,
        height: Int,
        topY: Float,
        standing: TeamStanding?,
        medalTitle: String,
        medalColor: Int,
        forceCrown: Boolean,
        palette: ThemePalette,
        displayTf: Typeface,
        bodyTf: Typeface,
        numTf: Typeface
    ) {
        val cardRect = RectF(80f, topY + 12f, width - 80f, height - 104f)
        drawGlassCard(canvas, cardRect, palette.cardBg, medalColor)

        if (standing == null) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.LTGRAY
                textSize = 36f
                typeface = bodyTf
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("No team standings recorded yet.", width / 2f, cardRect.centerY(), emptyPaint)
            return
        }

        // Medal Pill
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = medalColor }
        val pillRect = RectF(width / 2f - 290f, cardRect.top + 34f, width / 2f + 290f, cardRect.top + 92f)
        canvas.drawRoundRect(pillRect, 29f, 29f, pillPaint)

        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#090A0F")
            textSize = 28f
            typeface = Typeface.create(displayTf, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(medalTitle, pillRect.centerX(), pillRect.centerY() + 10f, pillTextPaint)

        // Team Logo
        val logoSize = 210f
        val logoX = width / 2f - logoSize / 2f
        val logoY = pillRect.bottom + 36f
        val teamLogo = ImageCodec.base64ToBitmap(standing.team.logoBase64)
        if (teamLogo != null) {
            drawCircularImage(canvas, teamLogo, logoX, logoY, logoSize, medalColor)
        } else {
            drawEmblemBadge(canvas, logoX, logoY, logoSize, standing.team.tag.ifBlank { standing.team.name.take(2) }, palette, medalColor)
        }

        if (forceCrown) {
            drawGoldenCrown(canvas, width / 2f, logoY - 12f, 44f)
        }

        // Team Name
        val teamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 64f
            typeface = Typeface.create(displayTf, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(14f, 0f, 4f, Color.BLACK)
        }
        val crownPrefix = if (forceCrown) "👑 " else ""
        canvas.drawText("$crownPrefix${standing.team.name.uppercase()}", width / 2f, logoY + logoSize + 72f, teamPaint)

        // Players line
        val roster = standing.team.players.filter { it.name.isNotBlank() }.joinToString("  •  ") { it.name }
        val rosterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C2C9DC")
            textSize = 26f
            typeface = bodyTf
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(roster.ifBlank { "Registered Squad" }, width / 2f, logoY + logoSize + 114f, rosterPaint)

        // 4 Stat Boxes at bottom
        val statsY = cardRect.bottom - 165f
        val statItems = listOf(
            "FINAL RANK" to "#${standing.rank}",
            "TOTAL POINTS" to TournamentEngine.formatPoints(standing.totalPoints),
            "BOOYAHS" to standing.booyahs.toString(),
            "TOTAL KILLS" to standing.totalKills.toString()
        )
        drawStatStrip(canvas, cardRect.left + 48f, statsY, cardRect.width() - 96f, 125f, statItems, medalColor, numTf, bodyTf)
    }

    private fun drawTop3Poster(
        canvas: Canvas,
        width: Int,
        height: Int,
        topY: Float,
        top3: List<TeamStanding>,
        palette: ThemePalette,
        displayTf: Typeface,
        bodyTf: Typeface,
        numTf: Typeface
    ) {
        val podiumColors = listOf(
            Color.parseColor("#FFD86B"), // Gold
            Color.parseColor("#D6DCE8"), // Silver
            Color.parseColor("#D98A4E")  // Bronze
        )
        val labels = listOf("1ST PLACE • GOLD", "2ND PLACE • SILVER", "3RD PLACE • BRONZE")
        val cardWidth = (width - 192f) / 3f
        val startX = 64f
        val bottomY = height - 106f

        for (idx in 0..2) {
            val s = top3.getOrNull(idx)
            val left = startX + idx * (cardWidth + 32f)
            val cardTop = topY + (if (idx == 0) 20f else 68f)
            val rect = RectF(left, cardTop, left + cardWidth, bottomY)
            val color = podiumColors[idx]
            drawGlassCard(canvas, rect, palette.cardBg, color)

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = 24f
                typeface = Typeface.create(displayTf, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(labels[idx], rect.centerX(), rect.top + 48f, labelPaint)

            if (s != null) {
                val logoSize = 156f
                val lx = rect.centerX() - logoSize / 2f
                val ly = rect.top + 82f
                val bmp = ImageCodec.base64ToBitmap(s.team.logoBase64)
                if (bmp != null) {
                    drawCircularImage(canvas, bmp, lx, ly, logoSize, color)
                } else {
                    drawEmblemBadge(canvas, lx, ly, logoSize, s.team.tag.ifBlank { s.team.name.take(2) }, palette, color)
                }
                if (s.isChampion) {
                    drawGoldenCrown(canvas, rect.centerX(), ly - 10f, 36f)
                }

                val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.WHITE
                    textSize = 36f
                    typeface = Typeface.create(displayTf, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val prefix = if (s.isChampion) "👑 " else ""
                canvas.drawText(prefix + s.team.name.uppercase().take(18), rect.centerX(), ly + logoSize + 56f, namePaint)

                val players = s.team.players.filter { it.name.isNotBlank() }.take(4).joinToString(" • ") { it.name }
                val pPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.parseColor("#AEB6CB")
                    textSize = 20f
                    typeface = bodyTf
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(players.take(36), rect.centerX(), ly + logoSize + 92f, pPaint)

                // Stats grid inside podium card
                val stats = listOf(
                    "PTS" to TournamentEngine.formatPoints(s.totalPoints),
                    "BOOYAH" to s.booyahs.toString(),
                    "KILLS" to s.totalKills.toString()
                )
                drawStatStrip(canvas, rect.left + 20f, rect.bottom - 140f, rect.width() - 40f, 110f, stats, color, numTf, bodyTf)
            } else {
                val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.GRAY
                    textSize = 24f
                    typeface = bodyTf
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("Awaiting Results", rect.centerX(), rect.centerY(), emptyPaint)
            }
        }
    }

    private fun drawMvpSpotlight(
        canvas: Canvas,
        width: Int,
        height: Int,
        topY: Float,
        mvp: PlayerStats?,
        palette: ThemePalette,
        displayTf: Typeface,
        bodyTf: Typeface,
        numTf: Typeface
    ) {
        val cardRect = RectF(80f, topY + 14f, width - 80f, height - 104f)
        drawGlassCard(canvas, cardRect, palette.cardBg, palette.secondaryNeon)

        if (mvp == null) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.LTGRAY
                textSize = 34f
                typeface = bodyTf
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Record player eliminations to generate the MVP Award Banner.", width / 2f, cardRect.centerY(), emptyPaint)
            return
        }

        // Left side: Player Photo; Right side: MVP badge, Player Name, Team Logo & Stats
        val photoSize = 290f
        val photoX = cardRect.left + 90f
        val photoY = cardRect.centerY() - photoSize / 2f - 20f
        val playerPhoto = ImageCodec.base64ToBitmap(mvp.photoBase64)
        if (playerPhoto != null) {
            drawCircularImage(canvas, playerPhoto, photoX, photoY, photoSize, palette.accent)
        } else {
            drawEmblemBadge(canvas, photoX, photoY, photoSize, mvp.playerName.take(2).uppercase(), palette, palette.secondaryNeon)
        }

        val infoLeft = photoX + photoSize + 74f
        val mvpTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent
            textSize = 32f
            typeface = Typeface.create(displayTf, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        canvas.drawText("TOURNAMENT MVP AWARD", infoLeft, cardRect.top + 110f, mvpTitlePaint)

        val playerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 68f
            typeface = Typeface.create(displayTf, Typeface.BOLD)
            setShadowLayer(12f, 0f, 4f, Color.BLACK)
        }
        canvas.drawText(mvp.playerName.uppercase(), infoLeft, cardRect.top + 190f, playerPaint)

        // Team logo + name row
        val teamLogo = ImageCodec.base64ToBitmap(mvp.teamLogoBase64)
        val tLogoSize = 62f
        if (teamLogo != null) {
            drawCircularImage(canvas, teamLogo, infoLeft, cardRect.top + 225f, tLogoSize, palette.accent)
        } else {
            drawEmblemBadge(canvas, infoLeft, cardRect.top + 225f, tLogoSize, mvp.teamTag.ifBlank { mvp.teamName.take(2) }, palette)
        }

        val teamNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4DBEC")
            textSize = 34f
            typeface = Typeface.create(bodyTf, Typeface.BOLD)
        }
        canvas.drawText(mvp.teamName.uppercase(), infoLeft + tLogoSize + 20f, cardRect.top + 268f, teamNamePaint)

        val stats = listOf(
            "TOTAL KILLS" to mvp.totalKills.toString(),
            "MATCHES" to mvp.matchesPlayed.toString(),
            "AVG KILLS" to String.format(Locale.US, "%.2f", mvp.averageKillsPerMatch),
            "BEST MATCH" to mvp.bestMatchKills.toString()
        )
        drawStatStrip(
            canvas,
            infoLeft,
            cardRect.bottom - 185f,
            cardRect.right - infoLeft - 52f,
            132f,
            stats,
            palette.accent,
            numTf,
            bodyTf
        )
    }

    private fun drawPointTablePoster(
        canvas: Canvas,
        width: Int,
        height: Int,
        topY: Float,
        result: TournamentStandingsResult,
        palette: ThemePalette,
        displayTf: Typeface,
        bodyTf: Typeface,
        numTf: Typeface
    ) {
        val tableLeft = 64f
        val tableRight = width - 64f
        val headerHeight = 56f
        val rowHeight = 64f
        val tableRect = RectF(tableLeft, topY + 12f, tableRight, height - 96f)
        drawGlassCard(canvas, tableRect, palette.cardBg, palette.border)

        // Header Row
        val headerBg = Paint().apply { color = palette.accent }
        canvas.drawRoundRect(
            RectF(tableLeft + 4f, tableRect.top + 4f, tableRight - 4f, tableRect.top + headerHeight),
            16f, 16f, headerBg
        )

        val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#08090E")
            textSize = 21f
            typeface = Typeface.create(displayTf, Typeface.BOLD)
        }
        val cols = listOf(
            "RANK" to (tableLeft + 26f),
            "TEAM" to (tableLeft + 120f),
            "M" to (tableLeft + 650f),
            "BOOYAH" to (tableLeft + 740f),
            "KILLS" to (tableLeft + 885f),
            "PLACE PTS" to (tableLeft + 1015f),
            "TOTAL" to (tableLeft + 1185f),
            "RUSH STATUS" to (tableLeft + 1315f)
        )
        cols.forEach { (label, x) ->
            canvas.drawText(label, x, tableRect.top + 38f, hPaint)
        }

        var y = tableRect.top + headerHeight + 12f
        val rowText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 23f
            typeface = bodyTf
        }
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 23f
            typeface = numTf
        }

        result.standings.forEachIndexed { index, s ->
            if (y + rowHeight > tableRect.bottom - 12f) return@forEachIndexed
            val rowBg = Paint().apply {
                color = when {
                    s.isChampion -> Color.argb(65, 245, 184, 46)
                    index % 2 == 0 -> Color.argb(40, 255, 255, 255)
                    else -> Color.argb(18, 255, 255, 255)
                }
            }
            canvas.drawRoundRect(
                RectF(tableLeft + 14f, y, tableRight - 14f, y + rowHeight - 6f),
                10f, 10f, rowBg
            )

            val cy = y + 38f
            numPaint.color = if (s.rank <= 3) palette.accent else Color.WHITE
            canvas.drawText("#${s.rank}", tableLeft + 28f, cy, numPaint)

            val logoBmp = ImageCodec.base64ToBitmap(s.team.logoBase64)
            if (logoBmp != null) {
                drawCircularImage(canvas, logoBmp, tableLeft + 116f, y + 8f, 42f, palette.accent)
            } else {
                drawEmblemBadge(canvas, tableLeft + 116f, y + 8f, 42f, s.team.tag.ifBlank { s.team.name.take(2) }, palette)
            }

            rowText.typeface = Typeface.create(bodyTf, Typeface.BOLD)
            val crown = if (s.isChampion) "👑 " else ""
            canvas.drawText((crown + s.team.name).take(26), tableLeft + 174f, cy, rowText)

            numPaint.color = Color.parseColor("#D0D7EA")
            canvas.drawText(s.matchesPlayed.toString(), tableLeft + 650f, cy, numPaint)
            canvas.drawText(s.booyahs.toString(), tableLeft + 765f, cy, numPaint)
            canvas.drawText(s.totalKills.toString(), tableLeft + 900f, cy, numPaint)
            canvas.drawText(TournamentEngine.formatPoints(s.placementPoints), tableLeft + 1040f, cy, numPaint)

            numPaint.color = palette.accent
            canvas.drawText(TournamentEngine.formatPoints(s.totalPoints), tableLeft + 1195f, cy, numPaint)

            val rushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 18f
                typeface = Typeface.create(displayTf, Typeface.BOLD)
                color = when (s.championRushStatus) {
                    ChampionRushStatus.CHAMPION -> Color.parseColor("#FFD86B")
                    ChampionRushStatus.CHAMPION_RUSH_ACTIVE -> Color.parseColor("#10E88A")
                    ChampionRushStatus.TARGET_REACHED -> Color.parseColor("#00E5FF")
                    ChampionRushStatus.NOT_ELIGIBLE -> Color.parseColor("#8C95AD")
                }
            }
            canvas.drawText(s.championRushStatus.label, tableLeft + 1315f, cy, rushPaint)
            y += rowHeight
        }
    }

    private fun drawMatchResultBanner(
        canvas: Canvas,
        width: Int,
        height: Int,
        topY: Float,
        match: MatchRecord?,
        standings: List<TeamStanding>,
        palette: ThemePalette,
        displayTf: Typeface,
        bodyTf: Typeface,
        numTf: Typeface
    ) {
        val rect = RectF(72f, topY + 12f, width - 72f, height - 102f)
        drawGlassCard(canvas, rect, palette.cardBg, palette.accent)

        if (match == null) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.LTGRAY
                textSize = 34f
                typeface = bodyTf
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("No match result selected or recorded yet.", width / 2f, rect.centerY(), emptyPaint)
            return
        }

        val mTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent
            textSize = 38f
            typeface = Typeface.create(displayTf, Typeface.BOLD)
        }
        canvas.drawText(
            "MATCH #${match.matchNumber}  •  MAP: ${match.mapName.uppercase()}  •  BOOYAH: ${match.booyahTeamName.uppercase()}",
            rect.left + 44f, rect.top + 62f, mTitle
        )

        val logoByTeamId = standings.associate { it.team.id to it.team.logoBase64 }
        val sortedEntries = match.entries.sortedBy { it.placement }.take(8)
        var y = rect.top + 96f
        val rowH = 74f

        sortedEntries.forEach { entry ->
            val rBg = Paint().apply {
                color = if (entry.booyah) Color.argb(65, 245, 184, 46) else Color.argb(35, 255, 255, 255)
            }
            canvas.drawRoundRect(RectF(rect.left + 36f, y, rect.right - 36f, y + rowH - 10f), 12f, 12f, rBg)

            val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (entry.booyah) palette.accent else Color.WHITE
                textSize = 28f
                typeface = numTf
            }
            canvas.drawText("#${entry.placement}", rect.left + 58f, y + 42f, rankPaint)

            val logoBmp = ImageCodec.base64ToBitmap(logoByTeamId[entry.teamId])
            if (logoBmp != null) {
                drawCircularImage(canvas, logoBmp, rect.left + 150f, y + 10f, 44f, palette.accent)
            }

            val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 26f
                typeface = Typeface.create(bodyTf, Typeface.BOLD)
            }
            val booyahTag = if (entry.booyah) "  [BOOYAH]" else ""
            canvas.drawText(entry.teamName + booyahTag, rect.left + 214f, y + 42f, namePaint)

            val ptsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.secondaryNeon
                textSize = 24f
                typeface = numTf
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(
                "${entry.teamKills} KILLS  |  ${TournamentEngine.formatPoints(entry.totalPoints)} PTS",
                rect.right - 60f, y + 42f, ptsPaint
            )
            y += rowH
        }
    }

    private fun drawTournamentFinishedPoster(
        canvas: Canvas,
        width: Int,
        height: Int,
        topY: Float,
        tournament: Tournament,
        result: TournamentStandingsResult,
        palette: ThemePalette,
        displayTf: Typeface,
        bodyTf: Typeface,
        numTf: Typeface
    ) {
        val leftRect = RectF(64f, topY + 14f, width * 0.56f, height - 102f)
        val rightRect = RectF(width * 0.56f + 28f, topY + 14f, width - 64f, height - 102f)
        drawGlassCard(canvas, leftRect, palette.cardBg, palette.accent)
        drawGlassCard(canvas, rightRect, palette.cardBg, palette.secondaryNeon)

        val champ = result.championRush.championTeam ?: result.standings.firstOrNull()
        val cTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent
            textSize = 32f
            typeface = Typeface.create(displayTf, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("👑 OFFICIAL TOURNAMENT CHAMPION", leftRect.centerX(), leftRect.top + 58f, cTitle)

        if (champ != null) {
            val lSize = 180f
            val lx = leftRect.centerX() - lSize / 2f
            val ly = leftRect.top + 96f
            val bmp = ImageCodec.base64ToBitmap(champ.team.logoBase64)
            if (bmp != null) drawCircularImage(canvas, bmp, lx, ly, lSize, palette.accent)
            else drawEmblemBadge(canvas, lx, ly, lSize, champ.team.tag.ifBlank { champ.team.name.take(2) }, palette)

            val nPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 52f
                typeface = Typeface.create(displayTf, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(champ.team.name.uppercase(), leftRect.centerX(), ly + lSize + 64f, nPaint)

            val stats = listOf(
                "POINTS" to TournamentEngine.formatPoints(champ.totalPoints),
                "BOOYAHS" to champ.booyahs.toString(),
                "KILLS" to champ.totalKills.toString()
            )
            drawStatStrip(canvas, leftRect.left + 36f, leftRect.bottom - 160f, leftRect.width() - 72f, 120f, stats, palette.accent, numTf, bodyTf)
        }

        // Right card: MVP + Runner-ups + Tournament Summary
        val rTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.secondaryNeon
            textSize = 28f
            typeface = Typeface.create(displayTf, Typeface.BOLD)
        }
        canvas.drawText("TOURNAMENT MVP", rightRect.left + 36f, rightRect.top + 56f, rTitle)

        val mvp = result.mvpPlayer
        if (mvp != null) {
            val mvpName = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 38f
                typeface = Typeface.create(displayTf, Typeface.BOLD)
            }
            canvas.drawText("${mvp.playerName.uppercase()} (${mvp.totalKills} KILLS)", rightRect.left + 36f, rightRect.top + 108f, mvpName)
            val mvpSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#B5BED4")
                textSize = 22f
                typeface = bodyTf
            }
            canvas.drawText("${mvp.teamName} • ${String.format(Locale.US, "%.2f", mvp.averageKillsPerMatch)} Avg/Match", rightRect.left + 36f, rightRect.top + 144f, mvpSub)
        } else {
            val noMvp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; textSize = 24f; typeface = bodyTf }
            canvas.drawText("No MVP kills recorded", rightRect.left + 36f, rightRect.top + 104f, noMvp)
        }

        canvas.drawText("TOP 3 FINALISTS", rightRect.left + 36f, rightRect.top + 225f, rTitle)
        var py = rightRect.top + 275f
        val rowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 26f; typeface = bodyTf }
        result.top3.forEach { s ->
            val crown = if (s.isChampion) "👑 " else ""
            canvas.drawText(
                "#${s.rank}  $crown${s.team.name} — ${TournamentEngine.formatPoints(s.totalPoints)} pts (${s.booyahs} Booyahs)",
                rightRect.left + 36f, py, rowP
            )
            py += 54f
        }

        val summaryP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent
            textSize = 22f
            typeface = Typeface.create(numTf, Typeface.BOLD)
        }
        canvas.drawText(
            "MATCHES: ${result.matchesCompleted}/${tournament.maxMatches}   •   TOTAL KILLS: ${result.totalKillsTournament}",
            rightRect.left + 36f, rightRect.bottom - 48f, summaryP
        )
    }

    private fun drawStatStrip(
        canvas: Canvas,
        left: Float,
        top: Float,
        totalWidth: Float,
        height: Float,
        items: List<Pair<String, String>>,
        accentColor: Int,
        numTf: Typeface,
        bodyTf: Typeface
    ) {
        val gap = 18f
        val boxW = (totalWidth - gap * (items.size - 1)) / items.size
        items.forEachIndexed { idx, (label, value) ->
            val bx = left + idx * (boxW + gap)
            val boxRect = RectF(bx, top, bx + boxW, top + height)
            val boxBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B30A0C12") }
            val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = accentColor
                alpha = 160
            }
            canvas.drawRoundRect(boxRect, 14f, 14f, boxBg)
            canvas.drawRoundRect(boxRect, 14f, 14f, boxStroke)

            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 36f
                typeface = Typeface.create(numTf, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(value, boxRect.centerX(), boxRect.centerY() + 6f, valPaint)

            val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#B8C0D6")
                textSize = 16f
                typeface = Typeface.create(bodyTf, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.08f
            }
            canvas.drawText(label, boxRect.centerX(), boxRect.bottom - 18f, lblPaint)
        }
    }

    private fun drawGlassCard(canvas: Canvas, rect: RectF, fillColor: Int, strokeColor: Int) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = strokeColor
            alpha = 190
        }
        canvas.drawRoundRect(rect, 22f, 22f, bg)
        canvas.drawRoundRect(rect, 22f, 22f, stroke)
    }

    private fun drawCircularImage(
        canvas: Canvas,
        bitmap: Bitmap,
        x: Float,
        y: Float,
        size: Float,
        ringColor: Int
    ) {
        val scaled = Bitmap.createScaledBitmap(bitmap, size.toInt().coerceAtLeast(1), size.toInt().coerceAtLeast(1), true)
        val shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val matrix = android.graphics.Matrix()
        matrix.setTranslate(x, y)
        shader.setLocalMatrix(matrix)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
        val cx = x + size / 2f
        val cy = y + size / 2f
        canvas.drawCircle(cx, cy, size / 2f, paint)

        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = ringColor
        }
        canvas.drawCircle(cx, cy, size / 2f, ring)
    }

    private fun drawEmblemBadge(
        canvas: Canvas,
        x: Float,
        y: Float,
        size: Float,
        initials: String,
        palette: ThemePalette,
        ringColor: Int = palette.accent
    ) {
        val cx = x + size / 2f
        val cy = y + size / 2f
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(x, y, x + size, y + size, Color.parseColor("#1D2130"), Color.parseColor("#0B0D14"), Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(cx, cy, size / 2f, bg)
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = ringColor
        }
        canvas.drawCircle(cx, cy, size / 2f, ring)
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ringColor
            textSize = size * 0.34f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(initials.ifBlank { "FF" }, cx, cy + size * 0.12f, txt)
    }

    private fun drawGoldenCrown(canvas: Canvas, centerX: Float, baseY: Float, size: Float) {
        val path = Path().apply {
            moveTo(centerX - size, baseY)
            lineTo(centerX - size * 1.1f, baseY - size * 0.75f)
            lineTo(centerX - size * 0.45f, baseY - size * 0.3f)
            lineTo(centerX, baseY - size)
            lineTo(centerX + size * 0.45f, baseY - size * 0.3f)
            lineTo(centerX + size * 1.1f, baseY - size * 0.75f)
            lineTo(centerX + size, baseY)
            close()
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFD86B")
            style = Paint.Style.FILL
            setShadowLayer(8f, 0f, 2f, Color.BLACK)
        }
        canvas.drawPath(path, fill)
    }

    private fun drawFooter(
        canvas: Canvas,
        width: Int,
        height: Int,
        tournament: Tournament,
        palette: ThemePalette,
        bodyTf: Typeface
    ) {
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8C95AD")
            textSize = 20f
            typeface = bodyTf
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        val tagline = tournament.tagline.ifBlank { "THE ULTIMATE ESPORTS TOURNAMENT MANAGEMENT SYSTEM" }
        canvas.drawText(
            "FREE FIRE ESPORTS PRO  •  $tagline",
            width / 2f,
            height - 46f,
            footerPaint
        )
    }
}
