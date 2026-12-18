package com.crabby.companion.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crabby.companion.data.AppDestination
import com.crabby.companion.data.GameShortcut
import com.crabby.companion.data.ScriptDocument
import com.crabby.companion.ui.CrabbyUiState
import com.crabby.companion.ui.components.*
import com.crabby.companion.ui.theme.LocalCrabbyPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    state: CrabbyUiState,
    onLookupRobloxUser: (String) -> Unit,
    onSaveLocalProfile: (String, String) -> Unit,
    onAddGameShortcut: (String, String, String) -> Unit,
    onRemoveGameShortcut: (String) -> Unit,
    onOpenScript: (ScriptDocument) -> Unit,
    onNewScript: () -> Unit,
    onImportLua: () -> Unit,
    onRunSandbox: () -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onCheckUpdates: () -> Unit
) {
    val palette = LocalCrabbyPalette.current
    val context = LocalContext.current
    var showAccountDialog by remember { mutableStateOf(false) }
    var showAddGameDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CrabbyMascot(
                        size = 44.dp,
                        animate = state.settings.animationLevel.durationScale > 0f
                    )
                    Column {
                        Text(
                            text = "CRABBY",
                            color = palette.textPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = "Authorized Luau Companion",
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
                CrabbyPillBadge(text = "v${state.updateStatus.currentVersion}")
            }
        }

        item {
            CrabbyCard(onClick = { showAccountDialog = true }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(palette.primaryMuted),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = state.profile.username.take(2).uppercase(),
                                color = palette.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = state.profile.displayName,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (state.profile.isVerifiedApi) {
                                    CrabbyPillBadge("API Linked", color = palette.success)
                                }
                            }
                            Text(
                                text = if (state.profile.userId > 0) "@${state.profile.username} • ID ${state.profile.userId}"
                                else "@${state.profile.username} • Local Dev Profile",
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ManageAccounts,
                        contentDescription = "Manage Account",
                        tint = palette.primary
                    )
                }
                if (state.profile.description.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = state.profile.description,
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        item {
            CrabbySectionHeader(title = "Quick Access")
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CrabbyActionTile(Icons.Rounded.NoteAdd, "New Script", onNewScript, Modifier.weight(1f))
                CrabbyActionTile(Icons.Rounded.PlayArrow, "Run Test", onRunSandbox, Modifier.weight(1f))
                CrabbyActionTile(Icons.Rounded.FileOpen, "Import .lua", onImportLua, Modifier.weight(1f))
                CrabbyActionTile(Icons.Rounded.BugReport, "DevTools", { onNavigate(AppDestination.DEVTOOLS) }, Modifier.weight(1f))
            }
        }

        item {
            CrabbySectionHeader(
                title = "Game Shortcuts",
                actionLabel = "+ Add Place",
                onAction = { showAddGameDialog = true }
            )
            Spacer(Modifier.height(8.dp))
            if (state.gameShortcuts.isEmpty()) {
                CrabbyCard {
                    Text("No game shortcuts yet. Add a Roblox Place ID to launch quickly.", color = palette.textSecondary, fontSize = 13.sp)
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.gameShortcuts, key = { it.id }) { shortcut ->
                        GameShortcutCard(
                            shortcut = shortcut,
                            onLaunch = {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://www.roblox.com/games/${shortcut.placeId}")
                                )
                                runCatching { context.startActivity(intent) }
                            },
                            onRemove = { onRemoveGameShortcut(shortcut.id) }
                        )
                    }
                }
            }
        }

        item {
            CrabbySectionHeader(
                title = "Recent Scripts",
                actionLabel = "Open Editor",
                onAction = { onNavigate(AppDestination.EDITOR) }
            )
        }

        items(state.savedScripts.take(5), key = { it.id }) { doc ->
            val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }
            CrabbyCard(onClick = { onOpenScript(doc) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Description, contentDescription = null, tint = palette.primary)
                        Column {
                            Text(
                                text = doc.name,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${doc.content.lines().size} lines • Updated ${fmt.format(Date(doc.updatedAt))}",
                                color = palette.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.textSecondary)
                }
            }
        }

        item {
            CrabbyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("App Version & Updates", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${state.updateStatus.statusText} • ${state.updateStatus.lastChecked}",
                            color = if (state.updateStatus.isUpdateAvailable) palette.warning else palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    OutlinedButton(
                        onClick = onCheckUpdates,
                        enabled = !state.updateStatus.isChecking,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(if (state.updateStatus.isChecking) "Checking..." else "Check", fontSize = 12.sp)
                    }
                }
            }
        }
    }

    if (showAccountDialog) {
        RobloxAccountDialog(
            currentUsername = state.profile.username,
            currentDisplay = state.profile.displayName,
            isLoading = state.isLookingUpProfile,
            errorText = state.profileError,
            onLookupApi = onLookupRobloxUser,
            onSaveLocal = { u, d ->
                onSaveLocalProfile(u, d)
                showAccountDialog = false
            },
            onDismiss = { showAccountDialog = false }
        )
    }

    if (showAddGameDialog) {
        AddGameShortcutDialog(
            onAdd = { name, placeId, cat ->
                onAddGameShortcut(name, placeId, cat)
                showAddGameDialog = false
            },
            onDismiss = { showAddGameDialog = false }
        )
    }
}

@Composable
private fun GameShortcutCard(
    shortcut: GameShortcut,
    onLaunch: () -> Unit,
    onRemove: () -> Unit
) {
    val palette = LocalCrabbyPalette.current
    CrabbyCard(
        modifier = Modifier.width(178.dp),
        onClick = onLaunch,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CrabbyPillBadge(text = shortcut.category)
            IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(shortcut.name, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Place ID: ${shortcut.placeId}", color = palette.textSecondary, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = palette.primary, modifier = Modifier.size(14.dp))
            Text("Open on Roblox", color = palette.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun RobloxAccountDialog(
    currentUsername: String,
    currentDisplay: String,
    isLoading: Boolean,
    errorText: String?,
    onLookupApi: (String) -> Unit,
    onSaveLocal: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalCrabbyPalette.current
    var username by remember { mutableStateOf(currentUsername) }
    var display by remember { mutableStateOf(currentDisplay) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text("Roblox Developer Profile", color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Link your public Roblox username via the official Roblox Users API, or save a local offline profile.",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Roblox Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = display,
                    onValueChange = { display = it },
                    label = { Text("Display Name (for local profile)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Text(errorText, color = palette.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onLookupApi(username) },
                enabled = !isLoading && username.isNotBlank()
            ) { Text(if (isLoading) "Looking up..." else "Verify via API") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onSaveLocal(username, display) }) { Text("Save Local") }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

@Composable
private fun AddGameShortcutDialog(
    onAdd: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalCrabbyPalette.current
    var name by remember { mutableStateOf("") }
    var placeId by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Dev Place") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text("Add Game Shortcut", color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Place Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = placeId, onValueChange = { placeId = it.filter { ch -> ch.isDigit() } }, label = { Text("Roblox Place ID (numeric)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Tag / Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onAdd(name, placeId, category) }, enabled = name.isNotBlank() && placeId.isNotBlank()) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
