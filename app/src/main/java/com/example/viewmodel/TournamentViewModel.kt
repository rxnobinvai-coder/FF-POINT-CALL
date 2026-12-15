package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.OcrAiRepository
import com.example.data.TournamentRepository
import com.example.engine.TournamentEngine
import com.example.model.AuditLog
import com.example.model.MatchRecord
import com.example.model.MatchTeamEntry
import com.example.model.OcrMatchDraft
import com.example.model.PlayerKillEntry
import com.example.model.Team
import com.example.model.Tournament
import com.example.model.TournamentStandingsResult
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface OcrScanState {
    data object Idle : OcrScanState
    data object Scanning : OcrScanState
    data class ReviewReady(val draft: OcrMatchDraft) : OcrScanState
    data class Error(val message: String) : OcrScanState
}

@OptIn(ExperimentalCoroutinesApi::class)
class TournamentViewModel(
    private val repository: TournamentRepository,
    private val ocrRepository: OcrAiRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedTournamentId = MutableStateFlow<String?>(null)
    val selectedTournamentId: StateFlow<String?> = _selectedTournamentId.asStateFlow()

    private val _ocrState = MutableStateFlow<OcrScanState>(OcrScanState.Idle)
    val ocrState: StateFlow<OcrScanState> = _ocrState.asStateFlow()

    private val _snackMessage = MutableStateFlow<String?>(null)
    val snackMessage: StateFlow<String?> = _snackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val tournamentsState: StateFlow<UiState<List<Tournament>>> =
        repository.observeTournaments(currentUserId)
            .map<List<Tournament>, UiState<List<Tournament>>> { list ->
                val currentSel = _selectedTournamentId.value
                if (currentSel == null || list.none { it.id == currentSel }) {
                    val preferred = list.firstOrNull { it.status == "ACTIVE" } ?: list.firstOrNull()
                    if (preferred != null) {
                        _selectedTournamentId.value = preferred.id
                    } else {
                        _selectedTournamentId.value = null
                    }
                }
                UiState.Success(list)
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Error observing tournaments", root)
                emit(UiState.Error(root.message ?: "Failed to load tournaments."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val activeTournament: StateFlow<Tournament?> = combine(
        tournamentsState,
        _selectedTournamentId
    ) { state, selectedId ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val teamsState: StateFlow<List<Team>> = _selectedTournamentId
        .flatMapLatest { tId ->
            if (tId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeTeams(currentUserId, tId)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing teams", fsErr ?: error)
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val matchesState: StateFlow<List<MatchRecord>> = _selectedTournamentId
        .flatMapLatest { tId ->
            if (tId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMatches(currentUserId, tId)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing matches", fsErr ?: error)
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogsState: StateFlow<List<AuditLog>> = _selectedTournamentId
        .flatMapLatest { tId ->
            if (tId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeAuditLogs(currentUserId, tId)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing audit logs", fsErr ?: error)
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val standingsResult: StateFlow<TournamentStandingsResult?> = combine(
        activeTournament,
        teamsState,
        matchesState
    ) { tournament, teams, matches ->
        tournament?.let { TournamentEngine.computeStandings(it, teams, matches) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    fun selectTournament(tournamentId: String) {
        _selectedTournamentId.value = tournamentId
        _ocrState.value = OcrScanState.Idle
    }

    fun clearSnackMessage() {
        _snackMessage.value = null
    }

    fun postMessage(msg: String) {
        _snackMessage.value = msg
    }

    // --- TOURNAMENT CRUD ---

    fun createTournament(tournament: Tournament) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createTournament(tournament)
            _isBusy.value = false
            res.onSuccess { newId ->
                _selectedTournamentId.value = newId
                _snackMessage.value = "Tournament '${tournament.name}' created!"
            }.onFailure {
                _snackMessage.value = it.localizedMessage ?: "Failed to create tournament."
            }
        }
    }

    fun updateTournamentSettings(tournament: Tournament) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateTournamentSettings(tournament)
            _isBusy.value = false
            res.onSuccess {
                _snackMessage.value = "Settings updated & standings recalculated."
            }.onFailure {
                _snackMessage.value = it.localizedMessage ?: "Failed to update tournament."
            }
        }
    }

    fun updateTournamentStatus(tournament: Tournament, newStatus: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateTournamentStatusAndChampion(
                tournamentId = tournament.id,
                status = newStatus,
                championTeamId = tournament.championTeamId,
                championLocked = tournament.championLocked
            )
            _isBusy.value = false
            res.onSuccess {
                repository.logAuditEvent(
                    tournament.id,
                    "STATUS_CHANGED",
                    "Changed tournament status to $newStatus"
                )
                _snackMessage.value = "Tournament marked as $newStatus."
            }.onFailure {
                _snackMessage.value = it.localizedMessage ?: "Failed to update status."
            }
        }
    }

    fun updateBannerCustomization(tournament: Tournament) {
        viewModelScope.launch {
            val res = repository.updateTournamentBanner(tournament)
            res.onSuccess {
                _snackMessage.value = "Banner design saved for '${tournament.name}'."
            }.onFailure {
                _snackMessage.value = it.localizedMessage ?: "Failed to save banner theme."
            }
        }
    }

    fun duplicateTournament(tournament: Tournament) {
        viewModelScope.launch {
            _isBusy.value = true
            val teams = if (tournament.id == _selectedTournamentId.value) {
                teamsState.value
            } else {
                repository.getTeamsAndMatchesOnce(tournament.id).getOrNull()?.first.orEmpty()
            }
            val res = repository.duplicateTournament(tournament, teams)
            _isBusy.value = false
            res.onSuccess { newId ->
                _selectedTournamentId.value = newId
                _snackMessage.value = "Duplicated '${tournament.name}' into an isolated tournament."
            }.onFailure {
                _snackMessage.value = it.localizedMessage ?: "Failed to duplicate tournament."
            }
        }
    }

    fun deleteTournament(tournament: Tournament) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteTournament(tournament.id)
            _isBusy.value = false
            res.onSuccess {
                if (_selectedTournamentId.value == tournament.id) {
                    _selectedTournamentId.value = null
                }
                _snackMessage.value = "Deleted '${tournament.name}'."
            }.onFailure {
                _snackMessage.value = it.localizedMessage ?: "Failed to delete tournament."
            }
        }
    }

    fun buildBackupJsonForActive(): String? {
        val t = activeTournament.value ?: return null
        return repository.buildBackupJson(t, teamsState.value, matchesState.value)
    }

    fun loadIsolatedReportData(
        tournament: Tournament,
        onReady: (Tournament, TournamentStandingsResult, List<MatchRecord>) -> Unit
    ) {
        if (tournament.id == activeTournament.value?.id && standingsResult.value != null) {
            onReady(tournament, standingsResult.value!!, matchesState.value)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.getTeamsAndMatchesOnce(tournament.id)
            _isBusy.value = false
            res.onSuccess { (tTeams, tMatches) ->
                val computed = TournamentEngine.computeStandings(tournament, tTeams, tMatches)
                onReady(tournament, computed, tMatches)
            }.onFailure {
                _snackMessage.value = it.localizedMessage ?: "Failed to load tournament report."
            }
        }
    }

    fun restoreTournamentFromJson(jsonString: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.restoreTournamentFromBackupJson(jsonString)
            _isBusy.value = false
            res.onSuccess { newId ->
                _selectedTournamentId.value = newId
                _snackMessage.value = "Tournament backup restored cleanly!"
            }.onFailure {
                _snackMessage.value = "Invalid backup JSON: ${it.localizedMessage}"
            }
        }
    }

    // --- TEAM CRUD ---

    fun saveTeam(team: Team) {
        val tId = activeTournament.value?.id ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveTeam(tId, team)
            _isBusy.value = false
            res.onSuccess {
                _snackMessage.value = "Saved squad '${team.name}'."
            }.onFailure {
                _snackMessage.value = it.localizedMessage ?: "Failed to save team."
            }
        }
    }

    fun deleteTeam(team: Team) {
        val tId = activeTournament.value?.id ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteTeam(tId, team.id, team.name)
            _isBusy.value = false
            res.onSuccess {
                _snackMessage.value = "Removed squad '${team.name}'."
            }.onFailure {
                _snackMessage.value = it.localizedMessage ?: "Failed to remove team."
            }
        }
    }

    // --- MATCH ENTRY & AI OCR ---

    fun scanScreenshotsWithAi(bitmaps: List<Bitmap>, matchNumber: Int) {
        val teams = teamsState.value
        viewModelScope.launch {
            _ocrState.value = OcrScanState.Scanning
            val res = ocrRepository.analyzeMatchScreenshots(bitmaps, teams, matchNumber)
            res.onSuccess { draft ->
                _ocrState.value = OcrScanState.ReviewReady(draft)
            }.onFailure { err ->
                _ocrState.value = OcrScanState.Error(err.localizedMessage ?: "OCR scan failed.")
            }
        }
    }

    fun updateOcrDraft(updated: OcrMatchDraft) {
        _ocrState.value = OcrScanState.ReviewReady(updated)
    }

    fun resetOcrState() {
        _ocrState.value = OcrScanState.Idle
    }

    fun confirmAndSaveOcrDraft(draft: OcrMatchDraft) {
        val tournament = activeTournament.value ?: return
        val existingMatches = matchesState.value
        val entries = draft.teams.mapNotNull { td ->
            val teamId = td.matchedTeamId ?: return@mapNotNull null
            val pkList = td.players.map { pd ->
                PlayerKillEntry(
                    playerId = pd.matchedPlayerId.orEmpty(),
                    playerName = pd.matchedPlayerName,
                    kills = pd.kills.toLong().coerceAtLeast(0L)
                )
            }
            val rawEntry = MatchTeamEntry(
                teamId = teamId,
                teamName = td.matchedTeamName,
                placement = td.placement.toLong().coerceAtLeast(1L),
                teamKills = td.totalKills.toLong().coerceAtLeast(0L),
                booyah = td.booyah || td.placement == 1,
                playerKills = pkList
            )
            TournamentEngine.recalculateMatchEntry(tournament, rawEntry)
        }
        if (entries.isEmpty()) {
            _snackMessage.value = "Assign at least one registered team before confirming OCR results."
            return
        }
        val booyahEntry = entries.firstOrNull { it.booyah } ?: entries.minByOrNull { it.placement }
        val matchRecord = MatchRecord(
            tournamentId = tournament.id,
            matchNumber = draft.matchNumber.toLong(),
            mapName = draft.mapName,
            sourceType = "AI_OCR",
            screenshotCount = draft.screenshotCount.toLong(),
            booyahTeamId = booyahEntry?.teamId,
            booyahTeamName = booyahEntry?.teamName.orEmpty(),
            entries = entries,
            notes = "AI OCR Confirmed (${draft.screenshotCount} screenshot(s))"
        )
        saveMatchAndSyncChampion(matchRecord, existingMatches, clearOcrOnSuccess = true)
    }

    fun saveManualMatch(matchRecord: MatchRecord) {
        saveMatchAndSyncChampion(matchRecord, matchesState.value, clearOcrOnSuccess = false)
    }

    private fun saveMatchAndSyncChampion(
        matchRecord: MatchRecord,
        existingMatches: List<MatchRecord>,
        clearOcrOnSuccess: Boolean
    ) {
        val tournament = activeTournament.value ?: return
        val teams = teamsState.value
        viewModelScope.launch {
            _isBusy.value = true
            // Recalculate entries & simulate Champion Rush events for this match
            val recalcEntries = matchRecord.entries.map {
                TournamentEngine.recalculateMatchEntry(tournament, it)
            }
            val booyah = recalcEntries.firstOrNull { it.booyah } ?: recalcEntries.minByOrNull { it.placement }
            val preMatch = matchRecord.copy(
                tournamentId = tournament.id,
                booyahTeamId = booyah?.teamId,
                booyahTeamName = booyah?.teamName.orEmpty(),
                entries = recalcEntries
            )
            val simulatedMatches = existingMatches.filter { it.id != preMatch.id } + preMatch
            val simulatedResult = TournamentEngine.computeStandings(tournament, teams, simulatedMatches)
            val matchEvents = simulatedResult.championRush.timelineEvents
                .filter { it.matchNumber == preMatch.matchNumber.toInt() }
                .map { it.message }

            val finalMatch = preMatch.copy(championRushEvents = matchEvents)
            val res = repository.saveMatch(tournament.id, finalMatch, existingMatches)
            res.onSuccess {
                val declaredChamp = simulatedResult.championRush.championTeam
                val shouldLock = declaredChamp != null && tournament.championRushEnabled
                if (declaredChamp?.team?.id != tournament.championTeamId || shouldLock != tournament.championLocked) {
                    val newStatus = if (declaredChamp != null && !simulatedResult.championRush.championByFallback) {
                        "COMPLETED"
                    } else if (simulatedMatches.size >= tournament.maxMatches.toInt()) {
                        "COMPLETED"
                    } else {
                        tournament.status
                    }
                    repository.updateTournamentStatusAndChampion(
                        tournamentId = tournament.id,
                        status = newStatus,
                        championTeamId = declaredChamp?.team?.id,
                        championLocked = shouldLock
                    )
                    if (declaredChamp != null) {
                        repository.logAuditEvent(
                            tournament.id,
                            "CHAMPION_DECLARED",
                            "Crowned ${declaredChamp.team.name} as Official Champion!",
                            finalMatch.matchNumber
                        )
                    }
                }
                if (clearOcrOnSuccess) {
                    _ocrState.value = OcrScanState.Idle
                }
                _snackMessage.value = "Match #${finalMatch.matchNumber} saved & leaderboard updated!"
            }.onFailure {
                _snackMessage.value = it.localizedMessage ?: "Failed to save match."
            }
            _isBusy.value = false
        }
    }

    fun deleteMatch(match: MatchRecord) {
        val tournament = activeTournament.value ?: return
        val teams = teamsState.value
        val remaining = matchesState.value.filter { it.id != match.id }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteMatch(tournament.id, match)
            res.onSuccess {
                val recomputed = TournamentEngine.computeStandings(tournament, teams, remaining)
                val newChamp = recomputed.championRush.championTeam
                val newStatus = if (newChamp == null && tournament.status == "COMPLETED") "ACTIVE" else tournament.status
                repository.updateTournamentStatusAndChampion(
                    tournamentId = tournament.id,
                    status = newStatus,
                    championTeamId = newChamp?.team?.id,
                    championLocked = newChamp != null
                )
                _snackMessage.value = "Match #${match.matchNumber} deleted & standings recalculated."
            }.onFailure {
                _snackMessage.value = it.localizedMessage ?: "Failed to delete match."
            }
            _isBusy.value = false
        }
    }

    companion object {
        private const val TAG = "TournamentVM"
    }
}
