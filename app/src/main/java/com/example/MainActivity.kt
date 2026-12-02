package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.signOut
import com.example.data.OrbitRepository
import com.example.data.SpaceCoastAiRepository
import com.example.firebase.configureAppCheck
import com.example.model.UiState
import com.example.ui.OrbitViewModel
import com.example.ui.components.ProfileEditorForm
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.MatchesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.Orbit321Theme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_DISCOVER = "discover"
const val ROUTE_MATCHES = "matches"
const val ROUTE_PROFILE = "profile"
const val ROUTE_CHAT = "chat"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            Orbit321Theme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    OrbitAppRoot()
                }
            }
        }
    }
}

@Composable
fun OrbitAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            OrbitAuthenticatedApp(
                currentUserId = uid,
                defaultDisplayName = user.displayName.orEmpty()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrbitAuthenticatedApp(
    currentUserId: String,
    defaultDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: OrbitViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                OrbitViewModel(
                    repository = OrbitRepository(db),
                    aiRepository = SpaceCoastAiRepository(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val celebratedMatch by viewModel.celebratedMatch.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val bioPolishState by viewModel.bioPolishState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    var isEditingProfile by remember { mutableStateOf(false) }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showChromeBars = currentRoute in listOf(ROUTE_DISCOVER, ROUTE_MATCHES, ROUTE_PROFILE)

    when (val state = dashboardState) {
        UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = { Text("Orbit 321") },
                        actions = {
                            IconButton(onClick = { signOut(credentialManager, scope) }) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                            }
                        }
                    )
                }
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
        is UiState.Success -> {
            val data = state.data
            val myProfile = data.myProfile

            if (myProfile == null || isEditingProfile) {
                if (isEditingProfile && myProfile != null) {
                    BackHandler {
                        viewModel.resetBioPolishState()
                        isEditingProfile = false
                    }
                }
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            modifier = Modifier.statusBarsPadding(),
                            title = {
                                Text(if (myProfile == null) "Complete Space Coast Profile" else "Edit Profile")
                            },
                            actions = {
                                if (myProfile == null) {
                                    IconButton(onClick = { signOut(credentialManager, scope) }) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                                    }
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    ProfileEditorForm(
                        initialProfile = myProfile,
                        defaultDisplayName = defaultDisplayName,
                        isSaving = isSaving,
                        bioPolishState = bioPolishState,
                        onPolishBioRequested = { name, city, interests, draft ->
                            viewModel.polishBioWithGemini(name, city, interests, draft)
                        },
                        onResetBioPolish = { viewModel.resetBioPolishState() },
                        onSave = { updatedProfile ->
                            viewModel.saveProfile(updatedProfile, existsAlready = myProfile != null) {
                                isEditingProfile = false
                            }
                        },
                        onCancel = if (myProfile != null) {
                            { isEditingProfile = false }
                        } else null,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            } else {
                val badgeCount = data.matches.size + data.incomingAdmirers.size
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 700.dp

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useNavRail && showChromeBars) {
                            NavigationRail(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .statusBarsPadding()
                            ) {
                                NavigationRailItem(
                                    selected = currentRoute == ROUTE_DISCOVER,
                                    onClick = {
                                        navController.navigate(ROUTE_DISCOVER) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            if (currentRoute == ROUTE_DISCOVER) Icons.Filled.Explore else Icons.Outlined.Explore,
                                            contentDescription = "Discover"
                                        )
                                    },
                                    label = { Text("Discover") }
                                )
                                NavigationRailItem(
                                    selected = currentRoute == ROUTE_MATCHES,
                                    onClick = {
                                        navController.navigate(ROUTE_MATCHES) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (badgeCount > 0) {
                                                    Badge { Text(badgeCount.toString()) }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                if (currentRoute == ROUTE_MATCHES) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                                contentDescription = "Matches"
                                            )
                                        }
                                    },
                                    label = { Text("Matches") }
                                )
                                NavigationRailItem(
                                    selected = currentRoute == ROUTE_PROFILE,
                                    onClick = {
                                        navController.navigate(ROUTE_PROFILE) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            if (currentRoute == ROUTE_PROFILE) Icons.Filled.Person else Icons.Outlined.Person,
                                            contentDescription = "Profile"
                                        )
                                    },
                                    label = { Text("Profile") }
                                )
                            }
                        }

                        Scaffold(
                            modifier = Modifier.weight(1f),
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            bottomBar = {
                                if (!useNavRail && showChromeBars) {
                                    NavigationBar {
                                        NavigationBarItem(
                                            selected = currentRoute == ROUTE_DISCOVER,
                                            onClick = {
                                                navController.navigate(ROUTE_DISCOVER) {
                                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    if (currentRoute == ROUTE_DISCOVER) Icons.Filled.Explore else Icons.Outlined.Explore,
                                                    contentDescription = "Discover"
                                                )
                                            },
                                            label = { Text("Discover") },
                                            modifier = Modifier.testTag("nav_discover")
                                        )
                                        NavigationBarItem(
                                            selected = currentRoute == ROUTE_MATCHES,
                                            onClick = {
                                                navController.navigate(ROUTE_MATCHES) {
                                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = {
                                                BadgedBox(
                                                    badge = {
                                                        if (badgeCount > 0) {
                                                            Badge { Text(badgeCount.toString()) }
                                                        }
                                                    }
                                                ) {
                                                    Icon(
                                                        if (currentRoute == ROUTE_MATCHES) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                                        contentDescription = "Matches"
                                                    )
                                                }
                                            },
                                            label = { Text("Matches") },
                                            modifier = Modifier.testTag("nav_matches")
                                        )
                                        NavigationBarItem(
                                            selected = currentRoute == ROUTE_PROFILE,
                                            onClick = {
                                                navController.navigate(ROUTE_PROFILE) {
                                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    if (currentRoute == ROUTE_PROFILE) Icons.Filled.Person else Icons.Outlined.Person,
                                                    contentDescription = "Profile"
                                                )
                                            },
                                            label = { Text("Profile") },
                                            modifier = Modifier.testTag("nav_profile")
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .then(if (showChromeBars) Modifier.statusBarsPadding() else Modifier)
                            ) {
                                NavHost(
                                    navController = navController,
                                    startDestination = ROUTE_DISCOVER,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    composable(ROUTE_DISCOVER) {
                                        DiscoverScreen(
                                            data = data,
                                            celebratedMatch = celebratedMatch,
                                            onDismissMatchCelebration = { viewModel.dismissCelebratedMatch() },
                                            onOpenChat = { matchId ->
                                                navController.navigate("$ROUTE_CHAT/$matchId")
                                            },
                                            onSwipe = { target, decision ->
                                                viewModel.swipeProfile(target, decision)
                                            },
                                            onToggleFilterInterest = { viewModel.toggleFilterInterest(it) },
                                            onAddCustomFilterInterest = { viewModel.addCustomFilterInterest(it) },
                                            onRemoveCustomFilterInterest = { viewModel.removeCustomFilterInterest(it) },
                                            onToggleCityFilter = { viewModel.toggleCityFilter(it) },
                                            onSetMatchAll = { viewModel.setFilterMatchAll(it) },
                                            onSetAgeRange = { min, max -> viewModel.setAgeRange(min, max) },
                                            onClearAllFilters = { viewModel.clearAllFilters() },
                                            onResetPasses = { viewModel.resetPasses() },
                                            onBlockAndReport = { targetUid, reason, details, report ->
                                                viewModel.blockAndReport(targetUid, null, reason, details, report)
                                            },
                                            onEditMyInterests = { isEditingProfile = true }
                                        )
                                    }

                                    composable(ROUTE_MATCHES) {
                                        MatchesScreen(
                                            data = data,
                                            currentUserId = currentUserId,
                                            onOpenChat = { matchId ->
                                                navController.navigate("$ROUTE_CHAT/$matchId")
                                            },
                                            onLikeAdmirer = { admirer ->
                                                viewModel.swipeProfile(admirer, "LIKE")
                                            },
                                            onGoToDiscover = {
                                                navController.navigate(ROUTE_DISCOVER) {
                                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        )
                                    }

                                    composable(ROUTE_PROFILE) {
                                        ProfileScreen(
                                            profile = myProfile,
                                            preferences = data.preferences,
                                            isSaving = isSaving,
                                            onEditProfile = { isEditingProfile = true },
                                            onToggleDiscovery = { active -> viewModel.updateDiscoveryActive(active) },
                                            onSignOut = { signOut(credentialManager, scope) },
                                            onDeleteAccount = {
                                                viewModel.deleteAccount {
                                                    signOut(credentialManager, scope)
                                                }
                                            }
                                        )
                                    }

                                    composable(
                                        route = "$ROUTE_CHAT/{matchId}",
                                        arguments = listOf(navArgument("matchId") { type = NavType.StringType })
                                    ) { entry ->
                                        val matchId = entry.arguments?.getString("matchId").orEmpty()
                                        LaunchedEffect(matchId) {
                                            viewModel.setActiveMatchId(matchId)
                                        }
                                        val match = data.matches.firstOrNull { it.id == matchId }
                                        val messagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
                                        val icebreakersState by viewModel.icebreakersState.collectAsStateWithLifecycle()
                                        val dateIdeasState by viewModel.dateIdeasState.collectAsStateWithLifecycle()

                                        if (match != null) {
                                            ChatScreen(
                                                match = match,
                                                currentUserId = currentUserId,
                                                messagesState = messagesState,
                                                icebreakersState = icebreakersState,
                                                dateIdeasState = dateIdeasState,
                                                onBack = {
                                                    viewModel.setActiveMatchId(null)
                                                    navController.popBackStack()
                                                },
                                                onSendMessage = { text, onSent ->
                                                    viewModel.sendMessage(match, text, onSent)
                                                },
                                                onRequestIcebreakers = { viewModel.requestIcebreakers(match) },
                                                onRequestDateIdeas = { viewModel.requestDateIdeas(match) },
                                                onUnmatch = {
                                                    viewModel.unmatch(match.id) {
                                                        viewModel.setActiveMatchId(null)
                                                        navController.popBackStack()
                                                    }
                                                },
                                                onBlockAndReport = { reason, details, submitReport ->
                                                    viewModel.blockAndReport(
                                                        targetUid = match.partnerUid(currentUserId),
                                                        matchId = match.id,
                                                        reason = reason,
                                                        details = details,
                                                        submitReport = submitReport
                                                    ) {
                                                        viewModel.setActiveMatchId(null)
                                                        navController.popBackStack()
                                                    }
                                                }
                                            )
                                        } else {
                                            LaunchedEffect(Unit) {
                                                navController.popBackStack()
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
    }
}
