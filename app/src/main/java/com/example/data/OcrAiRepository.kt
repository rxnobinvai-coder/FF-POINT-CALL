package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.OcrMatchDraft
import com.example.model.OcrPlayerDraft
import com.example.model.OcrTeamDraft
import com.example.model.Team
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import com.google.firebase.ai.type.thinkingConfig as aiThinkingConfig

private const val TAG = "OcrAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class OcrAiRepository {

    private val ocrSchema = Schema.obj(
        properties = mapOf(
            "mapName" to Schema.string(description = "Detected Free Fire map name if visible, e.g. Bermuda, Purgatory, Kalahari, NeXTerra, Alpine, or Unknown"),
            "warnings" to Schema.array(
                items = Schema.string(),
                description = "Any global OCR uncertainty notes such as cropped scoreboard, blurry numbers, or missing teams"
            ),
            "teams" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "detectedTeamName" to Schema.string(description = "Exact team name or tag read from the screenshot"),
                        "placement" to Schema.integer(description = "Placement rank 1-12+ (1 for Booyah winner). Use 0 if unreadable."),
                        "totalKills" to Schema.integer(description = "Total team eliminations. Use -1 if unreadable."),
                        "booyah" to Schema.boolean(description = "True if placement is 1 or Booyah crown/badge is visible"),
                        "uncertain" to Schema.boolean(description = "True if any number or name for this team was blurry, partially occluded, or ambiguous"),
                        "uncertaintyReason" to Schema.string(description = "Short explanation if uncertain is true, otherwise empty string"),
                        "players" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "detectedName" to Schema.string(description = "Player IGN read from screenshot"),
                                    "kills" to Schema.integer(description = "Individual player kills, or -1 if unreadable"),
                                    "uncertain" to Schema.boolean(description = "True if player name or kill count is uncertain")
                                )
                            ),
                            description = "Individual player lines belonging to this team if visible on the screenshot"
                        )
                    )
                ),
                description = "List of team rows extracted across all uploaded screenshots"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = ocrSchema
        maxOutputTokens = 8192
        thinkingConfig = aiThinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary OCR model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary OCR model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun analyzeMatchScreenshots(
        screenshots: List<Bitmap>,
        registeredTeams: List<Team>,
        matchNumber: Int
    ): Result<OcrMatchDraft> {
        if (screenshots.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one match screenshot."))
        }
        return try {
            val rosterHint = if (registeredTeams.isEmpty()) {
                "No teams are pre-registered yet."
            } else {
                registeredTeams.joinToString("\n") { t ->
                    val playersText = t.players.joinToString(", ") { it.name }
                    "- Team: ${t.name} (Tag: ${t.tag.ifBlank { "none" }}) | Players: $playersText"
                }
            }

            val promptText = """
                You are a precision Free Fire Esports match scoreboard OCR extractor.
                Analyze the attached ${screenshots.size} Free Fire match result screenshot(s) for Match #$matchNumber.
                Multiple screenshots may show different pages/scroll sections of the same match leaderboard or individual squad breakdown screens; merge duplicate team entries carefully if they appear across overlapping screenshots.

                CRITICAL ACCURACY RULES:
                1. NEVER invent, guess, or fabricate missing statistics.
                2. If a team's totalKills or a player's kills or placement is NOT visible or is unreadable, set kills/totalKills to -1 (or placement to 0) and set uncertain = true with a clear uncertaintyReason.
                3. Match team names and player names closely against the Registered Tournament Roster below when spellings are similar or contain clan tags/symbols, while keeping detectedTeamName as the raw text you see.
                4. Identify the Booyah winner (rank #1 or BOOYAH badge).

                Registered Tournament Roster:
                $rosterHint
            """.trimIndent()

            val promptContent = content {
                text(promptText)
                screenshots.forEach { bmp ->
                    image(bmp)
                }
            }

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI OCR returned an empty response."))
            }

            val parsed = parseAndMatchOcrJson(
                jsonString = jsonString,
                registeredTeams = registeredTeams,
                matchNumber = matchNumber,
                screenshotCount = screenshots.size
            )
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Screenshot OCR timed out after fallback", e)
            Result.failure(Exception("AI recognition timed out. Try fewer or clearer screenshots."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Screenshot OCR failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Screenshot recognition failed."))
        }
    }

    private fun parseAndMatchOcrJson(
        jsonString: String,
        registeredTeams: List<Team>,
        matchNumber: Int,
        screenshotCount: Int
    ): OcrMatchDraft {
        val root = JSONObject(jsonString)
        val mapName = root.optString("mapName", "Bermuda").ifBlank { "Bermuda" }
        val warningsArr = root.optJSONArray("warnings")
        val warnings = mutableListOf<String>()
        if (warningsArr != null) {
            for (i in 0 until warningsArr.length()) {
                val w = warningsArr.optString(i)
                if (w.isNotBlank()) warnings.add(w)
            }
        }

        val teamsArr = root.optJSONArray("teams")
        val teamDrafts = mutableListOf<OcrTeamDraft>()
        if (teamsArr != null) {
            for (i in 0 until teamsArr.length()) {
                val tObj = teamsArr.getJSONObject(i)
                val detectedName = tObj.optString("detectedTeamName", "").trim()
                val rawPlacement = tObj.optInt("placement", 0)
                val rawKills = tObj.optInt("totalKills", -1)
                val booyah = tObj.optBoolean("booyah", rawPlacement == 1)
                var uncertain = tObj.optBoolean("uncertain", false)
                val reasons = mutableListOf<String>()
                val rawReason = tObj.optString("uncertaintyReason", "").trim()
                if (rawReason.isNotBlank()) reasons.add(rawReason)

                val matchedTeam = findBestTeamMatch(detectedName, registeredTeams)
                if (matchedTeam == null && registeredTeams.isNotEmpty()) {
                    uncertain = true
                    reasons.add("Unmatched team name — select registered squad")
                }
                if (rawPlacement <= 0) {
                    uncertain = true
                    reasons.add("Placement missing")
                }
                if (rawKills < 0) {
                    uncertain = true
                    reasons.add("Team kills unreadable")
                }

                val playersArr = tObj.optJSONArray("players")
                val playerDrafts = mutableListOf<OcrPlayerDraft>()
                if (playersArr != null) {
                    for (j in 0 until playersArr.length()) {
                        val pObj = playersArr.getJSONObject(j)
                        val pDetected = pObj.optString("detectedName", "").trim()
                        val pKills = pObj.optInt("kills", -1)
                        var pUncertain = pObj.optBoolean("uncertain", false) || pKills < 0
                        val matchedPlayer = matchedTeam?.players?.let { roster ->
                            findBestPlayerMatch(pDetected, roster)
                        }
                        if (matchedPlayer == null && matchedTeam != null && matchedTeam.players.isNotEmpty()) {
                            pUncertain = true
                        }
                        playerDrafts.add(
                            OcrPlayerDraft(
                                detectedName = pDetected,
                                matchedPlayerId = matchedPlayer?.playerId,
                                matchedPlayerName = matchedPlayer?.name ?: pDetected,
                                kills = pKills.coerceAtLeast(0),
                                uncertain = pUncertain
                            )
                        )
                    }
                }

                // Never invent kills: if team kills was -1 but player kills exist, keep 0 until admin confirms & highlight uncertain
                val safeKills = rawKills.coerceAtLeast(0)
                teamDrafts.add(
                    OcrTeamDraft(
                        detectedTeamName = detectedName.ifBlank { "Team #${i + 1}" },
                        matchedTeamId = matchedTeam?.id,
                        matchedTeamName = matchedTeam?.name ?: detectedName.ifBlank { "Unmatched Team" },
                        placement = rawPlacement.coerceAtLeast(1),
                        totalKills = safeKills,
                        booyah = booyah,
                        uncertain = uncertain,
                        uncertaintyReason = reasons.distinct().joinToString(" • "),
                        players = playerDrafts
                    )
                )
            }
        }

        return OcrMatchDraft(
            matchNumber = matchNumber,
            mapName = mapName,
            screenshotCount = screenshotCount,
            teams = teamDrafts.sortedBy { it.placement },
            warnings = warnings
        )
    }

    private fun findBestTeamMatch(detected: String, teams: List<Team>): Team? {
        if (detected.isBlank() || teams.isEmpty()) return null
        val norm = normalize(detected)
        // Exact name or tag match
        teams.firstOrNull {
            normalize(it.name) == norm || (it.tag.isNotBlank() && normalize(it.tag) == norm)
        }?.let { return it }

        // Substring match
        teams.firstOrNull {
            val n = normalize(it.name)
            n.isNotBlank() && (norm.contains(n) || n.contains(norm))
        }?.let { return it }

        // Similarity match
        val best = teams.maxByOrNull { similarity(norm, normalize(it.name)) }
        return if (best != null && similarity(norm, normalize(best.name)) >= 0.55) best else null
    }

    private fun findBestPlayerMatch(
        detected: String,
        players: List<com.example.model.PlayerMember>
    ): com.example.model.PlayerMember? {
        if (detected.isBlank() || players.isEmpty()) return null
        val norm = normalize(detected)
        players.firstOrNull { normalize(it.name) == norm }?.let { return it }
        players.firstOrNull {
            val n = normalize(it.name)
            n.isNotBlank() && (norm.contains(n) || n.contains(norm))
        }?.let { return it }
        val best = players.maxByOrNull { similarity(norm, normalize(it.name)) }
        return if (best != null && similarity(norm, normalize(best.name)) >= 0.55) best else null
    }

    private fun normalize(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9]"), "")

    private fun similarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val maxLen = maxOf(a.length, b.length)
        val dist = levenshtein(a, b)
        return 1.0 - (dist.toDouble() / maxLen.toDouble())
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[a.length][b.length]
    }
}
