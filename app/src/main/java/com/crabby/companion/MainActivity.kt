package com.crabby.companion

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.crabby.companion.data.AppDestination
import com.crabby.companion.ui.CrabbyViewModel
import com.crabby.companion.ui.screens.*
import com.crabby.companion.ui.theme.CrabbyTheme
import com.crabby.companion.ui.theme.LocalCrabbyPalette

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CrabbyRoot()
        }
    }
}

@Composable
private fun CrabbyRoot(vm: CrabbyViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingExportContent by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                var displayName = "imported.luau"
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIdx >= 0) {
                        displayName = cursor.getString(nameIdx) ?: displayName
                    }
                }
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                vm.importLuaFile(displayName, content)
            }.onFailure {
                vm.showToast("Failed to import file: ${it.message}")
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(pendingExportContent)
                }
                vm.showToast("Exported Luau script successfully")
            }.onFailure {
                vm.showToast("Failed to export file: ${it.message}")
            }
        }
    }

    val launchImport: () -> Unit = {
        importLauncher.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
    }

    val launchExport: (String, String) -> Unit = { suggestedName, content ->
        pendingExportContent = content
        val finalName = if (suggestedName.endsWith(".lua") || suggestedName.endsWith(".luau")) suggestedName else "$suggestedName.luau"
        exportLauncher.launch(finalName)
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        vm.clearToast()
    }

    CrabbyTheme(themeId = state.settings.themeId) {
        val palette = LocalCrabbyPalette.current

        when {
            state.showSplash -> {
                SplashScreen(
                    animationLevel = state.settings.animationLevel,
                    onFinished = { vm.dismissSplash() }
                )
            }
            !state.settings.onboardingCompleted -> {
                OnboardingScreen(
                    animationLevel = state.settings.animationLevel,
                    onComplete = { vm.completeOnboarding() }
                )
            }
            else -> {
                Scaffold(
                    containerColor = palette.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar(
                            containerColor = palette.surface,
                            tonalElevation = 0.dp
                        ) {
                            AppDestination.entries.forEach { dest ->
                                val selected = state.destination == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { vm.navigateTo(dest) },
                                    icon = { Icon(iconForDestination(dest), contentDescription = dest.label) },
                                    label = { Text(dest.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = palette.primary,
                                        selectedTextColor = palette.primary,
                                        indicatorColor = palette.primaryMuted,
                                        unselectedIconColor = palette.textSecondary,
                                        unselectedTextColor = palette.textSecondary
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    val animMs = (180 * state.settings.animationLevel.durationScale).toInt()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        AnimatedContent(
                            targetState = state.destination,
                            transitionSpec = {
                                fadeIn(tween(animMs)) togetherWith fadeOut(tween(animMs))
                            },
                            label = "main_tab"
                        ) { dest ->
                            when (dest) {
                                AppDestination.HOME -> HomeScreen(
                                    state = state,
                                    onLookupRobloxUser = vm::lookupRobloxUser,
                                    onSaveLocalProfile = vm::saveLocalProfile,
                                    onAddGameShortcut = vm::addGameShortcut,
                                    onRemoveGameShortcut = vm::removeGameShortcut,
                                    onOpenScript = vm::openScriptInEditor,
                                    onNewScript = { vm.createNewTab() },
                                    onImportLua = launchImport,
                                    onRunSandbox = { vm.runActiveScriptInSandbox(stopAtBreakpoints = false, switchToDevTools = true) },
                                    onNavigate = vm::navigateTo,
                                    onCheckUpdates = vm::checkForUpdates
                                )
                                AppDestination.EDITOR -> EditorScreen(
                                    state = state,
                                    onSelectTab = vm::selectTab,
                                    onCreateTab = { vm.createNewTab() },
                                    onCloseTab = vm::closeTab,
                                    onRenameTab = vm::renameActiveTab,
                                    onContentChange = { vm.updateActiveContent(it) },
                                    onUndo = vm::undo,
                                    onRedo = vm::redo,
                                    onFormat = { vm.formatActiveScript() },
                                    onSave = vm::saveActiveTabToLibrary,
                                    onOpenSavedScript = vm::openScriptInEditor,
                                    onDeleteSavedScript = vm::deleteSavedScript,
                                    onImportLua = launchImport,
                                    onExportLua = launchExport,
                                    onRunInSandbox = { vm.runActiveScriptInSandbox(stopAtBreakpoints = false, switchToDevTools = true) },
                                    onClearJumpLine = vm::clearJumpToLine,
                                    onShowToast = vm::showToast
                                )
                                AppDestination.HUB -> ScriptHubScreen(
                                    state = state,
                                    onToggleFavorite = vm::toggleHubFavorite,
                                    onOpenInEditor = vm::openHubScriptInEditor,
                                    onImportLua = launchImport,
                                    onExportLua = launchExport,
                                    onShowToast = vm::showToast
                                )
                                AppDestination.DEVTOOLS -> DevToolsScreen(
                                    state = state,
                                    onRunSandbox = { stopAtBp -> vm.runActiveScriptInSandbox(stopAtBreakpoints = stopAtBp) },
                                    onRunSyntaxCheck = vm::runSyntaxCheck,
                                    onApplyFormat = { vm.formatActiveScript() },
                                    onClearConsole = vm::clearConsole,
                                    onToggleBreakpoint = vm::toggleBreakpoint,
                                    onJumpToLine = vm::jumpToEditorLine,
                                    onShowToast = vm::showToast
                                )
                                AppDestination.SETTINGS -> SettingsScreen(
                                    state = state,
                                    onUpdateSettings = vm::updateSettings,
                                    onCheckUpdates = vm::checkForUpdates,
                                    onReplayOnboarding = vm::replayOnboarding
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun iconForDestination(dest: AppDestination): ImageVector = when (dest) {
    AppDestination.HOME -> Icons.Rounded.Home
    AppDestination.EDITOR -> Icons.Rounded.Code
    AppDestination.HUB -> Icons.Rounded.Hub
    AppDestination.DEVTOOLS -> Icons.Rounded.Terminal
    AppDestination.SETTINGS -> Icons.Rounded.Settings
}
