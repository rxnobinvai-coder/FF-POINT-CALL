package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.data.OcrAiRepository
import com.example.data.TournamentRepository
import com.example.engine.TournamentEngine
import com.example.export.BannerCanvasRenderer
import com.example.export.BannerGraphicType
import com.example.export.ExportManager
import com.example.model.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.EmptyEsportsState
import com.example.ui.components.LogoAvatar
import com.example.ui.screens.BrandedSplashScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MatchCenterScreen
import com.example.ui.screens.MatchCenterSubTab
import com.example.ui.screens.QuickActionTarget
import com.example.ui.screens.StandingsAndRushScreen
import com.example.ui.screens.StandingsSubTab
import com.example.ui.screens.StudioAndExportsScreen
import com.example.ui.screens.StudioSubTab
import com.example.ui.screens.TeamsAndPlayersScreen
import com.example.ui.screens.TournamentsScreen
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.EsportsProTheme
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.TournamentViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App Check MUST be configured first before any Firebase operations
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            EsportsProTheme {
                var showSplash by remember { mutableStateOf(true) }
                Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
                    AnimatedVisibility(
                        visible = !showSplash,
                        enter = fadeIn(animationSpec = tween(350))
                    ) {
                        AppContent()
                    }
                    AnimatedVisibility(
                        visible = showSplash,
                        exit = fadeOut(animationSpec = tween(350))
                    ) {
                        BrandedSplashScreen(onFinished = { showSplash = false })
                    }
                }
            }
        }
    }
}

enum class MainNavTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Filled.Dashboard),
    TEAMS("Teams", Icons.Filled.Groups),
    MATCHES("Matches", Icons.Filled.SportsEsports),
    POINTS("Points", Icons.Filled.Leaderboard),
    STUDIO("Studio", Icons.Filled.Brush)
}

fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    Firebase.auth.addAuthStateListener(listener)
    trySend(Firebase.auth.currentUser)
    awaitClose { Firebase.auth.removeAuthStateListener(listener) }
}

