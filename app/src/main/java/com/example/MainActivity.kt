package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.configureAppCheck
import com.example.data.GUEST_USER_ID
import com.example.data.LocalDocumentStore
import com.example.data.WordRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.editor.EditorScreen
import com.example.ui.editor.EditorViewModel
import com.example.ui.pdf.PdfReaderScreen
import com.example.ui.search.NptSearchScreen
import com.example.ui.slides.PresentationEditorScreen
import com.example.ui.splash.WntSplashScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.CloudWordTheme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ThemePreferenceStore
import com.example.ui.theme.WntHologramBackground
import com.example.ui.workspace.WorkspaceScreen
import com.example.ui.workspace.WorkspaceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

const val ROUTE_WORKSPACE = "workspace"
const val ROUTE_EDITOR = "editor/{docId}?openAi={openAi}"
const val ROUTE_SLIDES = "slides/{deckId}"
const val ROUTE_PDF_READER = "pdf_reader"
const val ROUTE_NPT_SEARCH = "npt_search"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val themeStore = remember { ThemePreferenceStore.getInstance(applicationContext) }
            val themeMode by themeStore.themeMode.collectAsStateWithLifecycle()

            CloudWordTheme(themeMode = themeMode) {
                val isDark = LocalIsDarkTheme.current
                SideEffect {
                    enableEdgeToEdge(
                        statusBarStyle = if (isDark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        },
                        navigationBarStyle = if (isDark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        }
                    )
                }
                WntHologramBackground(isDark = isDark) {
                    CloudWordAppContent(
                        themeMode = themeMode,
                        onChangeThemeMode = themeStore::setThemeMode
                    )
                }
            }
        }
    }
}

@Composable
fun CloudWordAppContent(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    onChangeThemeMode: (AppThemeMode) -> Unit = {}
) {
    val context = LocalContext.current
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showAuthScreen by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                showAuthScreen = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    LaunchedEffect(user?.uid) {
        val uid = user?.uid ?: return@LaunchedEffect
        try {
            val repo = WordRepository(context.applicationContext)
            repo.migrateGuestDocumentsToCloud(uid)
            repo.syncPendingDocuments(uid)
        } catch (_: Exception) {
        }
    }

    Crossfade(
        targetState = showSplash,
        animationSpec = tween(durationMillis = 420),
        label = "splash_to_app"
    ) { splashActive ->
        if (splashActive) {
            WntSplashScreen(onFinished = { showSplash = false })
        } else if (user == null && showAuthScreen) {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    showAuthScreen = false
                },
                onContinueWithoutLogin = {
                    showAuthScreen = false
                }
            )
        } else if (user == null) {
            key(GUEST_USER_ID) {
                CloudWordNavigation(
                    currentUserId = GUEST_USER_ID,
                    authorDisplayName = "Khách",
                    isGuestMode = true,
                    themeMode = themeMode,
                    onChangeThemeMode = onChangeThemeMode,
                    onRequestSignIn = { showAuthScreen = true }
                )
            }
        } else {
            val uid = user.uid
            val displayName = user.displayName ?: user.email ?: "Người dùng"
            key(uid) {
                CloudWordNavigation(
                    currentUserId = uid,
                    authorDisplayName = displayName,
                    isGuestMode = false,
                    themeMode = themeMode,
                    onChangeThemeMode = onChangeThemeMode,
                    onRequestSignIn = { showAuthScreen = true }
                )
            }
        }
    }
}

@Composable
fun CloudWordNavigation(
    currentUserId: String,
    authorDisplayName: String,
    isGuestMode: Boolean,
    themeMode: AppThemeMode,
    onChangeThemeMode: (AppThemeMode) -> Unit,
    onRequestSignIn: () -> Unit
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = ROUTE_WORKSPACE
    ) {
        composable(ROUTE_WORKSPACE) {
            val workspaceViewModel: WorkspaceViewModel = viewModel(
                key = "workspace_$currentUserId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        WorkspaceViewModel(WordRepository(app), currentUserId)
                    }
                }
            )
            WorkspaceScreen(
                viewModel = workspaceViewModel,
                isGuestMode = isGuestMode,
                themeMode = themeMode,
                onChangeThemeMode = onChangeThemeMode,
                onRequestSignIn = onRequestSignIn,
                onOpenDocument = { docId ->
                    navController.navigate("editor/$docId")
                },
                onOpenDocumentWithAi = { docId ->
                    navController.navigate("editor/$docId?openAi=true")
                },
                onOpenPresentation = { deckId ->
                    navController.navigate("slides/$deckId")
                },
                onOpenPdfReader = {
                    navController.navigate(ROUTE_PDF_READER)
                },
                onOpenNptSearch = {
                    navController.navigate(ROUTE_NPT_SEARCH)
                }
            )
        }

        composable(
            route = ROUTE_EDITOR,
            arguments = listOf(
                navArgument("docId") { type = NavType.StringType },
                navArgument("openAi") {
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val docId = backStackEntry.arguments?.getString("docId") ?: return@composable
            val openAiOnStart = backStackEntry.arguments?.getBoolean("openAi") ?: false
            val editorViewModel: EditorViewModel = viewModel(
                key = "editor_${currentUserId}_$docId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        EditorViewModel(
                            repository = WordRepository(app),
                            currentUserId = currentUserId,
                            docId = docId,
                            authorDisplayName = authorDisplayName
                        )
                    }
                }
            )
            EditorScreen(
                viewModel = editorViewModel,
                isGuestMode = isGuestMode,
                openNptAiOnStart = openAiOnStart,
                onRequestSignIn = onRequestSignIn,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = ROUTE_SLIDES,
            arguments = listOf(navArgument("deckId") { type = NavType.StringType })
        ) { backStackEntry ->
            val deckId = backStackEntry.arguments?.getString("deckId") ?: return@composable
            PresentationEditorScreen(
                deckId = deckId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(ROUTE_PDF_READER) {
            PdfReaderScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(ROUTE_NPT_SEARCH) {
            NptSearchScreen(
                currentUserId = currentUserId,
                onNavigateBack = { navController.popBackStack() },
                onOpenCreatedDocument = { docId ->
                    navController.navigate("editor/$docId")
                }
            )
        }
    }
}
