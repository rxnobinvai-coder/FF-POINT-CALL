package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AuditLog
import com.example.model.MatchRecord
import com.example.model.MatchTeamEntry
import com.example.model.PlayerKillEntry
import com.example.model.PlayerMember
import com.example.model.Team
import com.example.model.Tournament
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class TournamentRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun tournamentsCol(uid: String) =
        db.collection("users").document(uid).collection("tournaments")

    private fun teamsCol(uid: String, tournamentId: String) =
        tournamentsCol(uid).document(tournamentId).collection("teams")

    private fun matchesCol(uid: String, tournamentId: String) =
        tournamentsCol(uid).document(tournamentId).collection("matches")

    private fun auditCol(uid: String, tournamentId: String) =
        tournamentsCol(uid).document(tournamentId).collection("auditLogs")

    fun observeTournaments(userId: String): Flow<List<Tournament>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/tournaments"
        emitAll(
            tournamentsCol(userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTeams(userId: String, tournamentId: String): Flow<List<Team>> = flow {
        require(userId.isNotBlank() && tournamentId.isNotBlank())
        val path = "users/$userId/tournaments/$tournamentId/teams"
        emitAll(
            teamsCol(userId, tournamentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Team::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMatches(userId: String, tournamentId: String): Flow<List<MatchRecord>> = flow {
        require(userId.isNotBlank() && tournamentId.isNotBlank())
        val path = "users/$userId/tournaments/$tournamentId/matches"
        emitAll(
            matchesCol(userId, tournamentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.matchNumber }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAuditLogs(userId: String, tournamentId: String): Flow<List<AuditLog>> = flow {
        require(userId.isNotBlank() && tournamentId.isNotBlank())
        val path = "users/$userId/tournaments/$tournamentId/auditLogs"
        emitAll(
            auditCol(userId, tournamentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getTeamsAndMatchesOnce(tournamentId: String): Result<Pair<List<Team>, List<MatchRecord>>> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tournaments/$tournamentId"
        return try {
            val uid = requireUserId()
            require(tournamentId.isNotBlank())
            val teams = teamsCol(uid, tournamentId).get().await()
                .toObjects(Team::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.name.lowercase() }
            val matches = matchesCol(uid, tournamentId).get().await()
                .toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.matchNumber }
            Result.success(teams to matches)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun createTournament(tournament: Tournament): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tournaments"
        return try {
            val uid = requireUserId()
            val trimmedName = tournament.name.trim()
            require(trimmedName.isNotEmpty() && trimmedName.length <= 80) {
                "Tournament name must be 1-80 characters."
            }
            val ref = tournamentsCol(uid).document()
            docPath = ref.path
            val payload = tournamentCreateMap(uid, tournament.copy(name = trimmedName))
            ref.set(payload).await()
            appendAuditLogInternal(
                uid = uid,
                tournamentId = ref.id,
                action = "TOURNAMENT_CREATED",
                summary = "Created tournament '$trimmedName' (Target: ${tournament.targetPoints} pts, Max Matches: ${tournament.maxMatches})",
                matchNumber = null
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTournamentSettings(tournament: Tournament): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tournaments/${tournament.id}"
        return try {
            val uid = requireUserId()
            require(tournament.id.isNotBlank()) { "Tournament ID required." }
            val trimmedName = tournament.name.trim()
            require(trimmedName.isNotEmpty() && trimmedName.length <= 80) {
                "Tournament name must be 1-80 characters."
            }
            val ref = tournamentsCol(uid).document(tournament.id)
            docPath = ref.path
            val updates = mapOf<String, Any?>(
                "name" to trimmedName,
                "tagline" to tournament.tagline.trim().take(140),
                "logoBase64" to tournament.logoBase64,
                "maxTeams" to tournament.maxTeams.coerceIn(2L, 48L),
                "maxMatches" to tournament.maxMatches.coerceIn(1L, 50L),
                "killPointValue" to tournament.killPointValue.coerceIn(0.0, 10.0),
                "placementPoints" to tournament.placementPoints.take(48).ifEmpty { Tournament.DEFAULT_PLACEMENT_POINTS },
                "tieBreakerOrder" to tournament.tieBreakerOrder.take(6).ifEmpty { Tournament.DEFAULT_TIE_BREAKERS },
                "championRushEnabled" to tournament.championRushEnabled,
                "targetPoints" to tournament.targetPoints.coerceIn(1L, 1000L),
                "championRushStartMatch" to tournament.championRushStartMatch.coerceIn(1L, 50L),
                "sameMatchBooyahEligible" to tournament.sameMatchBooyahEligible,
                "fallbackChampionRule" to tournament.fallbackChampionRule,
                "mvpTieBreaker" to tournament.mvpTieBreaker,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Keep logoBase64 explicit null only if cleared, or omit if null on create; rules permit null
            ref.update(updates).await()
            appendAuditLogInternal(
                uid = uid,
                tournamentId = tournament.id,
                action = "SETTINGS_UPDATED",
                summary = "Updated rulebook & Champion Rush settings (Target ${tournament.targetPoints} pts, Kill ${tournament.killPointValue} pt)",
                matchNumber = null
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTournamentStatusAndChampion(
        tournamentId: String,
        status: String,
        championTeamId: String?,
        championLocked: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tournaments/$tournamentId"
        return try {
            val uid = requireUserId()
            require(tournamentId.isNotBlank())
            val ref = tournamentsCol(uid).document(tournamentId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to status,
                    "championTeamId" to championTeamId,
                    "championLocked" to championLocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTournamentBanner(tournament: Tournament): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tournaments/${tournament.id}"
        return try {
            val uid = requireUserId()
            require(tournament.id.isNotBlank())
            val ref = tournamentsCol(uid).document(tournament.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "bannerTheme" to tournament.bannerTheme,
                    "bannerFontStyle" to tournament.bannerFontStyle,
                    "bannerTextAlignment" to tournament.bannerTextAlignment,
                    "bannerLogoPosition" to tournament.bannerLogoPosition,
                    "bannerAccentHex" to tournament.bannerAccentHex,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun duplicateTournament(source: Tournament, sourceTeams: List<Team>): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tournaments"
        return try {
            val uid = requireUserId()
            val newTourneyRef = tournamentsCol(uid).document()
            docPath = newTourneyRef.path
            val copyName = ("${source.name} (Copy)").take(80)
            val batch = db.batch()
            batch.set(
                newTourneyRef,
                tournamentCreateMap(
                    uid,
                    source.copy(
                        name = copyName,
                        status = "ACTIVE",
                        championTeamId = null,
                        championLocked = false
                    )
                )
            )
            sourceTeams.forEach { team ->
                val teamRef = teamsCol(uid, newTourneyRef.id).document()
                batch.set(teamRef, teamCreateMap(uid, newTourneyRef.id, team))
            }
            val logRef = auditCol(uid, newTourneyRef.id).document()
            batch.set(
                logRef,
                mapOf(
                    "userId" to uid,
                    "tournamentId" to newTourneyRef.id,
                    "action" to "TOURNAMENT_CREATED",
                    "summary" to "Duplicated from '${source.name}' with ${sourceTeams.size} teams",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(newTourneyRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTournament(tournamentId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tournaments/$tournamentId"
        return try {
            val uid = requireUserId()
            require(tournamentId.isNotBlank())
            val tRef = tournamentsCol(uid).document(tournamentId)
            docPath = tRef.path

            val teamDocs = teamsCol(uid, tournamentId).get().await().documents
            val matchDocs = matchesCol(uid, tournamentId).get().await().documents
            val logDocs = auditCol(uid, tournamentId).get().await().documents
            val allRefs = (teamDocs + matchDocs + logDocs).map { it.reference } + tRef

            allRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTeam(tournamentId: String, team: Team): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tournaments/$tournamentId/teams"
        return try {
            val uid = requireUserId()
            require(tournamentId.isNotBlank())
            val trimmedName = team.name.trim()
            require(trimmedName.isNotEmpty() && trimmedName.length <= 60) {
                "Team name must be 1-60 characters."
            }
            val cleanPlayers = team.players.take(5).mapIndexed { idx, p ->
                mapOf(
                    "playerId" to p.playerId.ifBlank { "p_${idx + 1}" },
                    "name" to p.name.trim().take(40),
                    "role" to if (p.role == "SUB") "SUB" else "MAIN",
                    "photoBase64" to p.photoBase64
                ).filterValues { it != null }
            }

            if (team.id.isBlank()) {
                val ref = teamsCol(uid, tournamentId).document()
                docPath = ref.path
                val payload = mapOf(
                    "userId" to uid,
                    "tournamentId" to tournamentId,
                    "name" to trimmedName,
                    "tag" to team.tag.trim().uppercase().take(10),
                    "logoBase64" to team.logoBase64,
                    "players" to cleanPlayers,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
                appendAuditLogInternal(
                    uid, tournamentId, "TEAM_ADDED",
                    "Registered team '$trimmedName' (${cleanPlayers.size} players)", null
                )
                Result.success(ref.id)
            } else {
                val ref = teamsCol(uid, tournamentId).document(team.id)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "name" to trimmedName,
                        "tag" to team.tag.trim().uppercase().take(10),
                        "logoBase64" to team.logoBase64,
                        "players" to cleanPlayers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                appendAuditLogInternal(
                    uid, tournamentId, "TEAM_UPDATED",
                    "Updated roster/logo for '$trimmedName'", null
                )
                Result.success(team.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTeam(tournamentId: String, teamId: String, teamName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tournaments/$tournamentId/teams/$teamId"
        return try {
            val uid = requireUserId()
            require(tournamentId.isNotBlank() && teamId.isNotBlank())
            val ref = teamsCol(uid, tournamentId).document(teamId)
            docPath = ref.path
            ref.delete().await()
            appendAuditLogInternal(
                uid, tournamentId, "TEAM_DELETED",
                "Removed team '$teamName'", null
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveMatch(
        tournamentId: String,
        match: MatchRecord,
        existingMatches: List<MatchRecord>
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tournaments/$tournamentId/matches"
        return try {
            val uid = requireUserId()
            require(tournamentId.isNotBlank())
            require(match.matchNumber in 1L..100L) { "Match number must be between 1 and 100." }

            // Duplicate match prevention
            val duplicate = existingMatches.firstOrNull {
                it.matchNumber == match.matchNumber && it.id != match.id
            }
            require(duplicate == null) {
                "Match #${match.matchNumber} already exists. Edit Match #${match.matchNumber} in Match History instead."
            }

            val entriesMaps = match.entries.take(48).map { e ->
                mapOf(
                    "teamId" to e.teamId,
                    "teamName" to e.teamName.take(60),
                    "placement" to e.placement,
                    "teamKills" to e.teamKills,
                    "placementPoints" to e.placementPoints,
                    "killPoints" to e.killPoints,
                    "totalPoints" to e.totalPoints,
                    "booyah" to e.booyah,
                    "playerKills" to e.playerKills.map { pk ->
                        mapOf(
                            "playerId" to pk.playerId,
                            "playerName" to pk.playerName.take(40),
                            "kills" to pk.kills
                        )
                    }
                )
            }

            if (match.id.isBlank()) {
                val ref = matchesCol(uid, tournamentId).document()
                docPath = ref.path
                val payload = mapOf(
                    "userId" to uid,
                    "tournamentId" to tournamentId,
                    "matchNumber" to match.matchNumber,
                    "mapName" to match.mapName.ifBlank { "Bermuda" }.take(40),
                    "sourceType" to match.sourceType,
                    "screenshotCount" to match.screenshotCount.coerceIn(0L, 20L),
                    "booyahTeamId" to match.booyahTeamId,
                    "booyahTeamName" to match.booyahTeamName.take(60),
                    "entries" to entriesMaps,
                    "championRushEvents" to match.championRushEvents.take(50),
                    "notes" to match.notes.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
                val actionName = if (match.sourceType == "AI_OCR") "OCR_CONFIRMED" else "MATCH_CREATED"
                appendAuditLogInternal(
                    uid, tournamentId, actionName,
                    "Saved Match #${match.matchNumber} (${match.mapName}) — Booyah: ${match.booyahTeamName.ifBlank { "N/A" }} (${entriesMaps.size} teams)",
                    match.matchNumber
                )
                Result.success(ref.id)
            } else {
                val ref = matchesCol(uid, tournamentId).document(match.id)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "matchNumber" to match.matchNumber,
                        "mapName" to match.mapName.ifBlank { "Bermuda" }.take(40),
                        "sourceType" to match.sourceType,
                        "screenshotCount" to match.screenshotCount.coerceIn(0L, 20L),
                        "booyahTeamId" to match.booyahTeamId,
                        "booyahTeamName" to match.booyahTeamName.take(60),
                        "entries" to entriesMaps,
                        "championRushEvents" to match.championRushEvents.take(50),
                        "notes" to match.notes.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                appendAuditLogInternal(
                    uid, tournamentId, "MATCH_UPDATED",
                    "Edited Match #${match.matchNumber} (${match.mapName}) — Booyah: ${match.booyahTeamName.ifBlank { "N/A" }}",
                    match.matchNumber
                )
                Result.success(match.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMatch(tournamentId: String, match: MatchRecord): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tournaments/$tournamentId/matches/${match.id}"
        return try {
            val uid = requireUserId()
            require(tournamentId.isNotBlank() && match.id.isNotBlank())
            val ref = matchesCol(uid, tournamentId).document(match.id)
            docPath = ref.path
            ref.delete().await()
            appendAuditLogInternal(
                uid, tournamentId, "MATCH_DELETED",
                "Deleted Match #${match.matchNumber} (${match.mapName}) and recalculated standings",
                match.matchNumber
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun logAuditEvent(
        tournamentId: String,
        action: String,
        summary: String,
        matchNumber: Long? = null
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            appendAuditLogInternal(uid, tournamentId, action, summary, matchNumber)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/tournaments/$tournamentId/auditLogs")
            Result.failure(e)
        }
    }

    fun buildBackupJson(
        tournament: Tournament,
        teams: List<Team>,
        matches: List<MatchRecord>
    ): String {
        val root = JSONObject()
        root.put("backupVersion", 1)
        val tObj = JSONObject().apply {
            put("name", tournament.name)
            put("tagline", tournament.tagline)
            put("status", tournament.status)
            put("logoBase64", tournament.logoBase64 ?: JSONObject.NULL)
            put("maxTeams", tournament.maxTeams)
            put("maxMatches", tournament.maxMatches)
            put("killPointValue", tournament.killPointValue)
            put("placementPoints", JSONArray(tournament.placementPoints))
            put("tieBreakerOrder", JSONArray(tournament.tieBreakerOrder))
            put("championRushEnabled", tournament.championRushEnabled)
            put("targetPoints", tournament.targetPoints)
            put("championRushStartMatch", tournament.championRushStartMatch)
            put("sameMatchBooyahEligible", tournament.sameMatchBooyahEligible)
            put("fallbackChampionRule", tournament.fallbackChampionRule)
            put("mvpTieBreaker", tournament.mvpTieBreaker)
            put("bannerTheme", tournament.bannerTheme)
            put("bannerFontStyle", tournament.bannerFontStyle)
            put("bannerTextAlignment", tournament.bannerTextAlignment)
            put("bannerLogoPosition", tournament.bannerLogoPosition)
            put("bannerAccentHex", tournament.bannerAccentHex)
        }
        root.put("tournament", tObj)

        val teamsArr = JSONArray()
        teams.forEach { team ->
            val playersArr = JSONArray()
            team.players.forEach { p ->
                playersArr.put(
                    JSONObject().apply {
                        put("playerId", p.playerId)
                        put("name", p.name)
                        put("role", p.role)
                        put("photoBase64", p.photoBase64 ?: JSONObject.NULL)
                    }
                )
            }
            teamsArr.put(
                JSONObject().apply {
                    put("oldId", team.id)
                    put("name", team.name)
                    put("tag", team.tag)
                    put("logoBase64", team.logoBase64 ?: JSONObject.NULL)
                    put("players", playersArr)
                }
            )
        }
        root.put("teams", teamsArr)

        val matchesArr = JSONArray()
        matches.forEach { m ->
            val entriesArr = JSONArray()
            m.entries.forEach { e ->
                val pkArr = JSONArray()
                e.playerKills.forEach { pk ->
                    pkArr.put(
                        JSONObject().apply {
                            put("playerId", pk.playerId)
                            put("playerName", pk.playerName)
                            put("kills", pk.kills)
                        }
                    )
                }
                entriesArr.put(
                    JSONObject().apply {
                        put("teamId", e.teamId)
                        put("teamName", e.teamName)
                        put("placement", e.placement)
                        put("teamKills", e.teamKills)
                        put("placementPoints", e.placementPoints)
                        put("killPoints", e.killPoints)
                        put("totalPoints", e.totalPoints)
                        put("booyah", e.booyah)
                        put("playerKills", pkArr)
                    }
                )
            }
            matchesArr.put(
                JSONObject().apply {
                    put("matchNumber", m.matchNumber)
                    put("mapName", m.mapName)
                    put("sourceType", m.sourceType)
                    put("screenshotCount", m.screenshotCount)
                    put("booyahTeamId", m.booyahTeamId ?: JSONObject.NULL)
                    put("booyahTeamName", m.booyahTeamName)
                    put("notes", m.notes)
                    put("championRushEvents", JSONArray(m.championRushEvents))
                    put("entries", entriesArr)
                }
            )
        }
        root.put("matches", matchesArr)
        return root.toString(2)
    }

    suspend fun restoreTournamentFromBackupJson(jsonString: String): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tournaments"
        return try {
            val uid = requireUserId()
            val root = JSONObject(jsonString)
            val tObj = root.getJSONObject("tournament")

            val pList = mutableListOf<Long>()
            val pArr = tObj.optJSONArray("placementPoints")
            if (pArr != null) {
                for (i in 0 until pArr.length()) pList.add(pArr.getLong(i))
            }
            val tbList = mutableListOf<String>()
            val tbArr = tObj.optJSONArray("tieBreakerOrder")
            if (tbArr != null) {
                for (i in 0 until tbArr.length()) tbList.add(tbArr.getString(i))
            }

            val restoredTourney = Tournament(
                name = (tObj.getString("name") + " (Restored)").take(80),
                tagline = tObj.optString("tagline", ""),
                status = "ACTIVE",
                logoBase64 = tObj.optString("logoBase64").takeIf { it.isNotBlank() && it != "null" },
                maxTeams = tObj.optLong("maxTeams", 12L),
                maxMatches = tObj.optLong("maxMatches", 6L),
                killPointValue = tObj.optDouble("killPointValue", 1.0),
                placementPoints = pList.ifEmpty { Tournament.DEFAULT_PLACEMENT_POINTS },
                tieBreakerOrder = tbList.ifEmpty { Tournament.DEFAULT_TIE_BREAKERS },
                championRushEnabled = tObj.optBoolean("championRushEnabled", true),
                targetPoints = tObj.optLong("targetPoints", 80L),
                championRushStartMatch = tObj.optLong("championRushStartMatch", 1L),
                sameMatchBooyahEligible = tObj.optBoolean("sameMatchBooyahEligible", false),
                fallbackChampionRule = tObj.optString("fallbackChampionRule", "HIGHEST_POINTS"),
                mvpTieBreaker = tObj.optString("mvpTieBreaker", "HIGHEST_AVG_KILLS"),
                bannerTheme = tObj.optString("bannerTheme", "OBSIDIAN_GOLD"),
                bannerFontStyle = tObj.optString("bannerFontStyle", "ESPORTS_BOLD"),
                bannerTextAlignment = tObj.optString("bannerTextAlignment", "CENTER"),
                bannerLogoPosition = tObj.optString("bannerLogoPosition", "TOP_LEFT"),
                bannerAccentHex = tObj.optString("bannerAccentHex", "#F5B82E")
            )

            val newTourneyRef = tournamentsCol(uid).document()
            docPath = newTourneyRef.path
            val batch = db.batch()
            batch.set(newTourneyRef, tournamentCreateMap(uid, restoredTourney))

            val oldToNewTeamId = mutableMapOf<String, String>()
            val teamsArr = root.optJSONArray("teams") ?: JSONArray()
            for (i in 0 until teamsArr.length()) {
                val to = teamsArr.getJSONObject(i)
                val oldId = to.optString("oldId", "")
                val pMembers = mutableListOf<PlayerMember>()
                val playersArr = to.optJSONArray("players") ?: JSONArray()
                for (j in 0 until playersArr.length()) {
                    val po = playersArr.getJSONObject(j)
                    pMembers.add(
                        PlayerMember(
                            playerId = po.optString("playerId", "p_${j + 1}"),
                            name = po.optString("name", ""),
                            role = po.optString("role", "MAIN"),
                            photoBase64 = po.optString("photoBase64").takeIf { it.isNotBlank() && it != "null" }
                        )
                    )
                }
                val newTeamRef = teamsCol(uid, newTourneyRef.id).document()
                if (oldId.isNotBlank()) oldToNewTeamId[oldId] = newTeamRef.id
                batch.set(
                    newTeamRef,
                    teamCreateMap(
                        uid,
                        newTourneyRef.id,
                        Team(
                            name = to.getString("name"),
                            tag = to.optString("tag", ""),
                            logoBase64 = to.optString("logoBase64").takeIf { it.isNotBlank() && it != "null" },
                            players = pMembers
                        )
                    )
                )
            }

            val matchesArr = root.optJSONArray("matches") ?: JSONArray()
            for (i in 0 until matchesArr.length()) {
                val mo = matchesArr.getJSONObject(i)
                val entriesArr = mo.optJSONArray("entries") ?: JSONArray()
                val mappedEntries = mutableListOf<Map<String, Any>>()
                for (j in 0 until entriesArr.length()) {
                    val eo = entriesArr.getJSONObject(j)
                    val oldTid = eo.optString("teamId", "")
                    val newTid = oldToNewTeamId[oldTid] ?: oldTid
                    val pkArr = eo.optJSONArray("playerKills") ?: JSONArray()
                    val mappedPks = mutableListOf<Map<String, Any>>()
                    for (k in 0 until pkArr.length()) {
                        val pko = pkArr.getJSONObject(k)
                        mappedPks.add(
                            mapOf(
                                "playerId" to pko.optString("playerId", ""),
                                "playerName" to pko.optString("playerName", ""),
                                "kills" to pko.optLong("kills", 0L)
                            )
                        )
                    }
                    mappedEntries.add(
                        mapOf(
                            "teamId" to newTid,
                            "teamName" to eo.optString("teamName", ""),
                            "placement" to eo.optLong("placement", 1L),
                            "teamKills" to eo.optLong("teamKills", 0L),
                            "placementPoints" to eo.optDouble("placementPoints", 0.0),
                            "killPoints" to eo.optDouble("killPoints", 0.0),
                            "totalPoints" to eo.optDouble("totalPoints", 0.0),
                            "booyah" to eo.optBoolean("booyah", false),
                            "playerKills" to mappedPks
                        )
                    )
                }
                val oldBooyahId = mo.optString("booyahTeamId").takeIf { it.isNotBlank() && it != "null" }
                val newBooyahId = oldBooyahId?.let { oldToNewTeamId[it] ?: it }
                val events = mutableListOf<String>()
                val evArr = mo.optJSONArray("championRushEvents") ?: JSONArray()
                for (eIdx in 0 until evArr.length()) events.add(evArr.getString(eIdx))

                val matchRef = matchesCol(uid, newTourneyRef.id).document()
                batch.set(
                    matchRef,
                    mapOf(
                        "userId" to uid,
                        "tournamentId" to newTourneyRef.id,
                        "matchNumber" to mo.optLong("matchNumber", (i + 1).toLong()),
                        "mapName" to mo.optString("mapName", "Bermuda"),
                        "sourceType" to mo.optString("sourceType", "MANUAL"),
                        "screenshotCount" to mo.optLong("screenshotCount", 0L),
                        "booyahTeamId" to newBooyahId,
                        "booyahTeamName" to mo.optString("booyahTeamName", ""),
                        "entries" to mappedEntries,
                        "championRushEvents" to events,
                        "notes" to mo.optString("notes", ""),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                )
            }

            val logRef = auditCol(uid, newTourneyRef.id).document()
            batch.set(
                logRef,
                mapOf(
                    "userId" to uid,
                    "tournamentId" to newTourneyRef.id,
                    "action" to "TOURNAMENT_RESTORED",
                    "summary" to "Restored tournament backup with ${teamsArr.length()} teams and ${matchesArr.length()} matches",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(newTourneyRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun appendAuditLogInternal(
        uid: String,
        tournamentId: String,
        action: String,
        summary: String,
        matchNumber: Long?
    ) {
        val logRef = auditCol(uid, tournamentId).document()
        val payload = mapOf(
            "userId" to uid,
            "tournamentId" to tournamentId,
            "action" to action.take(40),
            "summary" to summary.take(300),
            "matchNumber" to matchNumber,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        logRef.set(payload).await()
    }

    private fun tournamentCreateMap(uid: String, t: Tournament): Map<String, Any> {
        return mapOf(
            "userId" to uid,
            "name" to t.name.trim().take(80),
            "tagline" to t.tagline.trim().take(140),
            "status" to t.status,
            "logoBase64" to t.logoBase64,
            "maxTeams" to t.maxTeams.coerceIn(2L, 48L),
            "maxMatches" to t.maxMatches.coerceIn(1L, 50L),
            "killPointValue" to t.killPointValue.coerceIn(0.0, 10.0),
            "placementPoints" to t.placementPoints.take(48).ifEmpty { Tournament.DEFAULT_PLACEMENT_POINTS },
            "tieBreakerOrder" to t.tieBreakerOrder.take(6).ifEmpty { Tournament.DEFAULT_TIE_BREAKERS },
            "championRushEnabled" to t.championRushEnabled,
            "targetPoints" to t.targetPoints.coerceIn(1L, 1000L),
            "championRushStartMatch" to t.championRushStartMatch.coerceIn(1L, 50L),
            "sameMatchBooyahEligible" to t.sameMatchBooyahEligible,
            "fallbackChampionRule" to t.fallbackChampionRule,
            "mvpTieBreaker" to t.mvpTieBreaker,
            "championTeamId" to t.championTeamId,
            "championLocked" to t.championLocked,
            "bannerTheme" to t.bannerTheme,
            "bannerFontStyle" to t.bannerFontStyle,
            "bannerTextAlignment" to t.bannerTextAlignment,
            "bannerLogoPosition" to t.bannerLogoPosition,
            "bannerAccentHex" to t.bannerAccentHex,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }

    private fun teamCreateMap(uid: String, tournamentId: String, team: Team): Map<String, Any> {
        val cleanPlayers = team.players.take(5).mapIndexed { idx, p ->
            mapOf(
                "playerId" to p.playerId.ifBlank { "p_${idx + 1}" },
                "name" to p.name.trim().take(40),
                "role" to if (p.role == "SUB") "SUB" else "MAIN",
                "photoBase64" to p.photoBase64
            ).filterValues { it != null }
        }
        return mapOf(
            "userId" to uid,
            "tournamentId" to tournamentId,
            "name" to team.name.trim().take(60),
            "tag" to team.tag.trim().uppercase().take(10),
            "logoBase64" to team.logoBase64,
            "players" to cleanPlayers,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}
