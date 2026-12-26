package com.example.linkpad.ui.navigation

import android.view.WindowManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.linkpad.BuildConfig
import com.example.linkpad.LinkPadApplication
import com.example.linkpad.ui.detail.LinkDetailScreen
import com.example.linkpad.ui.main.LinkPadMainScreen
import com.example.linkpad.ui.main.MainViewModel
import com.example.linkpad.ui.settings.AppearanceStudioScreen
import com.example.linkpad.ui.settings.SettingsScreen
import com.example.linkpad.ui.settings.findFragmentActivity
import com.example.linkpad.ui.trash.TrashScreen
import com.example.linkpad.ui.vault.HiddenVaultScreen
import com.example.linkpad.update.ReleaseInfo
import com.example.linkpad.update.UpdateBottomSheet
import com.example.linkpad.update.UpdateCheckResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private object Routes {
    const val MAIN = "main"
    const val DETAIL = "detail/{noteId}"
    const val VAULT = "vault"
    const val SETTINGS = "settings"
    const val APPEARANCE = "appearance"
    const val TRASH = "trash"

    fun detail(noteId: Long): String = "detail/$noteId"
}

@Composable
fun LinkPadNavHost(
    app: LinkPadApplication,
    pendingDeepLinkNoteId: Long?,
    pendingCreateNote: Boolean,
    pendingOpenUpdateDialog: Boolean,
    onDeepLinkConsumed: () -> Unit,
    onCreateNoteConsumed: () -> Unit,
    onOpenUpdateDialogConsumed: () -> Unit
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    var isViewingHiddenDetail by remember { mutableStateOf(false) }
    var availableRelease by remember { mutableStateOf<ReleaseInfo?>(null) }
    var flagClearJob by remember { mutableStateOf<Job?>(null) }

    // Centralized FLAG_SECURE controller on Activity lifecycleScope so cleanup NEVER cancels mid-navigation
    val shouldSecureWindow = currentRoute == Routes.VAULT || (currentRoute == Routes.DETAIL && isViewingHiddenDetail)
    LaunchedEffect(activity, shouldSecureWindow) {
        val window = activity?.window ?: return@LaunchedEffect
        if (shouldSecureWindow) {
            flagClearJob?.cancel()
            flagClearJob = null
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            flagClearJob?.cancel()
            flagClearJob = activity.lifecycleScope.launch {
                delay(260.milliseconds)
                val activeRoute = navController.currentBackStackEntry?.destination?.route
                val stillSecure = activeRoute == Routes.VAULT || (activeRoute == Routes.DETAIL && isViewingHiddenDetail)
                if (!stillSecure) {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }
    }

    LaunchedEffect(currentRoute) {
        if (currentRoute != Routes.DETAIL) {
            isViewingHiddenDetail = false
        }
    }

    LaunchedEffect(pendingDeepLinkNoteId) {
        if (pendingDeepLinkNoteId != null && pendingDeepLinkNoteId > 0L) {
            navController.navigate(Routes.detail(pendingDeepLinkNoteId))
            onDeepLinkConsumed()
        }
    }

    LaunchedEffect(pendingCreateNote) {
        if (pendingCreateNote) {
            onCreateNoteConsumed()
            // Draft-first: never insert a blank row into Room before user types content
            navController.navigate(Routes.detail(com.example.linkpad.data.model.DraftNotePolicy.DRAFT_NOTE_ID))
        }
    }

    LaunchedEffect(pendingOpenUpdateDialog) {
        if (pendingOpenUpdateDialog) {
            onOpenUpdateDialogConsumed()
            when (val res = app.updateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.Available -> availableRelease = res.release
                else -> Unit
            }
        }
    }

    // Crisp opaque Material 3 slide transitions (zero transparent bleed-through)
    NavHost(
        navController = navController,
        startDestination = Routes.MAIN,
        enterTransition = {
            slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { it }
        },
        exitTransition = {
            slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it / 5 }
        },
        popEnterTransition = {
            slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it / 5 }
        },
        popExitTransition = {
            slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { it }
        }
    ) {
        composable(Routes.MAIN) {
            androidx.compose.material3.Surface(
                modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                color = androidx.compose.material3.MaterialTheme.colorScheme.background
            ) {
                val mainViewModel: MainViewModel = viewModel(
                    factory = MainViewModel.factory(
                        repository = app.repository,
                        preferences = app.vaultPreferences,
                        appearancePreferences = app.appearancePreferences,
                        soundPlayer = app.saveSoundPlayer,
                        notificationManager = app.notificationManager,
                        aiEngine = app.videoNoteAiEngine
                    )
                )
                LinkPadMainScreen(
                    viewModel = mainViewModel,
                    onOpenDetail = { noteId -> navController.navigate(Routes.detail(noteId)) },
                    onOpenVault = { navController.navigate(Routes.VAULT) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) }
                )
            }
        }

        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument("noteId") { type = NavType.LongType })
        ) { backStackEntry ->
            val noteId = backStackEntry.arguments?.getLong("noteId") ?: return@composable
            androidx.compose.material3.Surface(
                modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                color = androidx.compose.material3.MaterialTheme.colorScheme.background
            ) {
                LinkDetailScreen(
                    app = app,
                    noteId = noteId,
                    onHiddenStateChanged = { hidden -> isViewingHiddenDetail = hidden },
                    onOpenRelated = { relatedId -> navController.navigate(Routes.detail(relatedId)) },
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable(Routes.VAULT) {
            androidx.compose.material3.Surface(
                modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                color = androidx.compose.material3.MaterialTheme.colorScheme.background
            ) {
                HiddenVaultScreen(
                    repository = app.repository,
                    preferences = app.vaultPreferences,
                    soundPlayer = app.saveSoundPlayer,
                    onOpenDetail = { noteId -> navController.navigate(Routes.detail(noteId)) },
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable(Routes.SETTINGS) {
            androidx.compose.material3.Surface(
                modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                color = androidx.compose.material3.MaterialTheme.colorScheme.background
            ) {
                SettingsScreen(
                    preferences = app.vaultPreferences,
                    repository = app.repository,
                    backupManager = app.backupManager,
                    soundPlayer = app.saveSoundPlayer,
                    notificationManager = app.notificationManager,
                    updateChecker = app.updateChecker,
                    apkDownloader = app.apkDownloader,
                    onOpenAppearance = { navController.navigate(Routes.APPEARANCE) },
                    onOpenTrash = { navController.navigate(Routes.TRASH) },
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable(Routes.APPEARANCE) {
            androidx.compose.material3.Surface(
                modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                color = androidx.compose.material3.MaterialTheme.colorScheme.background
            ) {
                AppearanceStudioScreen(
                    appearancePreferences = app.appearancePreferences,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable(Routes.TRASH) {
            androidx.compose.material3.Surface(
                modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                color = androidx.compose.material3.MaterialTheme.colorScheme.background
            ) {
                TrashScreen(
                    repository = app.repository,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }

    availableRelease?.let { release ->
        UpdateBottomSheet(
            release = release,
            downloader = app.apkDownloader,
            onDismiss = { availableRelease = null }
        )
    }
}
