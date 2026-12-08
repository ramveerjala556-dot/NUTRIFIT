package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.LocalAppStrings
import com.example.core.PreferencesManager
import com.example.core.configureAppCheck
import com.example.core.stringsFor
import com.example.data.AiNutritionRepository
import com.example.data.NutriFitRepository
import com.example.data.attemptAutoSignIn
import com.example.data.authStateFlow
import com.example.data.signOutUser
import com.example.model.AppLanguage
import com.example.model.UserProfile
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DietPlanScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.NutriFitTheme
import com.example.ui.theme.ThemePreference
import com.example.viewmodel.NutriFitViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_PLAN = "diet_plan"
const val ROUTE_COACH = "ai_coach"
const val ROUTE_PROGRESS = "progress"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_ADMIN = "admin_console"
const val ROUTE_EDIT_PROFILE = "edit_profile"

private data class NavTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val tag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App Check must be configured before any Firebase service calls or UI composition
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            NutriFitApp()
        }
    }
}

@Composable
fun NutriFitApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferencesManager = remember(context) { PreferencesManager(context) }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val themePref by preferencesManager.themePreference.collectAsStateWithLifecycle(ThemePreference.SYSTEM)
    val languagePref by preferencesManager.languagePreference.collectAsStateWithLifecycle(AppLanguage.EN)
    val strings = remember(languagePref) { stringsFor(languagePref) }

    val authUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope
        )
    }

    CompositionLocalProvider(LocalAppStrings provides strings) {
        NutriFitTheme(themePreference = themePref) {
            val user = authUser
            if (user == null) {
                AuthScreen(onAuthSuccess = {})
            } else {
                key(user.uid) {
                    AuthenticatedNutriFitShell(
                        user = user,
                        themePref = themePref,
                        languagePref = languagePref,
                        onUpdateTheme = { next -> scope.launch { preferencesManager.setThemePreference(next) } },
                        onUpdateLanguage = { next -> scope.launch { preferencesManager.setLanguagePreference(next) } },
                        onSignOut = {
                            signOutUser(credentialManager = credentialManager, scope = scope)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedNutriFitShell(
    user: FirebaseUser,
    themePref: ThemePreference,
    languagePref: AppLanguage,
    onUpdateTheme: (ThemePreference) -> Unit,
    onUpdateLanguage: (AppLanguage) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val databaseId = remember(context) { context.getString(R.string.firestore_database_id) }

    val viewModel: NutriFitViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val db = FirebaseFirestore.getInstance(databaseId)
                NutriFitViewModel(
                    repository = NutriFitRepository(db),
                    aiRepository = AiNutritionRepository(),
                    currentUserId = user.uid,
                    currentUserEmail = user.email.orEmpty(),
                    currentUserName = user.displayName ?: "Athlete"
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val dietPlans by viewModel.dietPlans.collectAsStateWithLifecycle()
    val dailyLogs by viewModel.dailyLogs.collectAsStateWithLifecycle()
    val weightLogs by viewModel.weightLogs.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val foodCatalog by viewModel.foodCatalog.collectAsStateWithLifecycle()
    val publicRecipes by viewModel.publicRecipes.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val adminUserCount by viewModel.adminUserCount.collectAsStateWithLifecycle()
    val reports by viewModel.reports.collectAsStateWithLifecycle()

    val planGenState by viewModel.planGenState.collectAsStateWithLifecycle()
    val swapMealState by viewModel.swapMealState.collectAsStateWithLifecycle()
    val coachState by viewModel.coachState.collectAsStateWithLifecycle()
    val foodScanState by viewModel.foodScanState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text("Loading your nutrition workspace...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(pState.message, color = MaterialTheme.colorScheme.error)
                    Button(onClick = onSignOut) { Text(strings.signOut) }
                }
            }
        }
        is UiState.Success -> {
            val profile = pState.data
            if (profile == null || !profile.onboardingCompleted) {
                val seedProfile = profile ?: UserProfile(
                    userId = user.uid,
                    email = user.email.orEmpty(),
                    displayName = user.displayName ?: "Athlete",
                    preferredLanguage = languagePref.name,
                    themePreference = themePref.name
                )
                OnboardingScreen(
                    initialProfile = seedProfile,
                    isEditing = false,
                    onComplete = { draft ->
                        viewModel.saveOnboardingProfile(draft)
                    }
                )
            } else {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD
                val activePlan = remember(dietPlans) { dietPlans.firstOrNull { it.activePlan } ?: dietPlans.firstOrNull() }
                val todayLog = remember(dailyLogs, viewModel) {
                    val key = viewModel.todayDateKey()
                    dailyLogs.firstOrNull { it.dateKey == key }
                }

                val tabs = remember(strings) {
                    listOf(
                        NavTabItem(ROUTE_DASHBOARD, strings.navDashboard, Icons.Filled.Home, "nav_dashboard"),
                        NavTabItem(ROUTE_PLAN, strings.navPlan, Icons.Filled.CalendarMonth, "nav_plan"),
                        NavTabItem(ROUTE_COACH, strings.navCoach, Icons.Filled.AutoAwesome, "nav_coach"),
                        NavTabItem(ROUTE_PROGRESS, strings.navProgress, Icons.AutoMirrored.Filled.ShowChart, "nav_progress"),
                        NavTabItem(ROUTE_SETTINGS, strings.navSettings, Icons.Filled.Settings, "nav_settings")
                    )
                }

                val showChrome = currentRoute in tabs.map { it.route }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (showChrome && !useNavRail) {
                                NavigationBar {
                                    tabs.forEach { tab ->
                                        NavigationBarItem(
                                            selected = currentRoute == tab.route,
                                            onClick = {
                                                navController.navigate(tab.route) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = {
                                                Text(
                                                    tab.label,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            modifier = Modifier.testTag(tab.tag)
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
                                .consumeWindowInsets(innerPadding)
                                .imePadding()
                        ) {
                            if (showChrome && useNavRail) {
                                NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                    Spacer(Modifier.height(12.dp))
                                    tabs.forEach { tab ->
                                        NavigationRailItem(
                                            selected = currentRoute == tab.route,
                                            onClick = {
                                                navController.navigate(tab.route) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            modifier = Modifier.testTag(tab.tag)
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                NavHost(
                                    navController = navController,
                                    startDestination = ROUTE_DASHBOARD,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    composable(ROUTE_DASHBOARD) {
                                        DashboardScreen(
                                            profile = profile,
                                            activePlan = activePlan,
                                            todayLog = todayLog,
                                            todayDayCode = viewModel.todayDayCode(),
                                            onAddWater = { viewModel.addWater(it) },
                                            onToggleMealCompleted = { viewModel.toggleMealCompleted(it) },
                                            onToggleMealSkipped = { viewModel.toggleMealSkipped(it) },
                                            onToggleWorkout = { mins, type -> viewModel.toggleWorkoutCompleted(mins, type) },
                                            onNavigateToPlan = {
                                                navController.navigate(ROUTE_PLAN) {
                                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        )
                                    }
                                    composable(ROUTE_PLAN) {
                                        DietPlanScreen(
                                            profile = profile,
                                            plans = dietPlans,
                                            planGenState = planGenState,
                                            swapMealState = swapMealState,
                                            onGeneratePlan = { viewModel.generateSevenDayPlan(profile) },
                                            onSwapMeal = { plan, dIdx, mIdx, note ->
                                                viewModel.swapMeal(profile, plan, dIdx, mIdx, note)
                                            },
                                            onSelectActivePlan = { viewModel.setActivePlan(it) },
                                            onFlagUnverifiedFood = { viewModel.flagUnverifiedFoodForAdmin(it) },
                                            onShowToast = { viewModel.showToast(it) }
                                        )
                                    }
                                    composable(ROUTE_COACH) {
                                        AssistantScreen(
                                            profile = profile,
                                            activePlan = activePlan,
                                            chatMessages = chatMessages,
                                            coachState = coachState,
                                            foodScanState = foodScanState,
                                            onSendCoachMessage = { q -> viewModel.sendCoachMessage(profile, activePlan, q) },
                                            onReportMessage = { msg, reason -> viewModel.reportAiMessage(msg, reason) },
                                            onAnalyzeBitmap = { bmp -> viewModel.analyzeFoodBitmap(bmp, profile) },
                                            onUpdateScannedGrams = { idx, g -> viewModel.updateScannedItemGrams(idx, g) },
                                            onLogScannedFoods = { items -> viewModel.logExtraFoods(items) },
                                            onFlagUnverifiedFood = { name -> viewModel.flagUnverifiedFoodForAdmin(name) },
                                            onClearScan = { viewModel.clearScanState() },
                                            onShowToast = { viewModel.showToast(it) }
                                        )
                                    }
                                    composable(ROUTE_PROGRESS) {
                                        ProgressScreen(
                                            profile = profile,
                                            weightLogs = weightLogs,
                                            dailyLogs = dailyLogs,
                                            publicRecipes = publicRecipes,
                                            onLogWeight = { w, note -> viewModel.logWeight(w, note) }
                                        )
                                    }
                                    composable(ROUTE_SETTINGS) {
                                        SettingsScreen(
                                            profile = profile,
                                            themePreference = themePref,
                                            language = languagePref,
                                            isAdmin = isAdmin,
                                            onChangeTheme = { next ->
                                                onUpdateTheme(next)
                                                viewModel.syncThemeAndLanguage(next.name, languagePref.name)
                                            },
                                            onChangeLanguage = { next ->
                                                onUpdateLanguage(next)
                                                viewModel.syncThemeAndLanguage(themePref.name, next.name)
                                            },
                                            onUpdateReminders = { m, w, wk -> viewModel.updateReminders(m, w, wk) },
                                            onEditProfile = { navController.navigate(ROUTE_EDIT_PROFILE) },
                                            onOpenAdminConsole = {
                                                if (isAdmin) navController.navigate(ROUTE_ADMIN)
                                            },
                                            onSignOut = onSignOut,
                                            onDeleteAccount = {
                                                viewModel.deleteAccount(onDeleted = onSignOut)
                                            },
                                            onShowToast = { viewModel.showToast(it) }
                                        )
                                    }
                                    composable(ROUTE_EDIT_PROFILE) {
                                        BackHandler { navController.popBackStack() }
                                        OnboardingScreen(
                                            initialProfile = profile,
                                            isEditing = true,
                                            onCancelEdit = { navController.popBackStack() },
                                            onComplete = { updated ->
                                                viewModel.saveOnboardingProfile(updated) {
                                                    navController.popBackStack()
                                                }
                                            }
                                        )
                                    }
                                    composable(ROUTE_ADMIN) {
                                        if (isAdmin) {
                                            AdminConsoleScreen(
                                                adminUserCount = adminUserCount,
                                                foodCatalog = foodCatalog,
                                                publicRecipes = publicRecipes,
                                                reports = reports,
                                                onUpsertFood = { viewModel.adminUpsertFood(it) },
                                                onDeleteFood = { viewModel.adminDeleteFood(it) },
                                                onSyncSeedCatalog = { viewModel.adminSyncSeedCatalog() },
                                                onUpsertRecipe = { viewModel.adminUpsertRecipe(it) },
                                                onDeleteRecipe = { viewModel.adminDeleteRecipe(it) },
                                                onUpdateReport = { id, status, note -> viewModel.adminUpdateReport(id, status, note) },
                                                onBack = { navController.popBackStack() }
                                            )
                                        } else {
                                            LaunchedEffect(Unit) { navController.popBackStack() }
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
