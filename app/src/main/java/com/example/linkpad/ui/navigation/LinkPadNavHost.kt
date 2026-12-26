package com.example.linkpad.ui.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.linkpad.BuildConfig
import com.example.linkpad.LinkPadApplication
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.ui.detail.LinkDetailScreen
import com.example.linkpad.ui.main.LinkPadMainScreen
import com.example.linkpad.ui.main.MainViewModel
import com.example.linkpad.ui.settings.AppearanceStudioScreen
import com.example.linkpad.ui.settings.SettingsScreen
import com.example.linkpad.ui.trash.TrashScreen
import com.example.linkpad.ui.vault.HiddenVaultScreen
import com.example.linkpad.update.ReleaseInfo
import com.example.linkpad.update.UpdateBottomSheet
import com.example.linkpad.update.UpdateCheckResult
import kotlinx.coroutines.launch

private object Routes {
    const val MAIN = "main"
    const val DETAIL = "detail/{noteId}"
    const val VAULT = "vault"
    const val SETTINGS = "settings"
    const val APPEARANCE = "appearance"
    const val TRASH = "trash"

    fun detail(noteId: Long): String = "detail/$noteId"
}

@OptIn(ExperimentalSharedTransitionApi::class)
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
    val scope = rememberCoroutineScope()
    var availableRelease by remember { mutableStateOf<ReleaseInfo?>(null) }

    LaunchedEffect(pendingDeepLinkNoteId) {
        if (pendingDeepLinkNoteId != null && pendingDeepLinkNoteId > 0L) {
            navController.navigate(Routes.detail(pendingDeepLinkNoteId))
            onDeepLinkConsumed()
        }
    }

    LaunchedEffect(pendingCreateNote) {
        if (pendingCreateNote) {
            onCreateNoteConsumed()
            scope.launch {
                val id = app.repository.saveNote(
                    url = null,
                    title = "New Note",
                    note = "",
                    thumbnailUrl = null,
                    platform = "WEB",
                    entryType = EntryType.NOTE
                )
                navController.navigate(Routes.detail(id))
            }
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

    SharedTransitionLayout {
        NavHost(
            navController = navController,
            startDestination = Routes.MAIN
        ) {
            composable(Routes.MAIN) {
                val mainViewModel: MainViewModel = viewModel(
                    factory = MainViewModel.factory(
                        repository = app.repository,
                        preferences = app.vaultPreferences,
                        soundPlayer = app.saveSoundPlayer,
                        notificationManager = app.notificationManager
                    )
                )
                LinkPadMainScreen(
                    viewModel = mainViewModel,
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@composable,
                    onOpenDetail = { noteId -> navController.navigate(Routes.detail(noteId)) },
                    onOpenVault = { navController.navigate(Routes.VAULT) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) }
                )
            }

            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("noteId") { type = NavType.LongType })
            ) { backStackEntry ->
                val noteId = backStackEntry.arguments?.getLong("noteId") ?: return@composable
                LinkDetailScreen(
                    noteId = noteId,
                    repository = app.repository,
                    notificationManager = app.notificationManager,
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@composable,
                    onOpenRelated = { relatedId -> navController.navigate(Routes.detail(relatedId)) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.VAULT) {
                HiddenVaultScreen(
                    repository = app.repository,
                    preferences = app.vaultPreferences,
                    soundPlayer = app.saveSoundPlayer,
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@composable,
                    onOpenDetail = { noteId -> navController.navigate(Routes.detail(noteId)) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.SETTINGS) {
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

            composable(Routes.APPEARANCE) {
                AppearanceStudioScreen(
                    appearancePreferences = app.appearancePreferences,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.TRASH) {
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