@Composable
fun AppContent() {
    val currentUser by authStateFlow().collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val uid = currentUser?.uid
    if (uid == null) {
        AuthScreen(onAuthSuccess = {})
        return
    }

    // Scope ViewModel strictly to authenticated user UID so account switch creates fresh Firestore streams
    key(uid) {
        val viewModel: TournamentViewModel = viewModel(
            key = uid,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    TournamentViewModel(
                        repository = TournamentRepository(db),
                        ocrRepository = OcrAiRepository(),
                        currentUserId = uid
                    )
                }
            }
        )
        AppMainShell(viewModel = viewModel)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppMainShell(viewModel: TournamentViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val tournamentsState by viewModel.tournamentsState.collectAsStateWithLifecycle()
    val activeTournament by viewModel.activeTournament.collectAsStateWithLifecycle()
    val teams by viewModel.teamsState.collectAsStateWithLifecycle()
    val matches by viewModel.matchesState.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val standingsResult by viewModel.standingsResult.collectAsStateWithLifecycle()
    val ocrState by viewModel.ocrState.collectAsStateWithLifecycle()
    val snackMessage by viewModel.snackMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainNavTab.DASHBOARD) }
    var showTournamentsVault by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    // Sub-tab & targeted studio navigation arguments
    var matchSubTab by remember { mutableStateOf(MatchCenterSubTab.AI_OCR) }
    var standingsSubTab by remember { mutableStateOf(StandingsSubTab.POINT_TABLE) }
    var studioSubTab by remember { mutableStateOf(StudioSubTab.LIVE_PREVIEW) }
    var studioGraphicType by remember { mutableStateOf(BannerGraphicType.CHAMPION_BANNER) }
    var studioTeamId by remember { mutableStateOf<String?>(null) }
    var studioMatchId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(snackMessage) {
        snackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackMessage()
        }
    }

    // Predictive & standard Android back handling for secondary overlays & non-home tabs
    BackHandler(enabled = showTournamentsVault || currentTab != MainNavTab.DASHBOARD) {
        if (showTournamentsVault) {
            showTournamentsVault = false
        } else {
            currentTab = MainNavTab.DASHBOARD
        }
    }

    val tournaments = (tournamentsState as? UiState.Success)?.data.orEmpty()

    val navigateQuickAction: (QuickActionTarget) -> Unit = { target ->
        when (target) {
            QuickActionTarget.CREATE_TOURNAMENT -> {
                showTournamentsVault = true
            }
            QuickActionTarget.MANAGE_TEAMS -> {
                showTournamentsVault = false
                currentTab = MainNavTab.TEAMS
            }
            QuickActionTarget.UPLOAD_SCREENSHOT -> {
                showTournamentsVault = false
                matchSubTab = MatchCenterSubTab.AI_OCR
                currentTab = MainNavTab.MATCHES
            }
            QuickActionTarget.MANUAL_ENTRY -> {
                showTournamentsVault = false
                matchSubTab = MatchCenterSubTab.MANUAL
                currentTab = MainNavTab.MATCHES
            }
            QuickActionTarget.POINT_TABLE -> {
                showTournamentsVault = false
                standingsSubTab = StandingsSubTab.POINT_TABLE
                currentTab = MainNavTab.POINTS
            }
            QuickActionTarget.CHAMPION_RUSH -> {
                showTournamentsVault = false
                standingsSubTab = StandingsSubTab.CHAMPION_RUSH
                currentTab = MainNavTab.POINTS
            }
            QuickActionTarget.MATCH_HISTORY -> {
                showTournamentsVault = false
                matchSubTab = MatchCenterSubTab.HISTORY
                currentTab = MainNavTab.MATCHES
            }
            QuickActionTarget.BANNER_GENERATOR -> {
                showTournamentsVault = false
                studioSubTab = StudioSubTab.LIVE_PREVIEW
                studioGraphicType = BannerGraphicType.CHAMPION_BANNER
                currentTab = MainNavTab.STUDIO
            }
            QuickActionTarget.DOWNLOAD_CENTER -> {
                showTournamentsVault = false
                studioSubTab = StudioSubTab.DOWNLOAD_CENTER
                currentTab = MainNavTab.STUDIO
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = CarbonElevated,
                        contentColor = TextPrimary,
                        actionColor = GoldBright
                    )
                }
            },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = ObsidianSurface,
                        titleContentColor = TextPrimary
                    ),
                    navigationIcon = {
                        if (showTournamentsVault) {
                            IconButton(
                                onClick = { showTournamentsVault = false },
                                modifier = Modifier.testTag("vault_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Workspace",
                                    tint = GoldBright
                                )
                            }
                        } else {
                            Box(modifier = Modifier.padding(start = 12.dp)) {
                                LogoAvatar(
                                    base64 = activeTournament?.logoBase64,
                                    fallbackText = activeTournament?.name ?: "FF",
                                    size = 34.dp,
                                    borderColor = GoldBright
                                )
                            }
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = if (showTournamentsVault) "TOURNAMENT VAULT" else "FF POINT CALL",
                                style = MaterialTheme.typography.titleLarge,
                                color = GoldBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeTournament?.name ?: "Select or Create a Tournament",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        Surface(
                            color = if (showTournamentsVault) GoldPrimary else CarbonCard,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clickable { showTournamentsVault = !showTournamentsVault }
                                .testTag("open_vault_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = "Switch Tournament",
                                    tint = if (showTournamentsVault) ObsidianBg else GoldBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "VAULT (${tournaments.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (showTournamentsVault) ObsidianBg else GoldBright
                                )
                            }
                        }
                        IconButton(
                            onClick = { showSignOutDialog = true },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign Out",
                                tint = TextSecondary
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!isWideScreen && !showTournamentsVault) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        contentColor = GoldBright
                    ) {
                        MainNavTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = GoldBright,
                                    selectedTextColor = GoldBright,
                                    indicatorColor = GoldPrimary.copy(alpha = 0.18f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen && !showTournamentsVault) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        contentColor = GoldBright,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        MainNavTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = GoldBright,
                                    selectedTextColor = GoldBright,
                                    indicatorColor = GoldPrimary.copy(alpha = 0.18f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 1120.dp)
                            .fillMaxWidth()
                    ) {
                        if (isBusy) {
                            LinearProgressIndicator(
                                color = GoldBright,
                                trackColor = CarbonCard,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        when (val state = tournamentsState) {
                            is UiState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = GoldPrimary)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "Syncing Free Fire Tournaments...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                            is UiState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyEsportsState(
                                        icon = Icons.Filled.EmojiEvents,
                                        title = "Cloud Sync Issue",
                                        message = state.message
                                    )
                                }
                            }
                            is UiState.Success -> {
                                if (showTournamentsVault) {
                                    TournamentsScreen(
                                        tournaments = state.data,
                                        activeTournamentId = activeTournament?.id,
                                        onSelectTournament = { t ->
                                            viewModel.selectTournament(t.id)
                                            showTournamentsVault = false
                                        },
                                        onCreateTournament = { t -> viewModel.createTournament(t) },
                                        onUpdateTournament = { t -> viewModel.updateTournamentSettings(t) },
                                        onDuplicateTournament = { t -> viewModel.duplicateTournament(t) },
                                        onUpdateStatus = { t, st -> viewModel.updateTournamentStatus(t, st) },
                                        onDeleteTournament = { t -> viewModel.deleteTournament(t) },
                                        onExportReport = { t ->
                                            viewModel.loadIsolatedReportData(t) { targetT, targetResult, targetMatches ->
                                                val cover = BannerCanvasRenderer.renderGraphic(
                                                    context = context,
                                                    type = BannerGraphicType.TOP_3_POSTER,
                                                    tournament = targetT,
                                                    result = targetResult
                                                )
                                                ExportManager.exportPdfReport(
                                                    context = context,
                                                    tournament = targetT,
                                                    result = targetResult,
                                                    matches = targetMatches,
                                                    featuredBanner = cover
                                                ).onSuccess { art ->
                                                    viewModel.postMessage("Exported PDF Report to ${art.destinationLabel}")
                                                }.onFailure { err ->
                                                    viewModel.postMessage("Report export failed: ${err.localizedMessage}")
                                                }
                                            }
                                        },
                                        onBuildBackupJson = { viewModel.buildBackupJsonForActive() },
                                        onRestoreBackupJson = { json -> viewModel.restoreTournamentFromJson(json) }
                                    )
                                } else {
                                    when (currentTab) {
                                        MainNavTab.DASHBOARD -> DashboardScreen(
                                            tournaments = state.data,
                                            activeTournament = activeTournament,
                                            teams = teams,
                                            standingsResult = standingsResult,
                                            onSelectTournament = { t -> viewModel.selectTournament(t.id) },
                                            onQuickAction = navigateQuickAction
                                        )
                                        MainNavTab.TEAMS -> TeamsAndPlayersScreen(
                                            activeTournament = activeTournament,
                                            teams = teams,
                                            standingsResult = standingsResult,
                                            onSaveTeam = { team -> viewModel.saveTeam(team) },
                                            onDeleteTeam = { team -> viewModel.deleteTeam(team) },
                                            onOpenTeamBanner = { teamId ->
                                                studioSubTab = StudioSubTab.LIVE_PREVIEW
                                                studioGraphicType = BannerGraphicType.TEAM_BANNER
                                                studioTeamId = teamId
                                                currentTab = MainNavTab.STUDIO
                                            },
                                            onOpenMvpBanner = {
                                                studioSubTab = StudioSubTab.LIVE_PREVIEW
                                                studioGraphicType = BannerGraphicType.MVP_BANNER
                                                currentTab = MainNavTab.STUDIO
                                            }
                                        )
                                        MainNavTab.MATCHES -> MatchCenterScreen(
                                            activeTournament = activeTournament,
                                            teams = teams,
                                            matches = matches,
                                            auditLogs = auditLogs,
                                            ocrState = ocrState,
                                            initialSubTab = matchSubTab,
                                            onScanScreenshots = { bitmaps, matchNum ->
                                                viewModel.scanScreenshotsWithAi(bitmaps, matchNum)
                                            },
                                            onUpdateOcrDraft = { draft -> viewModel.updateOcrDraft(draft) },
                                            onConfirmOcrDraft = { draft -> viewModel.confirmAndSaveOcrDraft(draft) },
                                            onResetOcr = { viewModel.resetOcrState() },
                                            onSaveManualMatch = { match -> viewModel.saveManualMatch(match) },
                                            onDeleteMatch = { match -> viewModel.deleteMatch(match) },
                                            onOpenMatchBanner = { matchId ->
                                                studioSubTab = StudioSubTab.LIVE_PREVIEW
                                                studioGraphicType = BannerGraphicType.MATCH_RESULT_BANNER
                                                studioMatchId = matchId
                                                currentTab = MainNavTab.STUDIO
                                            }
                                        )
                                        MainNavTab.POINTS -> StandingsAndRushScreen(
                                            activeTournament = activeTournament,
                                            standingsResult = standingsResult,
                                            initialSubTab = standingsSubTab,
                                            onUpdateTournament = { t -> viewModel.updateTournamentSettings(t) },
                                            onOpenPointTableBanner = {
                                                studioSubTab = StudioSubTab.LIVE_PREVIEW
                                                studioGraphicType = BannerGraphicType.POINT_TABLE_POSTER
                                                currentTab = MainNavTab.STUDIO
                                            },
                                            onOpenChampionBanner = {
                                                studioSubTab = StudioSubTab.LIVE_PREVIEW
                                                studioGraphicType = BannerGraphicType.CHAMPION_BANNER
                                                currentTab = MainNavTab.STUDIO
                                            }
                                        )
                                        MainNavTab.STUDIO -> StudioAndExportsScreen(
                                            activeTournament = activeTournament,
                                            standingsResult = standingsResult,
                                            matches = matches,
                                            initialSubTab = studioSubTab,
                                            initialGraphicType = studioGraphicType,
                                            initialTeamId = studioTeamId,
                                            initialMatchId = studioMatchId,
                                            onSaveCustomization = { t -> viewModel.updateBannerCustomization(t) },
                                            onShowMessage = { msg -> viewModel.postMessage(msg) }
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

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = CarbonElevated,
            title = {
                Text(
                    text = "Sign Out Organizer?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = GoldBright
                )
            },
            text = {
                Text(
                    text = "Your tournaments, team rosters, and Champion Rush standings remain safely synced in your Google organizer vault.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        signOut(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCrimson, contentColor = TextPrimary),
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text("SIGN OUT")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("CANCEL", color = NeonCyan)
                }
            }
        )
    }
}
